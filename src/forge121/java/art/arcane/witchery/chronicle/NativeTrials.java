package art.arcane.witchery.chronicle;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Comparator;
import static art.arcane.witchery.chronicle.NativeJournal.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Small outdoor trials for the preview. Never teleport a player into an unported dimension. */
final class NativeTrials {
    static final String[] ROOMS = {"Thorns", "Drowned", "Cinders", "Frozen", "Chapel"};
    static void invest(ServerPlayer p, BlockPos pos, ItemStack offering) {
        var d = book(p);
        if (!d.contains("anchor") || d.getLong("anchor") != pos.asLong()) {
            if (d.contains("anchor") && !p.isShiftKeyDown()) { tell(p, "Crouch to move your ward here."); return; }
            d.putLong("anchor", pos.asLong());
        }
        int tier = d.getInt("watch");
        if (offering.is(Items.AMETHYST_SHARD)) {
            int add = Math.min(offering.getCount(), (129000 - d.getInt("bank")) / 500);
            d.putInt("bank", d.getInt("bank") + 500 * add);
            offering.shrink(add);
        } else if (offering.is(THREAD.get()) && tier < 5 && d.getInt("bank") >= FieldRules.watchCost(tier + 1)) {
            d.putInt("bank", d.getInt("bank") - FieldRules.watchCost(tier + 1));
            d.putInt("watch", ++tier); offering.shrink(1);
        }
        tell(p, "Gravewatch " + tier + "/5 • " + d.getInt("bank") + " power • offer amethyst for 500 each" +
                (tier == 5 ? "" : " • next tier requires one Lucid Thread and " + FieldRules.watchCost(tier + 1)));
    }
    static void pulse(ServerPlayer p) {
        var d = book(p);
        if (p.level().dimension() != Level.OVERWORLD || d.getInt("watch") <= 0 || d.getInt("bank") < 5) return;
        var pos = BlockPos.of(d.getLong("anchor"));
        var level = p.serverLevel();
        if (!pos.closerToCenterThan(p.position(), 32) || !level.hasChunkAt(pos)
                || !level.getBlockState(pos).is(WATCH.get()) || level.hasNeighborSignal(pos)) return;
        int tier = d.getInt("watch");
        var center = pos.above().getCenter();
        var targets = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(4 + tier),
                m -> m instanceof Enemy && !(m instanceof ZombieVillager) && m.isAlive()
                    && m.getTarget() == p && p.hasLineOfSight(m) && level.clip(new net.minecraft.world.level.ClipContext(
                    center, m.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS);
        targets.stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(center))).ifPresent(m -> {
            if (m.hurt(p.damageSources().magic(), tier + 1)) d.putInt("bank", d.getInt("bank") - 5);
        });
    }

    static void enter(ServerPlayer p, BlockPos pos, ItemStack offering) {
        var d = book(p);
        var level = p.serverLevel();
        if (d.getLong("expire") > now(p)) { tell(p, "Finish your current champion. A lost challenge resets in five minutes."); return; }
        int step = d.getInt("stage") + 1;
        boolean clue = d.getBoolean("routeClue");
        int seed = Math.floorMod(d.getInt("seed") + 3 * step, 5);
        boolean extra = p.isShiftKeyDown() && offering.is(THREAD.get());
        if (offering.isEmpty() || extra && !clue) {
            tell(p, "Stage " + step + " • Thread for " + ROOMS[seed] + " • diamond for " + ROOMS[(seed + 1) % 5]
                    + (clue ? " • crouch with thread for " + ROOMS[(seed + 2) % 5] : ""));
            return;
        }
        if (!offering.is(THREAD.get()) && !offering.is(Items.DIAMOND)) { tell(p, "Empty the opposite hand to see your choices."); return; }
        if (level.getDifficulty() == Difficulty.PEACEFUL) { tell(p, "Champions require hostile spawning."); return; }
        int theme = (seed + (extra ? 2 : offering.is(Items.DIAMOND) ? 1 : 0)) % 5;
        int original = RouteRules.mask(theme, step, d.getInt("first"));
        var oath=new OathPlay(p,d);
        int mask=oath.mask(original);
        var boss = EntityType.HUSK.create(level);
        if (boss == null) return;
        boss.setPos(pos.above().getBottomCenter());
        if (!level.noCollision(boss) || !level.getWorldBorder().isWithinBounds(pos)) {
            tell(p, "Leave three blocks of clear space over the Nexus."); return;
        }
        boss.setCustomName(Component.literal(ROOMS[theme] + " • Champion " + step));
        boss.setPersistenceRequired();
        boss.setCanPickUpLoot(false);
        if ((mask & 1) != 0) buff(boss, DAMAGE_RESISTANCE, 6000);
        if ((mask & 2) != 0) buff(boss, MOVEMENT_SPEED, 6000);
        if ((mask & 4) != 0) buff(boss, DAMAGE_BOOST, 6000);
        if ((mask & 8) != 0) buff(boss, ABSORPTION, 6000);
        if ((mask & 16) != 0) buff(boss, REGENERATION, 6000);
        boss.getPersistentData().putLong("witcheryTrialExpiry", now(p) + 6000);
        boss.setTarget(p);
        if (!level.addFreshEntity(boss)) return;
        oath.entered(original,mask);
        offering.shrink(1);
        if (extra) d.remove("routeClue");
        d.putInt("theme", theme);
        d.putUUID("champion", boss.getUUID());
        d.putLong("expire", now(p) + 6000);
        tell(p, "Defeat the champion personally within five minutes.");
    }
    static void clear(ServerPlayer p, LivingEntity target) {
        var d = book(p);
        if (!d.hasUUID("champion") || !d.getUUID("champion").equals(target.getUUID()) || d.getLong("expire") <= now(p)) return;
        d.remove("champion"); d.remove("expire");
        int stage = d.getInt("stage") + 1;
        d.putInt("seed", d.getInt("seed") * 31 + d.getInt("theme"));
        if (stage == 1) d.putInt("first", d.getInt("theme") + 1);
        d.putInt("stage", stage % 3);
        give(p, SHARD.get());
        if (stage == 3) {
            d.remove("first"); d.putBoolean("routeClue", true);
            give(p, THREAD.get());
            tell(p, "Circuit complete • third door and Lucid Thread earned.");
        }
    }
}

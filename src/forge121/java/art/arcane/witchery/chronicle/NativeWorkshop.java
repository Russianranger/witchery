package art.arcane.witchery.chronicle;

import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

import java.util.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;
import static net.minecraft.world.effect.MobEffects.*;

/** A server-owned fitting exchange using the native item component API. */
final class NativeWorkshop extends Item {
    enum Part {
        GALE_SHAFT, SUMMIT_SHAFT, HARE_SHAFT, SWALLOW_SHAFT,
        ANCHOR_BRUSH, CRAB_BRUSH, OTTER_BRUSH, KESTREL_BRUSH,
        OWLSIGHT_CHARM, SENTINEL_CHARM, GLEANER_CHARM, DOWN_CHARM,
        SWIFT_GRIP, STEADY_GRIP, COMPASS_GRIP, MIRROR_GRIP,
        COMET_CORE, STILLWATER_CORE, BALM_CORE, ALEMBIC_CORE,
        TRACKER_TIP, RIME_TIP, LODESTONE_TIP, WARDEN_TIP,
        GRAVEBELL_CORE,
        PALLBEARER_TIP,
        FUNERAL_WICK_TIP,
        HEARTWOOD_CORE,
        GRAFTING_KNIFE_TIP,
        THORN_NEEDLE_TIP,
        INQUEST_CORE,
        SILVER_TINE_TIP,
        BELL_TONGUE_TIP,
        CHALICE_CORE,
        IVORY_FANG_TIP,
        BATS_EAR_TIP,
        MOONFANG_CORE,
        PACK_WHISTLE_TIP,
        WHITE_CLAW_TIP,
        COVENANT_CORE,
        NOTARYS_QUILL_TIP,
        BRIMSTONE_NAIL_TIP,
        LOOKING_GLASS_CORE,
        SEERS_LENS_TIP,
        DREAM_NEEDLE_TIP;

        String key() { return name().substring(name().lastIndexOf('_') + 1); }
        boolean flight() { return ordinal() < 12; }
        int socket() { return ordinal() < 24 ? (ordinal() / 4) % 3 : key().equals("TIP") ? 2 : 1; }
        boolean in(CompoundTag tag) { return name().equals(tag.getString(key())); }
    }
    static final RegistryObject<Block> BENCH = station("broom_bench"), TABLE = station("wand_table");
    static final RegistryObject<Item> BROOM = ITEMS.register("enchanted_broom", () -> new NativeWorkshop(true));
    static final RegistryObject<Item> WAND = ITEMS.register("mysticbranch", () -> new NativeWorkshop(false));
    static final Map<Part, RegistryObject<Item>> PARTS = new EnumMap<>(Part.class);
    static void load() {
        for (var part : Part.values())
            PARTS.put(part, ITEMS.register(part.name().toLowerCase(Locale.ROOT), () -> new Item(new Properties())));
    }
    final boolean broom;
    NativeWorkshop(boolean flight) { super(new Properties().stacksTo(1)); broom = flight; }
    static CompoundTag read(ItemStack tool) {
        return tool.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("WitcheryWorkshop");
    }
    static void store(ItemStack tool, CompoundTag state) {
        CustomData.update(DataComponents.CUSTOM_DATA, tool, root -> root.put("WitcheryWorkshop", state));
    }
    static int slots(CompoundTag tag) { return Math.clamp(tag.getInt("slots"), 1, 3); }
    static String describe(CompoundTag tag) {
        var names = new StringJoiner(" • ");
        for (var part : Part.values()) if (part.in(tag)) names.add(part.name().toLowerCase(Locale.ROOT).replace('_', ' '));
        return "Sockets " + slots(tag) + "/3 • " + names;
    }

    @Override public InteractionResult useOn(UseOnContext hit) {
        var block = hit.getLevel().getBlockState(hit.getClickedPos());
        if (!block.is((broom ? BENCH : TABLE).get())) return InteractionResult.PASS;
        if (hit.getPlayer() instanceof ServerPlayer p && canWork(p) && p.level().mayInteract(p, hit.getClickedPos())) {
            var tool = hit.getItemInHand();
            var other = p.getItemInHand(hit.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            exchange(p, tool, other);
        }
        return InteractionResult.sidedSuccess(hit.getLevel().isClientSide);
    }
    void exchange(ServerPlayer p, ItemStack tool, ItemStack other) {
        var tag = read(tool);
        int open = slots(tag);
        if (open < 3 && other.is((open == 1 ? THREAD : SHARD).get())) {
            tag.putInt("slots", open + 1);
            store(tool, tag);
            other.shrink(1);
            tell(p, describe(tag));
            return;
        }
        for (var part : Part.values()) {
            if (part.flight() != broom || !other.is(PARTS.get(part).get())) continue;
            if (part.in(tag)) { tell(p, "Already fitted."); return; }
            boolean shared = !broom && open == 2 && part.socket() > 0;
            if (part.socket() >= open && !shared) break;
            Part old = null;
            for (var prior : Part.values())
                if ((prior.key().equals(part.key()) || shared && !prior.flight() && prior.socket() > 0) && prior.in(tag)) {
                    old = prior;
                    tag.remove(prior.key());
                }
            tag.putString(part.key(), part.name());
            store(tool, tag);
            other.shrink(1);
            if (old != null) give(p, PARTS.get(old).get());
            tell(p, describe(tag));
            return;
        }
        tell(p, describe(tag) + (open == 3 ? " • fit a replacement in the opposite hand"
                : " • next socket costs " + (open == 1 ? "Lucid Thread" : "Prism Shard")));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p && canWork(p) && !p.getCooldowns().isOnCooldown(this)) {
            var state = read(stack);
            if (broom) fly(p, state);
            else {
                var tool=p.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
                String socket=tool.is(Items.PAPER)?"CORE":tool.is(Items.FEATHER)?"TIP":"";
                if (!socket.isEmpty() && Oath.read(state.getString(socket))!=null) {
                    if (p.getFoodData().getFoodLevel()>6 && new OathPlay(p,NativeJournal.book(p)).fitting(state.getString(socket))) {
                        p.causeFoodExhaustion(2); p.getCooldowns().addCooldown(this,60);
                    }
                } else cast(p, state);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    static List<Mob> visible(ServerPlayer p, int range) {
        var mobs = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range),
                m -> NativeHost.foe(m)
                        && !(m instanceof TamableAnimal) && !p.isAlliedTo(m) && p.hasLineOfSight(m)
                        && p.distanceToSqr(m) <= range * range && p.canAttack(m));
        mobs.sort(Comparator.comparingDouble(p::distanceToSqr));
        return mobs;
    }
    private void fly(ServerPlayer p, CompoundTag tag) {
        if (p.isPassenger() || p.isFallFlying()) return;
        boolean water = p.isInWater() && Part.OTTER_BRUSH.in(tag);
        double speed = Part.GALE_SHAFT.in(tag) ? 1.32 : Part.SUMMIT_SHAFT.in(tag) ? .79 : 1;
        if (water) speed += .35;
        double up = Part.SUMMIT_SHAFT.in(tag) ? .95 : water ? .85 : .52;
        Vec3 look = p.getLookAngle();
        var thrust = new Vec3(look.x, 0, look.z).normalize().scale(speed);
        if (Part.CRAB_BRUSH.in(tag) && p.isShiftKeyDown()) thrust = thrust.yRot(1.57f);
        if (Part.ANCHOR_BRUSH.in(tag) && p.isShiftKeyDown()) thrust = Vec3.ZERO;
        double drift = Part.SWALLOW_SHAFT.in(tag) ? 0 : .22;
        Vec3 motion = thrust.add(p.getDeltaMovement().scale(drift));
        p.setDeltaMovement(motion.x, up + .24 * look.y, motion.z);
        p.hurtMarked = true;
        buff(p, SLOW_FALLING, Part.DOWN_CHARM.in(tag) ? 180 : 65);
        if (Part.OWLSIGHT_CHARM.in(tag)) buff(p, NIGHT_VISION, 300);
        if (Part.SENTINEL_CHARM.in(tag)) visible(p, 12).stream().limit(5).forEach(m -> buff(m, GLOWING, 100));
        if (Part.GLEANER_CHARM.in(tag)) collect(p, 4);
        int wait = Part.HARE_SHAFT.in(tag) ? 13 : Part.GALE_SHAFT.in(tag) ? 30 : 21;
        p.getCooldowns().addCooldown(this, Part.KESTREL_BRUSH.in(tag) && !p.onGround() ? wait - 4 : wait);
    }
    static void collect(ServerPlayer p, double radius) {
        for (var drop : p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(radius)))
            if (p.hasLineOfSight(drop)) drop.playerTouch(p);
    }
    private void cast(ServerPlayer p, CompoundTag tag) {
        int range = Part.COMPASS_GRIP.in(tag) ? 24 : Part.STEADY_GRIP.in(tag) ? 18 : 14;
        var look = p.getLookAngle();
        if (Part.MIRROR_GRIP.in(tag) && p.isShiftKeyDown()) look = look.scale(-1);
        if (Part.LODESTONE_TIP.in(tag) && p.isShiftKeyDown()) {
            collect(p, 8); p.getCooldowns().addCooldown(this, 40); return;
        }
        if (Part.BALM_CORE.in(tag) && p.isShiftKeyDown()) {
            if (p.getFoodData().getFoodLevel() <= 6 || p.getHealth() >= p.getMaxHealth()) return;
            p.causeFoodExhaustion(6); p.heal(3); p.getCooldowns().addCooldown(this, 140); return;
        }
        for (var foe : visible(p, range)) {
            double dot = foe.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(look);
            if (dot < (Part.STEADY_GRIP.in(tag) ? .89 : .96)) continue;
            float strength = Part.COMET_CORE.in(tag) ? 7 : Part.STILLWATER_CORE.in(tag) ? 3 : 5;
            var a=RiteBridge.open(p);
            if (a!=null && a.has(Oath.LICH) && a.live("conduitLive") && a.saved("conduit") instanceof net.minecraft.world.entity.monster.WitherSkeleton guard
                    && NativeHost.ours(p,guard) && guard.hasLineOfSight(foe)) {
                strength+=3; a.d.remove("conduitLive");
            }
            if (foe.hurt(p.damageSources().indirectMagic(p, p), strength)) {
                OathHooks.spell(p,null);
                if (Part.RIME_TIP.in(tag)) buff(foe, MOVEMENT_SLOWDOWN, 60);
                if (Part.TRACKER_TIP.in(tag)) buff(foe, GLOWING, 160);
                if (Part.WARDEN_TIP.in(tag)) buff(p, DAMAGE_RESISTANCE, 25);
                if (Part.ALEMBIC_CORE.in(tag) && p.hasEffect(FIRE_RESISTANCE)) buff(foe, WEAKNESS, 80);
            }
            int wait = Part.COMET_CORE.in(tag) ? 42 : Part.STILLWATER_CORE.in(tag) ? 18 : 28;
            p.causeFoodExhaustion(Part.STILLWATER_CORE.in(tag) ? .2f : 1f);
            p.getCooldowns().addCooldown(this, Part.SWIFT_GRIP.in(tag) ? wait - 5 : wait);
            return;
        }
        tell(p, "Aim at a visible hostile. " + describe(tag));
    }
}

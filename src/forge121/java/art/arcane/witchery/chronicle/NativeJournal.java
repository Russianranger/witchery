package art.arcane.witchery.chronicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Native Forge 52 adapter. The preview stores no data in 1.20.1 character slots. */
public final class NativeJournal {
    @SubscribeEvent public void expiry(LivingEvent.LivingTickEvent event) {
        var e = event.getEntity();
        if (e.getType() != EntityType.HUSK || e.level().isClientSide || e.tickCount % 20 != 0) return;
        long expiry = e.getPersistentData().getLong("witcheryTrialExpiry");
        if (expiry > 0 && expiry <= e.level().getGameTime()) e.discard();
    }
    record Study(String task, Holder<MobEffect> gift) {}
    static Study study(Path path) {
        return switch (path) {
            case HEDGE -> new Study("Harvest mature crops", DIG_SPEED);
            case HUNTER -> new Study("Defeat hostiles", NIGHT_VISION);
            case VAMPIRE -> new Study("Defeat enemies at night", NIGHT_VISION);
            case WOLF -> new Study("Hunt with a bound pet wolf nearby", MOVEMENT_SPEED);
            case NECROMANCER -> new Study("Defeat undead", DAMAGE_BOOST);
            case DEMONOLOGIST -> new Study("Hunt in the Nether", FIRE_RESISTANCE);
            case DREAMER -> new Study("Sleep overnight and wake safely", SLOW_FALLING);
        };
    }
    static CompoundTag book(ServerPlayer p) {
        var root = p.getPersistentData();
        if (!root.contains(ROOT)) root.put(ROOT, new CompoundTag());
        return root.getCompound(ROOT);
    }
    static Path path(CompoundTag d) { return Path.values()[Math.floorMod(d.getInt("path"), Path.values().length)]; }
    static long day(ServerPlayer p) { return Math.floorDiv(p.getServer().overworld().getDayTime(), 24000); }
    static long now(ServerPlayer p) { return p.level().getGameTime(); }
    static void train(ServerPlayer p, Path which) {
        var d = book(p);
        if (which != path(d) && !OathBook.physical(d,which)) return;
        if (which==Path.VAMPIRE) new OathPlay(p,d).fed();
        if (which==Path.DREAMER) new OathPlay(p,d).woke();
        int old = d.getInt(which.name()), xp = Math.min(which.threshold(6), old + 1);
        d.putInt(which.name(), xp);
        NativeTalents.training(p, which, which.rank(xp));
        if (which.rank(old)<2 && which.rank(xp)==2) new OathPlay(p,d).teach(which);
        if (which.rank(xp) > which.rank(old)) tell(p, which.title + " • rank " + which.rank(xp));
    }
    static void open(ServerPlayer p, boolean change) {
        if (!change && p.getOffhandItem().is(Items.PAPER)) {
            book(p);
            OathHooks.menu(p,"");
            return;
        }
        if (!change && p.getOffhandItem().is(HEART.get())) {
            var journal = book(p);
            if (journal.getLong("heartWait") > now(p)) { tell(p, "The Glass Heart is recovering."); return; }
            var ally = companion(p);
            if (ally != null) { ally.clearFire(); ally.heal(6); buff(ally, DAMAGE_RESISTANCE, 200); }
            buff(p, DAMAGE_RESISTANCE, 120); journal.putLong("heartWait", now(p) + 1200);
            tell(p, "Glass Heart • protect your companion and yourself"); return;
        }
        var d = book(p);
        if (change) d.putInt("path", (path(d).ordinal() + 1) % Path.values().length);
        var path = path(d);
        int xp = d.getInt(path.name()), rank = path.rank(xp);
        var s = study(path);
        tell(p, path.title + " " + rank + "/6 • " + s.task + " • " + (rank == 6 ? "mastered" : xp + "/" + path.threshold(rank + 1)));
        tell(p, "Crouch to change study • " + Moon.on(day(p)).title + " • local aid " + (active(p) ? d.getInt("aid") + "/3" : "start at Hearth"));
        if (rank >= 3) NativeTalents.show(p);
        if (change) return;
        long remaining = d.getLong("gift") - now(p);
        if (remaining > 0) { tell(p, "Gift ready in " + ((remaining + 19) / 20) + "s"); return; }
        d.putLong("gift", now(p) + cooldown(rank, 0) + NativeTalents.cast(p, rank));
        buff(p, s.gift, 200 + 40 * rank);
        var pet = companion(p);
        if (pet != null) {
            buff(pet, DAMAGE_RESISTANCE, 200);
            buff(p, pet instanceof Wolf ? DAMAGE_BOOST : MOVEMENT_SPEED, 100 + 10 * d.getInt("trust"));
        }
        if (path == Path.NECROMANCER && d.hasUUID("fieldGuard")
                && p.serverLevel().getEntity(d.getUUID("fieldGuard")) instanceof Mob guard
                && NativeHost.ours(p, guard) && guard.distanceToSqr(p) <= 256) {
            guard.heal(guard.getMaxHealth() * .25f);
            buff(guard, DAMAGE_RESISTANCE, 200);
        }
        if (path == Path.HEDGE) p.removeEffect(POISON);
        if (path == Path.HUNTER || path == Path.NECROMANCER) {
            for (var m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12),
                    m -> NativeHost.foe(m) && p.hasLineOfSight(m))) {
                if (path == Path.HUNTER) buff(m, GLOWING, 120);
                else if (m.getType().is(EntityTypeTags.UNDEAD)) buff(m, WEAKNESS, 120);
            }
        }
    }

    static TamableAnimal companion(ServerPlayer p) {
        var d = book(p);
        if (!d.hasUUID("pet")) return null;
        var e = p.serverLevel().getEntity(d.getUUID("pet"));
        return e instanceof TamableAnimal pet && pet.isAlive() && pet.isOwnedBy(p) && pet.distanceToSqr(p) <= 144 ? pet : null;
    }
    static void bind(ServerPlayer p, TamableAnimal pet) {
        var d = book(p);
        if (!d.hasUUID("pet") || !pet.getUUID().equals(d.getUUID("pet"))) d.putInt("trust", 0);
        d.putUUID("pet", pet.getUUID());
        tell(p, pet.getName().getString() + " • bond " + bondRank(d.getInt("trust")) + "/3 • stay within twelve blocks");
    }
    static boolean active(ServerPlayer p) {
        var d = book(p);
        return p.level().dimension() == Level.OVERWORLD && d.contains("day") && day(p) == d.getLong("day");
    }
    static void aid(ServerPlayer p, int n) {
        var d = book(p);
        if (!active(p) || !BlockPos.of(d.getLong("home")).closerToCenterThan(p.position(), 32)) return;
        int a = d.getInt("aid");
        if (a >= 3) return;
        d.putInt("aid", FieldRules.assist(a, n));
        tell(p, "Local aid " + d.getInt("aid") + "/3 • return to your Hearth before dawn");
    }
    static void act(ServerPlayer p) {
        var d = book(p);
        var pet = companion(p);
        if (pet != null && now(p) >= d.getLong("bondAfter")) {
            d.putLong("bondAfter", now(p) + 200);
            d.putInt("trust", Math.min(16, d.getInt("trust") + 1));
        }
        aid(p, 1);
    }
    static void station(ServerPlayer p, BlockPos pos, Block block, InteractionHand hand) {
        var d = book(p);
        var stack = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (p.level().dimension() != Level.OVERWORLD) { tell(p, "Place this station in the Overworld."); return; }
        if (block == BINDING.get()) {
            NativePatrons.use(p, stack);
        } else if (block == HEARTH.get()) {
            if (stack.is(Items.FEATHER) || stack.is(Items.FLINT) || stack.is(Items.AMETHYST_SHARD)) {
                NativeTalents.choose(p, stack);
            } else if (d.contains("won") && d.getLong("won") >= day(p)) tell(p, "Return tomorrow.");
            else if (!active(p)) {
                d.putLong("day", day(p)); d.putLong("home", pos.asLong()); d.putInt("aid", 0);
                tell(p, "Harvest ripe crops, hunt or rescue within 32 blocks. Return here with three aid.");
            } else if (pos.asLong() != d.getLong("home")) tell(p, "Your order belongs to " + BlockPos.of(d.getLong("home")).toShortString());
            else if (d.getInt("aid") < 3) tell(p, "Local aid " + d.getInt("aid") + "/3");
            else {
                boolean service = new OathPlay(p,d).service();
                if (!service && d.getInt("debt") > 0) {
                    d.putInt("debt", d.getInt("debt") - 1);
                    tell(p, "Service repaid one patron debt.");
                }
                d.remove("day"); d.putLong("won", day(p)); if (!service) give(p, THREAD.get());
                tell(p, service ? "Notary repaid your debt." : "Lucid Thread earned. Use it at the Mirror Nexus.");
            }
        } else if (block == WELL.get()) {
            if (stack.is(Items.PACKED_ICE) && d.getLong("still") <= now(p)) {
                d.putLong("still", now(p) + 12000); stack.shrink(1);
                tell(p, "Still Hour • crouch to protect a zombie villager with Rimeglass for 45 seconds.");
            } else if (stack.is(Items.FEATHER) && d.getInt("memories") > 0 && !d.getBoolean("routeClue")) {
                d.putInt("memories", d.getInt("memories") - 1); stack.shrink(1);
                d.putBoolean("routeClue", true); tell(p, "Third door prepared.");
            } else tell(p, "Offer packed ice for Still Hour or a feather with a dream memory for a third door.");
        } else if (block == FORGE.get()) {
            if (stack.is(RELIQUARY.get())) { NativeHost.bind(p, stack); return; }
            if (p.isShiftKeyDown() && stack.is(Items.COAL) && d.hasUUID("fieldGuard")) {
                d.remove("fieldGuard"); stack.shrink(1);
                tell(p, "Field sentry released. An unloaded sentry will fade when you meet again.");
                return;
            }
            int tier = d.getInt("bark");
            if (stack.is(GRAFT.get()) && tier < 5 && d.getInt("shield") == tier * 4) {
                d.putInt("bark", ++tier); d.putInt("shield", 0); stack.shrink(1);
            } else if (tier == 5 && p.isShiftKeyDown()) d.putBoolean("trail", !d.getBoolean("trail"));
            tell(p, "Bark " + tier + "/5 • " + d.getInt("shield") + "/" + tier * 4 + " • " + (d.getBoolean("trail") ? "walking" : "roots") + " • full shield and one graft to grow");
        } else if (block == WATCH.get()) NativeTrials.invest(p, pos, stack);
        else NativeTrials.enter(p, pos, stack);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void harvest(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && canWork(p) && p.getPersistentData().contains(ROOT)
                && e.getState().getBlock() instanceof CropBlock crop && crop.isMaxAge(e.getState())) {
            train(p, Path.HEDGE); act(p);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void kill(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (NativeHost.bound(e.getEntity())) {
            var keeper = e.getEntity().getServer().getPlayerList().getPlayer(e.getEntity().getPersistentData().getUUID(NativeHost.OWNER));
            if (keeper != null && NativeHost.ours(keeper, e.getEntity())) book(keeper).remove("fieldGuard");
            return;
        }
        if (!(e.getEntity() instanceof Enemy)) return;
        if (NativeHost.bound(e.getSource().getEntity())) {
            var guard = e.getSource().getEntity();
            var keeper = guard.getServer().getPlayerList().getPlayer(guard.getPersistentData().getUUID(NativeHost.OWNER));
            if (keeper != null && canWork(keeper) && NativeHost.ours(keeper, guard)
                    && keeper.level() == guard.level() && keeper.distanceToSqr(guard) <= 256) {
                train(keeper, Path.NECROMANCER);
                act(keeper);
            }
            return;
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !canWork(p) || !p.getPersistentData().contains(ROOT)) return;
        var target = e.getEntity();
        train(p, Path.HUNTER);
        if (target.getType().is(EntityTypeTags.UNDEAD)) train(p, Path.NECROMANCER);
        if (p.level().dimension() == Level.NETHER) train(p, Path.DEMONOLOGIST);
        if (isNight(p.level().getDayTime())) train(p, Path.VAMPIRE);
        if (companion(p) instanceof Wolf) train(p, Path.WOLF);
        act(p);
        NativeTrials.clear(p, target);
    }
    @SubscribeEvent
    public void wake(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && canWork(p) && p.getPersistentData().contains(ROOT)
                && p.level().dimension() == Level.OVERWORLD && p.isSleepingLongEnough() && !isNight(p.level().getDayTime())) {
            var d = book(p);
            if (d.contains("woke") && d.getLong("woke") >= day(p)) return;
            d.putLong("woke", day(p));
            d.putInt("memories", Math.min(32, d.getInt("memories") + 1));
            train(p, Path.DREAMER);
            tell(p, "Dream memory • bring a feather to the Spirit Well.");
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void protect(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !canWork(p) || !p.getPersistentData().contains(ROOT)
                || !(e.getSource().getEntity() instanceof Enemy) || e.getAmount() <= 0) return;
        var d = book(p);
        d.putLong("pause", now(p) + 100);
        int spent = Math.min(d.getInt("shield"), (int)Math.ceil(e.getAmount()));
        d.putInt("shield", d.getInt("shield") - spent);
        e.setAmount(Math.max(0, e.getAmount() - spent));
    }
    @SubscribeEvent
    public void pulse(TickEvent.PlayerTickEvent.Post e) {
        if (!(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !canWork(p) || !p.getPersistentData().contains(ROOT)) return;
        var d = book(p);
        int tier = d.getInt("bark");
        if (tier > 0 && p.onGround() && !p.isPassenger() && now(p) >= d.getLong("pause")) {
            boolean rooted = d.contains("x") && p.distanceToSqr(d.getDouble("x"), d.getDouble("y"), d.getDouble("z")) < .01;
            boolean soil = p.level().getBlockState(p.blockPosition().below()).is(BlockTags.DIRT);
            int amount = FieldRules.bark(rooted, tier == 5, d.getBoolean("trail"), soil, p.tickCount % 40 == 0);
            d.putInt("shield", Math.min(tier * 4, d.getInt("shield") + amount));
            d.putDouble("x", p.getX()); d.putDouble("y", p.getY()); d.putDouble("z", p.getZ());
        }
        NativeTrials.pulse(p);
    }
}

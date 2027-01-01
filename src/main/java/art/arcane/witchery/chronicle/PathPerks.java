package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.CreatureAlignment;
import art.arcane.witchery.infusion.InfusionEnergy;
import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.registry.WitcheryEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import org.jetbrains.annotations.Nullable;

import static art.arcane.witchery.chronicle.ChronicleRules.Path;
import static art.arcane.witchery.chronicle.PathArt.*;
import static art.arcane.witchery.chronicle.Specializations.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Server-side additions to existing Witchery actions. Never start a profile just by using an item. */
public final class PathPerks {
    private PathPerks() {}

    @Nullable
    static Chronicle active(ServerPlayer player, Path path) {
        Chronicle book = Chronicle.get(player, false);
        return book != null && book.active() == path && book.available(path) ? book : null;
    }

    @Nullable
    private static Training build(ServerPlayer player, Path path) {
        var book = active(player, path);
        return book == null ? null : training(book, path);
    }

    public static boolean hostile(ServerPlayer owner, LivingEntity target) {
        return target instanceof Mob mob && mob instanceof Enemy && mob.isAlive() && !mob.isInvulnerable()
                && !mob.isAlliedTo(owner) && !owner.isAlliedTo(mob) && !CreatureAlignment.boss(mob)
                && !(mob instanceof TamableAnimal animal && animal.isTame())
                && !mob.hasEffect(WitcheryEffects.ENSLAVED.get()) && !mob.getPersistentData().hasUUID("oathMaster")
                && !Frost.protectedFrom(owner,mob);
    }

    static void give(LivingEntity target, MobEffect effect, int seconds) {
        ExileEffects.add(target, new MobEffectInstance(effect, seconds * 20, 0, true, false));
    }

    private static boolean ready(Chronicle book, String timer, int seconds) {
        if (book.remaining(timer) > 0) return false;
        book.data.putLong(timer, book.clock() + seconds * 20L);
        return true;
    }

    /** This modifier is passed only along the bottle drink / immediate splash routes. */
    public static final class Bottle {
        private final Chronicle book;
        private final Training build;
        private final boolean splash;

        private Bottle(Chronicle book, Training build, boolean splash) {
            this.book = book;
            this.build = build;
            this.splash = splash;
        }

        public int duration(MobEffect effect, int ticks) {
            if (ticks <= 0 || effect.isInstantenous() || effect.getCategory() !=
                    (splash ? MobEffectCategory.HARMFUL : MobEffectCategory.BENEFICIAL)) return ticks;
            int extra = ticks / (build.knows(splash ? BRAMBLE : SUN_DEW) ? 2 : 4);
            int cap = splash ? 200 : build.knows(GATHERER) ? 2400 : 1200;
            return (int) Math.min(Integer.MAX_VALUE, (long) ticks + Math.min(extra, cap));
        }

        public void applied(int before, int after) {
            if (splash && after > before && build.knows(ROOTS) && ready(book, "rootsAfter", 20)) {
                give(book.player, ABSORPTION, 8);
            }
        }
    }

    @Nullable
    public static Bottle bottle(@Nullable LivingEntity caster, LivingEntity target, boolean splash) {
        if (!(caster instanceof ServerPlayer player) || (splash ? !hostile(player, target) : player != target)) return null;
        var book = active(player, Path.HEDGE);
        if (book == null) return null;
        var build = training(book, Path.HEDGE);
        return build.branch() == (splash ? Branch.BRIAR : Branch.HERBALIST) ? new Bottle(book, build, splash) : null;
    }

    /** Called after a Mystic Branch projectile was accepted by the level and the full cost was paid. */
    public static void wand(ServerPlayer player, int spent) {
        if (spent <= 0 || player.getAbilities().instabuild) return;
        var book = active(player, Path.DREAMER);
        if (book == null) return;
        var build = training(book, Path.DREAMER);
        if (build.branch() == Branch.ORACLE) {
            // Store quarters, so cheap gestures count and changing techniques cannot multiply prior credit.
            int quarters = Math.floorMod(book.data.getInt("wandQuarters"), 4) + spent * (build.knows(SIGHT) ? 2 : 1);
            book.data.putInt("wandQuarters", quarters % 4);
            if (quarters >= 4) InfusionEnergy.recharge(player, quarters / 4);
            if (build.knows(DAWN) && ready(book, "wandAfter", 15)) give(player, ABSORPTION, 10);
        } else if (build.branch() == Branch.MIST && ready(book, "wandAfter", 12)) {
            give(player, SLOW_FALLING, 8);
            if (build.knows(TIDE)) give(player, DOLPHINS_GRACE, 12);
            if (build.knows(THREAD)) give(player, INVISIBILITY, 6);
        }
    }

    public static void bolt(ServerPlayer player, LivingEntity target) {
        if (!hostile(player, target)) return;
        var build = build(player, Path.HUNTER);
        if (build == null) return;
        if (build.branch() == Branch.TRACKER) {
            give(target, GLOWING, 8);
            if (build.knows(SNARE)) give(target, MOVEMENT_SLOWDOWN, 4);
            if (build.knows(LANTERN)) give(player, NIGHT_VISION, 15);
        } else if (build.branch() == Branch.SENTINEL) {
            give(target, WEAKNESS, 6);
            if (build.knows(BASTION)) give(player, DAMAGE_RESISTANCE, 6);
            if (build.knows(GATE)) give(target, MOVEMENT_SLOWDOWN, 4);
        }
    }

    static void fed(Chronicle book) {
        var build = training(book, Path.VAMPIRE);
        if (build.branch() == null || !ready(book, "feedAfter", 20)) return;
        var player = book.player;
        if (build.branch() == Branch.BAT) {
            give(player, INVISIBILITY, 6);
            if (build.knows(GLIDE)) give(player, SLOW_FALLING, 12);
            if (build.knows(DUSK)) give(player, MOVEMENT_SPEED, 10);
        } else {
            OracleBrew.restore(player, 2);
            if (build.knows(CHALICE)) give(player, ABSORPTION, 10);
            if (build.knows(FANG)) give(player, DAMAGE_BOOST, 6);
        }
    }

    static void hunted(Chronicle book) {
        var build = training(book, Path.WOLF);
        if (build.branch() == null || !ready(book, "huntAfter", 15)) return;
        var player = book.player;
        if (build.branch() == Branch.ALPHA) {
            for (var wolf : player.serverLevel().getEntitiesOfClass(Wolf.class, player.getBoundingBox().inflate(14),
                    wolf -> wolf.isAlive() && wolf.isOwnedBy(player) && wolf.distanceToSqr(player) <= 196)) {
                OracleBrew.restore(wolf, 4);
                if (build.knows(HOWL)) give(wolf, MOVEMENT_SPEED, 10);
                if (build.knows(DEN)) give(wolf, DAMAGE_RESISTANCE, 10);
            }
        } else {
            give(player, MOVEMENT_SPEED, 8);
            if (build.knows(POUNCE)) give(player, DAMAGE_BOOST, 6);
            if (build.knows(SILENCE)) give(player, INVISIBILITY, 6);
        }
    }

    public static int ownershipCost(ServerPlayer player, int normal) {
        var build = build(player, Path.DEMONOLOGIST);
        return build != null && build.branch() == Branch.FORGE
                ? Math.max(1, normal - (build.knows(PLATE) ? 10 : 5)) : normal;
    }

    public static int merchantPercent(ServerPlayer player) {
        var build = build(player, Path.DEMONOLOGIST);
        var book = active(player, Path.DEMONOLOGIST);
        int extra = book != null && (Retinue.has(book, "Broker") || book.remaining("pactEnd") > 0
                && "DESIRE".equals(book.data.getString("patron"))) ? 5 : 0;
        return extra + (build == null || build.rank() < 2 ? 0 : build.knows(HAMMER) ? 20 : 10);
    }

    public static long spellWait(ServerPlayer player, long normal) {
        var build = build(player, Path.DEMONOLOGIST);
        return build != null && build.branch() == Branch.CINDER ? (build.knows(UPDRAFT) ? 1800L : 2400L) : normal;
    }

    public static boolean longerContract(ServerPlayer player) {
        var build = build(player, Path.DEMONOLOGIST);
        return build != null && build.knows(COAL);
    }

    public static void bargain(ServerPlayer player) {
        var book = active(player, Path.DEMONOLOGIST);
        if (book != null && !player.getAbilities().instabuild) {
            book.train(Path.DEMONOLOGIST);
            Lineages.repay(book);
            FieldNotes.mark(book, "trade");
        }
    }
}

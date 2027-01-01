package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.chronicle.OathHooks;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/** Isolates the optional Mine and Slash 6.4 API. Never retry an RPG hit as a vanilla hit. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class ExileCombat {
    private ExileCombat() {}
    public enum Result { HIT, MISSED, UNAVAILABLE }
    private static boolean warned;

    /** AURA is damage over time: no knockback and no on-hit effects. */
    public enum Channel { FOCUS, FLIGHT, HOST, WARD, CHARM, AURA }

    /** Half a second of grace after a blow, as Minecraft gives. The RPG pipeline clears its own. */
    private static final Map<LivingEntity, Blow> BLOWS = new WeakHashMap<>();
    private record Blow(int until, float points) {}

    /**
     * Deal ordinary Witchery damage through whichever rules are in charge. Monsters, hazards and hits that nobody
     * caused keep the source they always had, because the pack already scales those to their victim.
     */
    public static boolean hurt(LivingEntity target, DamageSource source, float points, String element) {
        return hurt(Channel.CHARM, target, source, points, element);
    }

    public static boolean hurt(Channel channel, LivingEntity target, DamageSource source, float points, String element) {
        if (!(source.getEntity() instanceof ServerPlayer player) || !ExileCharacter.installed()) return target.hurt(source, points);
        // Dispensers and rites act through a stand-in who has no character, so nobody is credited.
        if (player instanceof FakePlayer) return target.hurt(new DamageSource(source.typeHolder(), source.getDirectEntity(), null), points);
        try {
            if (player == target || ordinary(target)) return target.hurt(source, points);
            if (!(points > 0) || !target.isAlive() || target.isInvulnerableTo(source)
                    || source.is(DamageTypeTags.IS_FIRE) && target.hasEffect(MobEffects.FIRE_RESISTANCE)
                    || target instanceof Player other && !player.canHarmPlayer(other)) return false;
            int now = target.tickCount;
            var last = BLOWS.get(target);
            // A player who comes back from death starts counting ticks again.
            boolean grace = last != null && now < last.until && now >= last.until - 10;
            if (grace && points <= last.points) return false;
            BLOWS.put(target, new Blow(grace ? last.until : now + 10, points));
            float fresh = grace ? points - last.points : points;
            return strike(channel, player, target, element, fresh * worth(player), ExilePack.level(player)) == Result.HIT;
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return false;
        }
    }

    private static boolean ordinary(LivingEntity target) {
        try {
            return ExilePack.ordinary(target);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return true;
        }
    }

    /**
     * The pack trades each point of another mod's damage for a tenth of the held weapon. Keep that rate, but never go
     * below a plain weapon of the same level: the hand that casts a curse holds a wand, not a sword.
     */
    private static float worth(ServerPlayer player) {
        try {
            return Api.INSTANCE == null ? 1 : Math.max(1, ExilePack.weapon(player) / 10 / Api.INSTANCE.scaled(1, ExilePack.level(player)));
        } catch (ReflectiveOperationException error) {
            warn(error);
            return 1;
        }
    }

    private static final String CLAIM = "WitcheryElement";
    private static boolean blasting;

    /** Mark an ordinary arrow or fireball that Witchery launches, so that {@link #relay} sends its damage on. */
    public static void claim(Projectile shot, String element) { shot.getPersistentData().putString(CLAIM, element); }

    /** Run an explosion that Witchery sets off in a player's name. Its damage lands before this returns. */
    public static void blast(Runnable explosion) {
        blasting = true;
        try {
            explosion.run();
        } finally {
            blasting = false;
        }
    }

    /** The pack may already have refused the ordinary hit by now, so look at refused hits too. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void relay(LivingAttackEvent event) {
        var source = event.getSource();
        if (event.getEntity().level().isClientSide || !(source.getEntity() instanceof ServerPlayer player)
                || player == event.getEntity() || !ExileCharacter.installed() || ordinary(event.getEntity())) return;
        String element = source.getDirectEntity() instanceof Projectile shot ? shot.getPersistentData().getString(CLAIM)
                : blasting && source.is(DamageTypeTags.IS_EXPLOSION) ? "Fire" : "";
        if (element.isEmpty()) return;
        event.setCanceled(true);
        var target = event.getEntity();
        if (!hurt(target, source, event.getAmount(), element)) return;
        // Minecraft now believes that the shot bounced off. Finish what a landed one does.
        if (source.getDirectEntity() instanceof AbstractArrow arrow) arrow.discard();
        if (source.getDirectEntity() instanceof SmallFireball)
            player.server.tell(new TickTask(player.server.getTickCount(), () -> target.setSecondsOnFire(5)));
    }

    /** Return part of a blow as the defender's own RPG hit. The blow's source already carries its RPG total, so it cannot be reused. */
    public static boolean reflect(LivingEntity defender, LivingEntity attacker, float points) {
        if (!(defender instanceof ServerPlayer) || !ExileCharacter.installed()) return false;
        hurt(attacker, defender.damageSources().thorns(defender), points, "Physical");
        return true;
    }

    /** Instant health and instant damage, which Minecraft applies inside the potion itself. */
    public static void dose(MobEffect potion, @Nullable Entity source, @Nullable LivingEntity caster, LivingEntity target,
                            int amplifier, double strength) {
        boolean heals = potion == MobEffects.HEAL, harms = potion == MobEffects.HARM;
        if (!ExileCharacter.installed() || !heals && !harms) {
            potion.applyInstantenousEffect(source, caster, target, amplifier, strength);
        } else if (heals != target.isInvertedHealAndHarm()) {
            int health = (int) (strength * (4 << amplifier) + 0.5);
            if (!ExileHealth.restore(target, health)) target.heal(health);
        } else if (!harms || !OathHooks.harm(target, amplifier, strength)) {
            int points = (int) (strength * (6 << amplifier) + 0.5);
            hurt(target, source == null ? target.damageSources().magic() : target.damageSources().indirectMagic(source, caster), points, "Shadow");
        }
    }

    public static Result strike(ServerPlayer source, LivingEntity target, String element, float base, int level) {
        return strike(Channel.FOCUS, source, target, element, base, level);
    }

    public static Result strike(Channel channel, ServerPlayer source, LivingEntity target, String element, float base, int level) {
        if (!ModList.get().isLoaded("mmorpg")) {
            return target.hurt(source.damageSources().playerAttack(source), base) ? Result.HIT : Result.MISSED;
        }
        try {
            if (Api.INSTANCE == null) return Result.UNAVAILABLE;
            Api api = Api.INSTANCE;
            float amount = api.scaled(base, level);
            Object builder = api.damage.invoke(null, source, target, amount);
            Object weapon = switch (channel) {
                case FOCUS -> api.staff;
                case FLIGHT -> api.bow;
                default -> api.unarmed;
            };
            Object style = switch (channel) {
                case HOST -> api.strength;
                case FLIGHT -> api.dexterity;
                default -> api.magic;
            };
            api.setup.invoke(builder, channel == Channel.AURA ? api.tick : api.hit, weapon, style);
            Object attack = api.build.invoke(builder);
            api.element.invoke(attack, api.elements.getField(element).get(null));
            float before = target.getHealth() + target.getAbsorptionAmount();
            api.activate.invoke(attack);
            return target.getHealth() + target.getAbsorptionAmount() < before || !target.isAlive()
                    ? Result.HIT : Result.MISSED;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            warn(error);
            return Result.UNAVAILABLE;
        }
    }

    private static void warn(Throwable error) {
        if (!warned) Witchery.LOGGER.warn("Mine and Slash focus casting unavailable. Check the installed API version.", error);
        warned = true;
    }

    private record Api(Method scale, Object normal, Method damage, Method setup, Object hit, Object tick, Object staff,
                       Object magic, Object bow, Object unarmed, Object strength, Object dexterity, Method build, Method element, Class<?> elements, Method activate) {
        private static final Api INSTANCE = discover();

        private float scaled(float amount, int level) throws ReflectiveOperationException {
            float result = (float) scale.invoke(normal, amount, (float) Math.max(1, Math.min(100, level)));
            if (!Float.isFinite(result) || result <= 0) throw new IllegalStateException("Invalid RPG damage");
            return result;
        }

        private static Api discover() {
            String base = "com.robertx22.mine_and_slash.";
            String enums = base + "uncommon.enumclasses.";
            String events = base + "uncommon.effectdatas.";
            try {
                var scaling = Class.forName(base + "database.data.stats.StatScaling");
                var factory = Class.forName(events + "EventBuilder");
                var damage = factory.getMethod("ofDamage", LivingEntity.class, LivingEntity.class, float.class);
                var attack = Class.forName(enums + "AttackType");
                var weapon = Class.forName(enums + "WeaponTypes");
                var style = Class.forName(enums + "PlayStyle");
                var elements = Class.forName(enums + "Elements");
                var event = Class.forName(events + "DamageEvent");
                return new Api(scaling.getMethod("scale", float.class, float.class), scaling.getField("NORMAL").get(null),
                        damage, damage.getReturnType().getMethod("setupDamage", attack, weapon, style),
                        attack.getField("hit").get(null), attack.getField("dot").get(null), weapon.getField("staff").get(null), style.getField("INT").get(null),
                        weapon.getField("bow").get(null), weapon.getField("none").get(null),
                        style.getField("STR").get(null), style.getField("DEX").get(null),
                        factory.getMethod("build"), event.getMethod("setElement", elements), elements, event.getMethod("Activate"));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                warn(error);
                return null;
            }
        }
    }
}

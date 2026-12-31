package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/** Isolates the optional Mine and Slash 6.4 API. Never retry an RPG hit as a vanilla hit. */
public final class ExileCombat {
    private ExileCombat() {}
    public enum Result { HIT, MISSED, UNAVAILABLE }
    private static boolean warned;

    public enum Channel { FOCUS, FLIGHT, HOST, WARD, CHARM }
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
            api.setup.invoke(builder, api.hit, weapon, style);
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

    private record Api(Method scale, Object normal, Method damage, Method setup, Object hit, Object staff,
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
                        attack.getField("hit").get(null), weapon.getField("staff").get(null), style.getField("INT").get(null),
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

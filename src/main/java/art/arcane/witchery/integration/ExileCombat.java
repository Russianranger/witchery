package art.arcane.witchery.integration;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Standalone uses Forge's normal damage pipeline for all Chronicle player hits. */
public final class ExileCombat {
    private ExileCombat() {}
    public enum Result { HIT, MISSED, UNAVAILABLE }

    public enum Channel { FOCUS, FLIGHT, HOST, WARD, CHARM }
    public static Result strike(Channel channel, ServerPlayer source, LivingEntity target, String element, float base, int level) {
        return strike(source, target, element, base, level);
    }
    public static Result strike(ServerPlayer source, LivingEntity target, String element, float base, int level) {
        return target.hurt(source.damageSources().playerAttack(source), base) ? Result.HIT : Result.MISSED;
    }
}

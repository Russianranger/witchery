package art.arcane.witchery.mixin;

import art.arcane.witchery.integration.ExileBonds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The friendly fire check comes before everything else in an RPG hit. */
@Pseudo
@Mixin(targets = "com.robertx22.mine_and_slash.uncommon.effectdatas.DamageEvent", remap = false)
abstract class ExileServantDamageMixin {
    @Inject(method = "stopFriendlyFire", at = @At("HEAD"), cancellable = true, require = 0)
    private void witchery$servants(CallbackInfoReturnable<Boolean> result) {
        var verdict = ExileBonds.truce(this);
        if (verdict != null) result.setReturnValue(verdict);
    }
}

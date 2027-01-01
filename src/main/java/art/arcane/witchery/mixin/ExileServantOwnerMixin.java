package art.arcane.witchery.mixin;

import art.arcane.witchery.integration.ExileBonds;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A bound or summoned creature takes its owner's side, like a tamed one. */
@Pseudo
@Mixin(targets = "com.robertx22.mine_and_slash.uncommon.utilityclasses.AllyOrEnemy", remap = false)
abstract class ExileServantOwnerMixin {
    @Inject(method = "resolveOwner", at = @At("HEAD"), cancellable = true, require = 0)
    private static void witchery$servants(Entity caster, CallbackInfoReturnable<Entity> result) {
        var owner = ExileBonds.owner(caster);
        if (owner != null) result.setReturnValue(owner);
    }
}

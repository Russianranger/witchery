package art.arcane.witchery.mixin;

import art.arcane.witchery.chronicle.OathHooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class NativePotionMixin {
    @Inject(method="isInvertedHealAndHarm",at=@At("HEAD"),cancellable=true)
    private void witchery$invert(CallbackInfoReturnable<Boolean> result) {
        if (OathHooks.lich((LivingEntity)(Object)this)) result.setReturnValue(true);
    }
}

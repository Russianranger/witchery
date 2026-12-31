package art.arcane.witchery.mixin;

import art.arcane.witchery.chronicle.OathHooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;

@Mixin(targets="net.minecraft.world.effect.HealOrHarmMobEffect")
public abstract class NativeHarmMixin {
    @Inject(method="applyInstantenousEffect",at=@At("HEAD"),cancellable=true)
    private void witchery$attune(Entity origin,Entity caster,LivingEntity entity,int level,double scale,CallbackInfo ci) {
        if ((Object)this==MobEffects.HARM.value() && OathHooks.harm(entity,level,scale)) ci.cancel();
    }
}

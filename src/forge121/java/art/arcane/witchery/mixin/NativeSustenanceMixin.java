package art.arcane.witchery.mixin;

import art.arcane.witchery.chronicle.OathHooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

@Mixin(FoodData.class)
public abstract class NativeSustenanceMixin {
    // Only change the regeneration produced by food. Never turn a friendly heal into damage.
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;heal(F)V"),require=0)
    private void witchery$sustain(Player player,float amount) {
        float healing=OathHooks.food(player,amount);
        if (healing>0) player.heal(healing);
    }
}

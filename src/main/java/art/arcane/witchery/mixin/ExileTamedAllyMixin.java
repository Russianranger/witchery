package art.arcane.witchery.mixin;

import art.arcane.witchery.integration.ExileBonds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Area skills, mercenaries and summons all ask this before they choose a target. */
@Pseudo
@Mixin(targets = "com.robertx22.mine_and_slash.uncommon.utilityclasses.EntityFinder", remap = false)
abstract class ExileTamedAllyMixin {
    @Inject(method = "isTamedByAlly", at = @At("HEAD"), cancellable = true, require = 0)
    private static void witchery$servants(Player player, LivingEntity target, CallbackInfoReturnable<Boolean> result) {
        if (ExileBonds.friendly(player, target)) result.setReturnValue(true);
    }
}

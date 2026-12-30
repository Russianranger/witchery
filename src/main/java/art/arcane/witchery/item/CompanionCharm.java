package art.arcane.witchery.item;

import art.arcane.witchery.config.WitcheryServerConfig;
import art.arcane.witchery.entity.CovenCompanion;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;

import java.util.List;
import java.util.function.Supplier;

public final class CompanionCharm extends Item {
    private final Supplier<? extends EntityType<? extends CovenCompanion>> companion;

    public CompanionCharm(Supplier<? extends EntityType<? extends CovenCompanion>> companion) {
        super(new Properties().stacksTo(1));
        this.companion = companion;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer owner) || owner instanceof FakePlayer || owner.isSpectator()
                || !WitcheryServerConfig.CHRONICLE_ENABLED.get()) return InteractionResult.FAIL;
        var level = owner.serverLevel();
        var pos = context.getClickedPos().relative(context.getClickedFace());
        var stack = context.getItemInHand();
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || level.isOutsideBuildHeight(pos) || !level.mayInteract(owner, pos)
                || !owner.mayUseItemAt(pos, context.getClickedFace(), stack)) return InteractionResult.FAIL;
        var pet = companion.get().create(level);
        if (pet == null) return InteractionResult.FAIL;
        pet.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, owner.getYRot(), 0);
        if (!level.noCollision(pet) || !level.getFluidState(pos).isEmpty()
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP))
            return InteractionResult.FAIL;
        pet.tame(owner);
        pet.setPersistenceRequired();
        pet.setOrderedToSit(true);
        if (stack.hasCustomHoverName()) pet.setCustomName(stack.getHoverName());
        if (!level.addFreshEntity(pet)) return InteractionResult.FAIL;
        if (!owner.getAbilities().instabuild) stack.shrink(1);
        level.broadcastEntityEvent(pet, (byte)7);
        return InteractionResult.CONSUME;
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable("tooltip.witchery.companion_charm"));
    }
}

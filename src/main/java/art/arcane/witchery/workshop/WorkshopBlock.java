package art.arcane.witchery.workshop;

import art.arcane.witchery.block.StationBlock;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class WorkshopBlock extends StationBlock {
    private final Fitting.Tool tool;

    public WorkshopBlock(Fitting.Tool tool) {
        super(Properties.copy(Blocks.CRAFTING_TABLE).noOcclusion(),
                Shapes.or(box(1, 0, 2, 15, 10, 14), box(0, 10, 1, 16, 12, 15),
                        box(1, 12, 4, 15, 15, 12)));
        this.tool = tool;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && !player.isSpectator()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                    new WorkshopMenu(id, inventory, tool, ContainerLevelAccess.create(level, pos)), getName()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

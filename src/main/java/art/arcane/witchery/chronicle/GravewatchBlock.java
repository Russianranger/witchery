package art.arcane.witchery.chronicle;

import art.arcane.witchery.registry.WitcheryBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class GravewatchBlock extends BaseEntityBlock {
    static final IntegerProperty HEAD =
            IntegerProperty.create("head", 0, Ward.values().length - 1);

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEAD);
    }

    private static final VoxelShape OUTLINE = Shapes.or(box(1, 0, 1, 15, 3, 15), box(3, 3, 3, 13, 16, 13));

    @Override public VoxelShape getShape(BlockState state, BlockGetter level,
            BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    public GravewatchBlock() {
        super(Properties.of().strength(4, 9).noOcclusion().lightLevel(state -> 8));
        registerDefaultState(stateDefinition.any().setValue(HEAD, 0));
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Gravewatch(pos, state); }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack item) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Gravewatch watch) watch.assign(placer);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof Gravewatch watch) watch.inspect(player, player.getItemInHand(hand));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, WitcheryBlockEntities.GRAVEWATCH.get(), Gravewatch::tick);
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Gravewatch watch ? 3 * watch.tier() : 0;
    }
}

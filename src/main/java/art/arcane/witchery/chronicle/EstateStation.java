package art.arcane.witchery.chronicle;

import art.arcane.witchery.registry.WitcheryBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Locale;

/** A station is inert until a reader attunes it. No chunk tickets or per-block tickers. */
public final class EstateStation extends Block {
    public enum Kind {
        COVENANT_HEARTH(1, "Home within 32 blocks. A redstone signal suspends production."),
        GRAND_ALTAR(2, "Reduce the power cost of each paid work shift."),
        SPIRIT_WELL(2, "Medium shifts produce spectral dust. Recharge a familiar charm here."),
        GREENHOUSE(1, "Cultivate herbs and brew infusions in Apothecary."),
        SOUL_FORGE(3, "Promote bound undead and grow living armour."),
        BINDING_CHAMBER(3, "Recover lost reliquaries and pledge to patrons."),
        OBSERVATORY(2, "Forecast events and study the heavens."),
        ENCHANTED_GRANARY(1, "Double your provisions and increase storage."),
        ARCANE_LIBRARY(2, "Research circle modifiers. Train witches faster."),
        WITCHING_POST(1, "Collect nearby commissions and coordinate clan work."),
        BROOM_LANDING_PAD(2, "Recall unoccupied personal brooms in range."),
        MIRROR_NEXUS(4, "Prepare realm challenges and unlock the final trials.");

        final int rank;
        final String use;
        Kind(int rank, String use) { this.rank = rank; this.use = use; }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        Block block() { return WitcheryBlocks.ESTATE.get(id()).get(); }
        String title() { return block().getName().getString(); }
    }
    private final Kind kind;
    public EstateStation(Kind kind) {
        super(Properties.of().strength(3, 8).noOcclusion().lightLevel(state -> 7));
        this.kind = kind;
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(player.getItemInHand(hand).getItem() instanceof FieldGrimoire)) {
            if (!level.isClientSide) player.displayClientMessage(Component.literal("Use your Field Grimoire • " + kind.use), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player instanceof ServerPlayer reader && level.mayInteract(player, pos)) {
            var book = Chronicle.get(reader, true);
            if (book != null) book.notifyPlayer(Homestead.link(book, kind, pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

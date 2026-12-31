package art.arcane.witchery.workshop;

import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.registry.WitcheryBlocks;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;

import static art.arcane.witchery.workshop.Fitting.Socket.*;

/** Socket and item IDs, never enum ordinals, are persisted on the original tool. */
public enum Fitting {
    GALE_SHAFT(SHAFT), SUMMIT_SHAFT(SHAFT), HARE_SHAFT(SHAFT), SWALLOW_SHAFT(SHAFT),
    ANCHOR_BRUSH(BRUSH), CRAB_BRUSH(BRUSH), OTTER_BRUSH(BRUSH), KESTREL_BRUSH(BRUSH),
    OWLSIGHT_CHARM(CHARM), SENTINEL_CHARM(CHARM), GLEANER_CHARM(CHARM), DOWN_CHARM(CHARM),
    SWIFT_GRIP(GRIP), STEADY_GRIP(GRIP), COMPASS_GRIP(GRIP), MIRROR_GRIP(GRIP),
    COMET_CORE(CORE), STILLWATER_CORE(CORE), BALM_CORE(CORE), ALEMBIC_CORE(CORE),
    TRACKER_TIP(TIP), RIME_TIP(TIP), LODESTONE_TIP(TIP), WARDEN_TIP(TIP),
    GRAVEBELL_CORE(CORE),
    PALLBEARER_TIP(TIP),
    FUNERAL_WICK_TIP(TIP),
    HEARTWOOD_CORE(CORE),
    GRAFTING_KNIFE_TIP(TIP),
    THORN_NEEDLE_TIP(TIP),
    INQUEST_CORE(CORE),
    SILVER_TINE_TIP(TIP),
    BELL_TONGUE_TIP(TIP),
    CHALICE_CORE(CORE),
    IVORY_FANG_TIP(TIP),
    BATS_EAR_TIP(TIP),
    MOONFANG_CORE(CORE),
    PACK_WHISTLE_TIP(TIP),
    WHITE_CLAW_TIP(TIP),
    COVENANT_CORE(CORE),
    NOTARYS_QUILL_TIP(TIP),
    BRIMSTONE_NAIL_TIP(TIP),
    LOOKING_GLASS_CORE(CORE),
    SEERS_LENS_TIP(TIP),
    DREAM_NEEDLE_TIP(TIP);

    public enum Tool {
        BROOM, WAND;
        public boolean accepts(ItemStack stack) {
            return stack.is(this == BROOM ? WitcheryIngredient.ENCHANTED_BROOM.item() : WitcheryItems.getRequired("mysticbranch").get());
        }
        public Block station() {
            return this == BROOM ? WitcheryBlocks.BROOM_BENCH.get() : WitcheryBlocks.WAND_TABLE.get();
        }
        public Socket socket(int row) {
            return switch (row) {
                case 0 -> this == BROOM ? SHAFT : GRIP;
                case 1 -> this == BROOM ? BRUSH : CORE;
                case 2 -> this == BROOM ? CHARM : TIP;
                default -> throw new IllegalArgumentException("Unknown socket row");
            };
        }
    }

    public enum Socket {
        SHAFT(Tool.BROOM, 0), BRUSH(Tool.BROOM, 1), CHARM(Tool.BROOM, 2),
        GRIP(Tool.WAND, 0), CORE(Tool.WAND, 1), TIP(Tool.WAND, 2);
        public final Tool tool;
        public final int row;
        private final String key = name().toLowerCase(Locale.ROOT);

        Socket(Tool tool, int row) {
            this.tool = tool;
            this.row = row;
        }
        public Component label() { return Component.translatable("workshop.witchery." + key); }

        public Fitting on(ItemStack stack) {
            var data = stack.getTagElement(TAG);
            if (data == null || !tool.accepts(stack) || row >= sockets(stack) && !(this == TIP && sockets(stack) == 2)) return null;
            var part = BY_ID.get(data.getString(key));
            return part != null && part.socket == this ? part : null;
        }

        void set(ItemStack toolStack, Fitting part) {
            CompoundTag data = toolStack.getOrCreateTagElement(TAG);
            if (part == null) data.remove(key);
            else data.putString(key, part.id);
            if (data.isEmpty()) toolStack.removeTagKey(TAG);
        }
    }

    static final String TAG = "WitcheryWorkshop";
    private static final java.util.Map<String, Fitting> BY_ID = new java.util.HashMap<>();
    static {
        for (Fitting part : values()) BY_ID.put(part.id, part);
    }

    public final Socket socket;
    public final String id = name().toLowerCase(Locale.ROOT);
    Fitting(Socket socket) { this.socket = socket; }
    public Item item() { return WitcheryItems.WORKSHOP.get(id).get(); }
    public Component detail() { return Component.translatable("workshop.witchery." + id); }
    public static int sockets(ItemStack stack) {
        var data = stack.getTagElement(TAG);
        return data == null ? 1 : net.minecraft.util.Mth.clamp(data.getInt("Sockets"), 1, 3);
    }

    public static void describe(ItemStack stack, List<Component> lines, Tool tool) {
        int count = sockets(stack);
        lines.add(Component.translatable("workshop.witchery.capacity", count, tool.station().getName()).withStyle(ChatFormatting.GOLD));
        for (int i = 0; i < (tool == Tool.WAND && count == 2 ? 3 : count); i++) {
            var socket = tool.socket(i);
            var part = socket.on(stack);
            if (part != null) lines.add(Component.literal("  ").append(part.item().getDescription()).withStyle(ChatFormatting.AQUA));
        }
    }
}

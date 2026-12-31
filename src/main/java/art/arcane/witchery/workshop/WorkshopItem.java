package art.arcane.witchery.workshop;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public final class WorkshopItem extends Item {
    public final Fitting part;
    final int capacity;

    public WorkshopItem(Fitting part, int capacity) {
        super(new Properties());
        this.part = part;
        this.capacity = capacity;
    }

    boolean fits(Fitting.Tool tool) {
        return (part != null && part.socket.tool == tool) || capacity > 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flags) {
        if (part != null) {
            lines.add(part.socket.label().copy().append(" • ").append(part.socket.tool.station().getName()).withStyle(ChatFormatting.GOLD));
            lines.add(part.detail().copy().withStyle(ChatFormatting.AQUA));
        } else lines.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.AQUA));
    }
}

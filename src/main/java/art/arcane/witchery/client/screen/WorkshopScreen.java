package art.arcane.witchery.client.screen;

import art.arcane.witchery.workshop.Fitting;
import art.arcane.witchery.workshop.WorkshopItem;
import art.arcane.witchery.workshop.WorkshopMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class WorkshopScreen extends AbstractContainerScreen<WorkshopMenu> {
    private final Button[] buttons = new Button[4];
    private final int accent;

    public WorkshopScreen(WorkshopMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 248;
        imageHeight = 220;
        accent = menu.tool == Fitting.Tool.BROOM ? 0xff93dbc2 : 0xffd1b5ff;
    }

    private static Component label(String suffix) {
        return Component.translatable("workshop.witchery." + suffix);
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < 4; i++) {
            int action = i;
            buttons[i] = addRenderableWidget(Button.builder(i == 0 ? label("apply") : Component.literal("−"), clicked -> {
                if (minecraft != null && minecraft.gameMode != null && menu.enabled(action))
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
            }).bounds(leftPos + (i == 0 ? 12 : 219), topPos + (i == 0 ? 74 : 27 + (i - 1) * 23),
                    i == 0 ? 80 : 18, 18).build());
            if (i > 0) buttons[i].setTooltip(net.minecraft.client.gui.components.Tooltip.create(label("remove")));
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xff1e1b22);
        g.renderOutline(x + 2, y + 2, imageWidth - 4, imageHeight - 4, 0xff907754);
        g.fill(x + 6, y + 6, x + 242, y + 22, 0xff3b3030);
        g.fill(x + 7, y + 98, x + 241, y + 128, 0xff302a35);
        for (var slot : menu.slots) {
            int sx = x + slot.x, sy = y + slot.y;
            g.fill(sx, sy, sx + 16, sy + 16, 0xff46404b);
            g.renderOutline(sx - 1, sy - 1, 18, 18, slot.index < 2 ? accent : 0xff62565a);
        }
        for (int i = 0; i < 3; i++) {
            int top = y + 25 + i * 23;
            g.fill(x + 101, top, x + 239, top + 22, 0xff332e35);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 11, 10, 0xffffe7b8);
        var tool = menu.equipment();
        int count = tool.isEmpty() ? 0 : Fitting.sockets(tool);
        g.drawString(font, count + " / 3", 205, 10, accent);
        g.drawCenteredString(font, label("tool"), 28, 30, accent);
        g.drawCenteredString(font, label("part"), 76, 30, accent);
        g.drawCenteredString(font, "+", 52, 50, 0xffead5ac);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        Component status = label(menu.state().name().toLowerCase(Locale.ROOT));
        if (menu.enabled(0) && menu.input().getItem() instanceof WorkshopItem item && item.part != null)
            status = item.part.detail();
        for (int i = 0; i < 3; i++) {
            var socket = menu.tool.socket(i);
            var part = socket.on(tool);
            int row = 25 + i * 23;
            g.drawString(font, socket.label(), 126, row + 2, accent);
            var description = part == null ? label(i >= count && !(menu.tool == Fitting.Tool.WAND && count == 2) ? "sealed" : "free") : part.item().getDescription();
            g.drawString(font, font.plainSubstrByWidth(description.getString(), 90), 126, row + 12, part == null ? 0xffb0a6ac : 0xfff6edd7);
            if (part != null) {
                g.renderItem(new ItemStack(part.item()), 105, row + 3);
                if (mx >= 101 && mx < 218 && my >= row && my < row + 22) status = part.detail();
            }
        }
        g.drawWordWrap(font, status, 13, 104, 222, 0xffeee2cd);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        for (int i = 0; i < buttons.length; i++) buttons[i].active = menu.enabled(i);
        buttons[0].setMessage(menu.enabled(0) ? label(menu.state().name().toLowerCase(Locale.ROOT)) : label("apply"));
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}

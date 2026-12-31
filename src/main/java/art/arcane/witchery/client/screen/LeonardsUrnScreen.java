package art.arcane.witchery.client.screen;

import art.arcane.witchery.menu.LeonardsUrnMenu;
import art.arcane.witchery.infusion.SymbolSpell;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class LeonardsUrnScreen extends AbstractContainerScreen<LeonardsUrnMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("witchery", "textures/gui/urn.png");

    public LeonardsUrnScreen(LeonardsUrnMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 184;
        inventoryLabelY = 90;
    }

    @Override protected void init() {
        super.init();
        for (int i = 0; i < menu.urnSlots(); i++) {
            int well = i;
            var button = Button.builder(Component.literal(Integer.toString(i + 1)), b -> {
                if (minecraft.gameMode != null)
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, well);
            }).bounds(leftPos + 8, topPos + 17 + 18 * i, 25, 16).build();
            button.setTooltip(Tooltip.create(Component.literal("Select well " + (i + 1) + " • "
                    + SymbolSpell.urnSpell(i).gesture() + "\nSneak-use with a Mystic Branch in your off hand.")));
            addRenderableWidget(button);
        }
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mx, int my) {
        super.renderLabels(graphics, mx, my);
        for (int i = 0; i < menu.urnSlots(); i++) {
            var slot = menu.getSlot(i);
            graphics.drawString(font, String.valueOf(i + 1), i == 2 ? slot.x - 10 : slot.x + 19, slot.y + 5,
                    menu.selectedWell() == i ? 0xFFDE6B : 0xF5E7DA, true);
        }
        graphics.drawString(font, "Well " + (menu.selectedWell() + 1), 133, 24, 0x452818, false);
        graphics.drawCenteredString(font, SymbolSpell.urnSpell(menu.selectedWell()).gesture(), 150, 37, 0xFFF0AE);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int i = 0; i < menu.urnSlots(); i++) {
            var slot = menu.getSlot(i);
            if (i == menu.selectedWell())
                graphics.fill(leftPos + slot.x - 2, topPos + slot.y - 2, leftPos + slot.x + 18, topPos + slot.y + 18, 0xFFF6B52A);
            graphics.blit(TEXTURE, leftPos + slot.x - 1, topPos + slot.y - 1, imageWidth, 0, 18, 18);
        }
    }
}

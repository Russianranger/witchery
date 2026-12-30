package art.arcane.witchery.client;

import art.arcane.witchery.chronicle.FieldGrimoire.*;
import art.arcane.witchery.network.WitcheryNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Server supplies all progress and actions. Standard buttons preserve focus navigation. */
public final class GrimoireScreen extends Screen {
    private static final String[] TABS = {"Paths", "Bonds", "Nights", "Journey", "Talents", "Relics"};
    private static final int PAPER = 0xfff1e4bd, INK = 0xff30251e, GREEN = 0xff153e37, GOLD = 0xffdfb768;
    private Page page;
    private int x, y, ticks;
    private boolean pending;
    private Button action;

    private GrimoireScreen(Page page) {
        super(Component.literal("Field Grimoire"));
        this.page = page;
    }

    public static void show(Page page) {
        var client = Minecraft.getInstance();
        if (client.screen instanceof GrimoireScreen screen) {
            screen.pending = false;
            screen.page = page;
            screen.refresh();
        } else if (page.open() && client.screen == null) client.setScreen(new GrimoireScreen(page));
    }

    @Override protected void init() {
        x = (width - 300) / 2;
        y = (height - 212) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int target = i;
            button(9 + i * 47, 27, 46, TABS[i], () -> request(target, 0, false));
        }
        button(8, 181, 36, "<", () -> turn(-1));
        button(256, 181, 36, ">", () -> turn(1));
        action = button(48, 181, 148, "", () -> request(page.tab(), page.index(), true));
        button(200, 181, 52, "Close", this::onClose);
        refresh();
    }

    private void refresh() {
        action.setMessage(Component.literal(page.action()));
        action.active = page.enabled();
    }

    private Button button(int dx, int dy, int width, String text, Runnable command) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> command.run())
                .bounds(x + dx, y + dy, width, 20).build());
    }

    private void turn(int amount) {
        request(page.tab(), Math.floorMod(page.index() + amount, page.total()), false);
    }

    private void request(int tab, int index, boolean act) {
        if (pending) return;
        pending = true;
        ticks = 0;
        WitcheryNetwork.requestGrimoire(new Request(tab, index, page.profile(), act ? page.action() : ""));
    }

    @Override public void tick() {
        if (minecraft == null || minecraft.player == null ||
                !minecraft.player.isHolding(stack -> stack.getItem() instanceof art.arcane.witchery.chronicle.FieldGrimoire)) {
            onClose();
            return;
        }
        if (++ticks == 20 && !pending) request(page.tab(), page.index(), false);
        if (pending && ticks >= 120) onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fill(x, y, x + 300, y + 212, GREEN);
        g.fill(x + 5, y + 52, x + 295, y + 176, PAPER);
        g.drawString(font, "FIELD GRIMOIRE", x + 11, y + 10, GOLD, false);
        g.drawString(font, page.profile(), x + 288 - font.width(page.profile()), y + 10, PAPER, false);
        int tab = x + 9 + page.tab() * 47;
        g.fill(tab, y + 48, tab + 46, y + 50, GOLD);
        g.drawString(font, page.title(), x + 16, y + 62, INK, false);
        g.drawString(font, (page.index() + 1) + " / " + page.total(), x + 250, y + 62, GREEN, false);
        g.drawString(font, page.status(), x + 16, y + 76, 0xff82502a, false);
        g.drawWordWrap(font, Component.literal(page.text()), x + 16, y + 93, 268, INK);
        g.fill(x + 16, y + 157, x + 232, y + 163, 0xffd4c59b);
        g.fill(x + 16, y + 157, x + 16 + 216 * Math.min(page.goal(), page.progress()) / Math.max(1, page.goal()), y + 163, GREEN);
        g.drawString(font, page.progress() + " / " + page.goal(), x + 240, y + 156, INK, false);
        super.render(g, mx, my, partial);
    }
}

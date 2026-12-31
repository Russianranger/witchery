package art.arcane.witchery.client;

import art.arcane.witchery.chronicle.FieldGrimoire;
import art.arcane.witchery.chronicle.Ledger.*;
import art.arcane.witchery.network.WitcheryNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;

public final class LedgerScreen extends Screen {
    private final GrimoireScreen parent;
    private View page;
    private EditBox search;
    private final Button[] rows = new Button[5];
    private List<Line> filtered;
    private int x, y, first, wait, age;
    private String query = "";
    private final Button[] petals = new Button[8];
    private Button wheelButton, previous, next;
    private boolean wheel;
    private List<Line> choices = List.of();

    private LedgerScreen(View page, GrimoireScreen parent) {
        super(Component.literal("Field ledger"));
        this.parent = parent;
        this.page = page;
    }
    public static void show(View page) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof LedgerScreen screen) {
            screen.wait = 0;
            screen.age = 0;
            var reset = screen.page.section() != page.section();
            screen.page = page;
            if (reset) { screen.wheel = false; screen.first = 0; screen.search.setValue(""); }
            screen.refresh();
        } else if (mc.screen instanceof GrimoireScreen book) mc.setScreen(new LedgerScreen(page, book));
        else if (mc.screen == null && page.crystal() && mc.player != null
                && mc.player.isHolding(s -> s.getItem() instanceof FieldGrimoire))
            mc.setScreen(new LedgerScreen(page, null));
    }

    @Override protected void init() {
        x = (width - 308) / 2;
        y = (height - 226) / 2;
        button(7, 6, 48, "Index", () -> request(0, ""));
        button(251, 6, 50, parent == null ? "Close" : "Book", this::onClose);
        search = addRenderableWidget(new EditBox(font, x + 10, y + 31, 288, 16, Component.literal("Search")));
        search.setHint(Component.literal("Search this section…"));
        search.setValue(query);
        for (int i = 0; i < rows.length; i++) {
            int slot = i;
            rows[i] = button(8, 52 + i * 28, 292, "", () -> click(slot));
            rows[i].setHeight(17);
        }
        search.setResponder(text -> { query = text; first = 0; refresh(); });
        previous = button(7, 199, 31, "<", () -> move(-5));
        next = button(270, 199, 31, ">", () -> move(5));
        wheelButton = button(245, 30, 56, "Wheel", this::switchMode);
        for (int i = 0; i < petals.length; i++) {
            int j = i;
            petals[i] = button(0, 0, 78, "", () -> choose(j));
        }
        refresh();
    }

    private Button button(int dx, int dy, int w, String label, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(x + dx, y + dy, w, 19).build());
    }
    private void move(int amount) {
        first = Mth.clamp(first + amount, 0, Math.max(0, (filtered.size() - 1) / 5 * 5));
        refresh();
    }
    private void switchMode() {
        if (choices.isEmpty()) return;
        wheel = !wheel;
        setFocused(null);
        refresh();
    }
    private void choose(int i) {
        if (wheel && i >= 0 && i < choices.size()) request(page.section(), choices.get(i).key());
    }
    @Override public boolean keyPressed(int code, int scan, int mods) {
        if (!search.isFocused() && !choices.isEmpty()) {
            if (code == 82) { switchMode(); return true; }
            if (wheel && code >= 49 && code <= 56) { choose(code - 49); return true; }
            if (wheel && code == 256) { switchMode(); return true; }
        }
        return super.keyPressed(code, scan, mods);
    }
    private void refresh() {
        choices = page.lines().stream().filter(l -> l.key().startsWith("wheel")
                || l.detail().equals("Order your nearby bound undead")
                || l.detail().startsWith("Give ") && l.detail().endsWith(" a new order"))
                .filter(l -> !l.key().isEmpty()).limit(8).toList();
        if (choices.isEmpty()) wheel = false;
        previous.visible = next.visible = search.visible = !wheel;
        wheelButton.visible = !choices.isEmpty();
        wheelButton.setMessage(Component.literal(wheel ? "List" : "Wheel"));
        search.setWidth(choices.isEmpty() ? 288 : 228);
        for (int i = 0; i < petals.length; i++) {
            var petal = petals[i];
            petal.visible = wheel && i < choices.size();
            if (!petal.visible) continue;
            var line = choices.get(i);
            double a = Math.PI * 2 * i / choices.size();
            petal.setX(x + 115 + (int) Math.round(105 * Math.sin(a)));
            petal.setY(y + 112 - (int) Math.round(61 * Math.cos(a)));
            String label = line.key().startsWith("wheel") ? line.label() : (i + 1) + " " + line.label();
            petal.setMessage(Component.literal(font.plainSubstrByWidth(label, 72)));
            petal.setTooltip(Tooltip.create(Component.literal(line.label() + "\n" + line.detail())));
        }
        String needle = query.toLowerCase(Locale.ROOT).trim();
        filtered = page.lines().stream().filter(l -> (l.label() + " " + l.detail())
                .toLowerCase(Locale.ROOT).contains(needle)).toList();
        if (first >= filtered.size()) first = 0;
        for (int i = 0; i < rows.length; i++) {
            var row = rows[i];
            row.visible = !wheel && first + i < filtered.size();
            if (!row.visible) continue;
            Line line = filtered.get(first + i);
            row.setMessage(Component.literal(font.plainSubstrByWidth(line.label(), 282)));
            row.active = !line.key().isEmpty();
            row.setTooltip(Tooltip.create(Component.literal(line.label() + "\n" + line.detail())));
        }
    }
    private void click(int i) {
        String key = filtered.get(first + i).key();
        if (key.startsWith("#")) request(Integer.parseInt(key.substring(1)), "");
        else request(page.section(), key);
    }
    private void request(int section, String key) {
        if (wait > 0) return;
        wait = 12;
        WitcheryNetwork.requestLedger(new Request(section, page.profile(), key));
    }
    @Override public void tick() {
        if (minecraft.player == null || !minecraft.player.isHolding(s -> s.getItem() instanceof FieldGrimoire)) {
            minecraft.setScreen(null);
            return;
        }
        if (wait > 0) wait--;
        search.tick();
        if (++age >= 100 && wait == 0 && page.section() != 0 && page.lines().size() < 100 && !wheel) {
            age = 0;
            request(page.section(), "");
        }
    }
    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        if (!wheel) move(delta < 0 ? 5 : -5);
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fill(x, y, x + 308, y + 226, 0xff123c35);
        g.fill(x + 4, y + 50, x + 304, y + 194, 0xfff1e4bd);
        g.drawCenteredString(font, page.title() + (wheel ? "" : "  " + (1 + first / 5) + "/" + Math.max(1, (filtered.size() + 4) / 5)),
                x + 154, y + 11, 0xffffda82);
        if (wheel) {
            g.drawCenteredString(font, "1 – " + choices.size(), x + 154, y + 111, 0xff195b47);
            g.drawCenteredString(font, "R • List", x + 154, y + 124, 0xff195b47);
        }
        for (int i = 0; !wheel && i < 5 && i + first < filtered.size(); i++)
            g.drawString(font, font.plainSubstrByWidth(filtered.get(i + first).detail(), 290),
                    x + 9, y + 70 + 28 * i, 0xff30251e, false);
        String status = page.result().isEmpty() ? wheel ? "Choose an order • R to return" : "Hover for details • Scroll to turn" : page.result();
        g.drawCenteredString(font, font.plainSubstrByWidth(status, 225), x + 154, y + 205, 0xfff1e4bd);
        super.render(g, mx, my, partial);
    }
}

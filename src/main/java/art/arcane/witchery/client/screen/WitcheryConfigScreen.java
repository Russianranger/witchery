package art.arcane.witchery.client.screen;

import art.arcane.witchery.config.ConfigDraft;
import art.arcane.witchery.config.WitcheryClientConfig;
import art.arcane.witchery.config.WitcheryCommonConfig;
import art.arcane.witchery.config.WitcheryServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Forge's Mods / Config entry. All changes are local, with no configuration packets. */
public final class WitcheryConfigScreen extends Screen {
    private enum Tab {
        CLIENT(WitcheryClientConfig.SPEC), GENERAL(WitcheryCommonConfig.SPEC), WORLD(WitcheryServerConfig.SPEC);

        final ForgeConfigSpec spec;
        Tab(ForgeConfigSpec spec) { this.spec = spec; }

        boolean available(Minecraft game) {
            if (!spec.isLoaded()) return false;
            if (this == CLIENT) return true;
            var server = game.getSingleplayerServer();
            // A multiplayer connection can replace the server spec with synced values.
            if (server != null) return !server.isPublished();
            return this == GENERAL && game.getConnection() == null;
        }
    }

    private final Screen parent;
    private final Map<Tab, ConfigDraft> drafts = new EnumMap<>(Tab.class);
    private Tab tab = Tab.CLIENT;
    private int page;
    private int pages;
    private String search = "";
    private Button save;
    private EditBox filter;

    public WitcheryConfigScreen(Screen parent) {
        super(message("title"));
        this.parent = parent;
    }

    private static MutableComponent message(String key, Object... args) {
        return Component.translatable("config.witchery." + key, args);
    }

    private static Component label(ConfigDraft.Entry entry) {
        String readable = entry.key().replace(".", " / ").replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ");
        return Component.translatableWithFallback("config.witchery.option." + entry.key(),
                Character.toUpperCase(readable.charAt(0)) + readable.substring(1));
    }

    @Override
    protected void init() {
        clearWidgets();
        int span = Math.min(470, width - 16);
        int x = (width - span) / 2;
        int third = (span - 4) / 3;
        for (Tab choice : Tab.values()) {
            MutableComponent title = message(choice.name().toLowerCase(Locale.ROOT));
            if (tab == choice) title.withStyle(ChatFormatting.GOLD);
            Button button = addRenderableWidget(Button.builder(title, b -> {
                tab = choice;
                search = "";
                page = 0;
                init();
            }).bounds(x + choice.ordinal() * (third + 2), 24, third, 20).build());
            button.active = tab != choice && choice.available(minecraft);
            if (!choice.available(minecraft)) button.setTooltip(Tooltip.create(message("locked")));
        }

        ConfigDraft draft = drafts.computeIfAbsent(tab, key -> new ConfigDraft(key.spec));
        List<ConfigDraft.Entry> options = draft.entries().stream().filter(entry ->
                (label(entry).getString() + " " + entry.key()).toLowerCase(Locale.ROOT)
                        .contains(search.toLowerCase(Locale.ROOT))).toList();
        int count = Math.max(1, (height - 126) / 22);
        pages = Math.max(1, (options.size() + count - 1) / count);
        page = Math.min(page, pages - 1);
        filter = addRenderableWidget(new EditBox(font, x + 1, 49, span - 2, 16, message("search")));
        filter.setHint(message("search"));
        filter.setMaxLength(90);
        filter.setValue(search);
        filter.setResponder(value -> {
            // EditBox also fires its callback when the cursor moves without changing the query.
            if (value.equals(search)) return;
            int cursor = filter.getCursorPosition();
            search = value;
            page = 0;
            init();
            setFocused(filter);
            filter.moveCursorTo(cursor);
        });

        for (int i = 0; i < count && page * count + i < options.size(); i++) {
            addOption(options.get(page * count + i), x, 70 + 22 * i, span);
        }
        int nav = height - 52;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; init(); })
                .bounds(x, nav, 32, 20).build()).active = page > 0;
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; init(); })
                .bounds(x + span - 32, nav, 32, 20).build()).active = page + 1 < pages;
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(x, height - 26, third, 20).build());
        addRenderableWidget(Button.builder(message("reset_page"), b -> {
            options.stream().skip((long) page * count).limit(count).forEach(ConfigDraft.Entry::reset);
            init();
        }).bounds(x + third + 2, height - 26, third, 20).build());
        save = addRenderableWidget(Button.builder(message("save"), b -> {
            if (!canSave()) return;
            drafts.values().forEach(ConfigDraft::apply);
            onClose();
        }).bounds(x + 2 * (third + 2), height - 26, third, 20).build());
        save.setTooltip(Tooltip.create(message("restart")));
    }

    private void addOption(ConfigDraft.Entry entry, int x, int y, int span) {
        Component name = label(entry);
        MutableComponent tip = name.copy().append("\n").append(entry.key());
        if (entry.rule().getComment() != null) tip.append("\n").append(entry.rule().getComment());
        var range = entry.rule().getRange();
        if (range != null) tip.append("\n").append(message("range", range.getMin(), range.getMax()));
        if (entry.list()) tip.append("\n").append(message("separator"));
        if (entry.rule().needsWorldRestart()) tip.append("\n").append(message("restart"));
        int control = entry.list() ? span / 2 : Math.min(130, span / 3);
        int left = span - control - 4;
        Component caption = font.width(name) > left - 10
                ? Component.literal(font.plainSubstrByWidth(name.getString(), left - 20) + "…") : name;
        addRenderableWidget(Button.builder(caption, b -> { entry.reset(); init(); })
                .bounds(x, y, left, 20).tooltip(Tooltip.create(tip.copy().append("\n").append(message("reset_one")))).build());
        int right = x + span - control;
        if (entry.toggle()) {
            boolean enabled = Boolean.parseBoolean(entry.text());
            addRenderableWidget(Button.builder(enabled ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF, b -> {
                entry.edit(Boolean.toString(!Boolean.parseBoolean(entry.text())));
                b.setMessage(Boolean.parseBoolean(entry.text()) ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
            }).bounds(right, y, control, 20).tooltip(Tooltip.create(tip)).build());
        } else {
            EditBox field = addRenderableWidget(new EditBox(font, right + 1, y + 1, control - 2, 18, name));
            field.setMaxLength(Math.max(32767, entry.text().length()));
            field.setValue(entry.text());
            field.setTextColor(entry.valid() ? 0xffffff : 0xff7777);
            field.setTooltip(Tooltip.create(tip));
            field.setResponder(text -> {
                entry.edit(text);
                field.setTextColor(entry.valid() ? 0xffffff : 0xff7777);
            });
        }
    }

    private boolean canSave() {
        return drafts.entrySet().stream().allMatch(e -> e.getKey().available(minecraft) && e.getValue().valid());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 9, 0xffdf98);
        save.active = canSave();
        Component status = save.active ? message("page", page + 1, pages) : message("invalid");
        graphics.drawCenteredString(font, status, width / 2, height - 46, save.active ? 0xffffff : 0xff7777);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}

package art.arcane.witchery.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** A screen-local edit buffer. Paging, resizing and cancelling never mutate the live spec. */
public final class ConfigDraft {
    private final ForgeConfigSpec spec;
    private final List<Entry> entries = new ArrayList<>();

    public ConfigDraft(ForgeConfigSpec spec) {
        this.spec = spec;
        collect(spec.getValues());
    }

    private void collect(UnmodifiableConfig section) {
        for (Object child : section.valueMap().values()) {
            if (child instanceof UnmodifiableConfig group) {
                collect(group);
            } else if (child instanceof ForgeConfigSpec.ConfigValue<?> value) {
                entries.add(new Entry(value, spec.getSpec().get(value.getPath())));
            }
        }
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public boolean valid() {
        return entries.stream().allMatch(Entry::valid);
    }

    public boolean apply() {
        if (!spec.isLoaded() || !valid()) return false;
        boolean changed = false;
        for (Entry entry : entries) {
            if (!Objects.equals(entry.initial, entry.parsed)) {
                entry.value.set(entry.parsed);
                changed = true;
            }
        }
        if (changed) spec.save();
        return true;
    }

    public static final class Entry {
        private final ForgeConfigSpec.ConfigValue<Object> value;
        private final ForgeConfigSpec.ValueSpec rule;
        private final Object initial;
        private String text;
        private Object parsed;

        @SuppressWarnings("unchecked")
        private Entry(ForgeConfigSpec.ConfigValue<?> value, ForgeConfigSpec.ValueSpec rule) {
            this.value = (ForgeConfigSpec.ConfigValue<Object>) value;
            this.rule = rule;
            this.initial = value.get();
            text = format(initial);
            parsed = initial;
        }

        private static String format(Object value) {
            if (value instanceof List<?> list) return String.join(" | ", list.stream().map(Object::toString).toList());
            return value.toString();
        }

        public String key() { return String.join(".", value.getPath()); }
        public String text() { return text; }
        public ForgeConfigSpec.ValueSpec rule() { return rule; }
        public boolean toggle() { return initial instanceof Boolean; }
        public boolean list() { return initial instanceof List<?>; }
        public boolean valid() { return parsed != null; }

        public void reset() {
            parsed = value.getDefault();
            text = format(parsed);
        }

        public void edit(String input) {
            text = input;
            parsed = null;
            if (text.equals(format(initial))) {
                parsed = initial;
                return;
            }
            Object candidate;
            String raw = input.trim();
            try {
                if (initial instanceof Integer) {
                    candidate = Integer.parseInt(raw);
                } else if (initial instanceof Double) {
                    double number = Double.parseDouble(raw);
                    if (!Double.isFinite(number)) return;
                    candidate = number;
                } else if (toggle()) {
                    if (!raw.equals("true") && !raw.equals("false")) return;
                    candidate = Boolean.valueOf(raw);
                } else if (list()) {
                    // Commas belong to legacy item metadata, e.g. witchery:ingredient,46.
                    List<String> parts = raw.isEmpty() ? List.of()
                            : Arrays.stream(raw.split("\\|", -1)).map(String::trim).toList();
                    if (parts.stream().anyMatch(String::isEmpty)) return;
                    candidate = parts;
                } else {
                    candidate = raw;
                }
            } catch (NumberFormatException ignored) {
                return;
            }
            if (rule.test(candidate)) parsed = candidate;
        }
    }
}

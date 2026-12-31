package art.arcane.witchery.chronicle;

import art.arcane.witchery.workshop.Fitting;
import art.arcane.witchery.world.DreamTravel;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;

import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** History is character-local. FTB observes account-wide vanilla advancements and never grants gameplay state. */
final class FieldNotes {
    record Goal(String chapter, String key, String title, String text, String trigger) {}
    static final Map<String, Goal> GOALS = load();
    static final Map<String, String> TRIGGERS = triggers();

    private static Map<String, Goal> load() {
        var goals = new LinkedHashMap<String, Goal>();
        var stream = FieldNotes.class.getResourceAsStream("/data/witchery/ledger/goals.json");
        if (stream == null) throw new IllegalStateException("Missing Witchery field notes");
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var o = entry.getAsJsonObject();
                var goal = new Goal(o.get("chapter").getAsString(), o.get("key").getAsString(),
                        o.get("title").getAsString(), o.get("text").getAsString(), o.get("trigger").getAsString());
                if (goals.put(goal.key, goal) != null) throw new IllegalStateException("Duplicate goal " + goal.key);
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return goals;
    }

    private static Map<String, String> triggers() {
        var result = new java.util.HashMap<String, String>();
        for (var goal : GOALS.values()) if (!goal.trigger.isEmpty()) result.put(goal.trigger, goal.key);
        return result;
    }

    static void mark(Chronicle b, String key) {
        if (key == null || !GOALS.containsKey(key) || b.data.getBoolean("goal_" + key)) return;
        b.data.putBoolean("goal_" + key, true);
        b.award("ledger/" + key.toLowerCase(Locale.ROOT));
    }
    static void deed(Chronicle b, ChronicleRules.Deed deed) {
        mark(b, deed.key() + b.count(deed));
    }

    static void scan(Chronicle b) {
        if (DreamTravel.isSpiritWalking(b.player)) return;
        if (!b.data.getBoolean("masterySynced")) new OathPlay(b.player,b.data).syncMastery();
        for (var item : b.player.getInventory().items) {
            if (item.isEmpty()) continue;
            var name = BuiltInRegistries.ITEM.getKey(item.getItem());
            if (!name.getNamespace().equals("witchery")) continue;
            mark(b, TRIGGERS.get("item:" + name.getPath()));
            if (item.getTagElement("WitcheryWorkshop") != null)
                for (var socket : Fitting.Socket.values()) if (socket.on(item) != null)
                    mark(b, "fit_" + socket.name().toLowerCase(Locale.ROOT));
        }
        int trust = b.trust(b.species());
        for (int i = 4; i <= Math.min(16, trust); i += 4) mark(b, "trust" + i);
    }

    static void page(Ledger l) {
        scan(l.b);
        var chapters = new LinkedHashMap<String, java.util.List<Goal>>();
        for (var goal : GOALS.values()) {
            if (goal.key.startsWith("mastery_") != (l.section == Ledger.Section.MASTERY)) continue;
            chapters.computeIfAbsent(goal.chapter, ignored -> new java.util.ArrayList<>()).add(goal);
            if (goal.trigger.startsWith("deed:")) {
                var fields = goal.trigger.split(":");
                if (l.b.data.getInt(fields[1]) >= Integer.parseInt(fields[2])) mark(l.b, goal.key);
            }
            boolean complete = l.b.data.getBoolean("goal_" + goal.key);
            l.note((complete ? "✓ " : "◇ ") + goal.title, goal.chapter + " • " + goal.text);
        }
        for (var entry : chapters.entrySet()) {
            var goals = entry.getValue();
            long completed = goals.stream().filter(g -> l.b.data.getBoolean("goal_" + g.key)).count();
            String id = "prize_" + goals.get(0).key;
            boolean paid = l.b.data.getBoolean(id);
            l.row((paid ? "✓ " : "") + "Reward • " + entry.getKey() + " " + completed + "/" + goals.size(),
                    paid ? "Already claimed on this character" : "Seal this chapter for one Lucid Thread and three bottles of enchanting.",
                    id, !paid && completed == goals.size(), () -> {
                        if (l.b.data.getBoolean(id)) return;
                        l.b.data.putBoolean(id, true);
                        l.give(art.arcane.witchery.registry.WitcheryItems.LUCID_THREAD.get(), 1);
                        l.give(net.minecraft.world.item.Items.EXPERIENCE_BOTTLE, 3);
                    });
        }
    }
}

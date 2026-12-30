package art.arcane.witchery.config;

import art.arcane.witchery.Witchery;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ConfigDraftTests {
    private static ConfigDraft.Entry entry(ConfigDraft draft, String key) {
        return draft.entries().stream().filter(e -> e.key().equals(key)).findFirst().orElseThrow();
    }

    @GameTest(template = "qa_coven_arena")
    public static void editsAreStagedAndValidated(GameTestHelper test) {
        var builder = new ForgeConfigSpec.Builder();
        var flag = builder.define("flag", true);
        var weight = builder.defineInRange("weight", 2, 1, 10);
        var opacity = builder.defineInRange("opacity", 0.3, 0.1, 1.0);
        var books = builder.defineListAllowEmpty("books", List.of("minecraft:book"), v -> v instanceof String);
        builder.push("chronicle");
        var enabled = builder.define("enabled", true);
        builder.pop();
        var spec = builder.build();
        spec.acceptConfig(CommentedConfig.inMemory());
        var cancelled = new ConfigDraft(spec);
        entry(cancelled, "flag").edit("false");
        var draft = new ConfigDraft(spec);
        test.assertTrue(entry(draft, "flag").text().equals("true"), "Closing an edit leaked a live value");
        entry(draft, "chronicle.enabled").edit("false");
        entry(draft, "weight").edit("11");
        test.assertTrue(!draft.apply() && enabled.get() && weight.get() == 2, "Invalid save partially applied");
        entry(draft, "weight").edit("6");
        entry(draft, "opacity").edit("NaN");
        test.assertTrue(!draft.valid(), "Non-finite config value");
        entry(draft, "opacity").edit("0.8");
        entry(draft, "books").edit("witchery:ingredient,46 | minecraft:book");
        flag.set(false);
        test.assertTrue(draft.apply() && !enabled.get() && !flag.get() && weight.get() == 6 && opacity.get() == 0.8,
                "Edits did not save or clobbered an unrelated change");
        test.assertTrue(books.get().equals(List.of("witchery:ingredient,46", "minecraft:book")), "Lost item metadata");
        var defaults = new ConfigDraft(spec);
        entry(defaults, "weight").reset();
        entry(defaults, "books").edit("");
        test.assertTrue(defaults.apply() && weight.get() == 2 && books.get().isEmpty(), "Reset or empty list failed");
        var world = new ConfigDraft(WitcheryServerConfig.SPEC);
        test.assertTrue(world.entries().size() > 100 && entry(world, "chronicle.enabled").toggle(),
                "Missing world or Chronicle settings");
        test.succeed();
    }
}

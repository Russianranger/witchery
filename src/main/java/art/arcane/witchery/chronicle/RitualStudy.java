package art.arcane.witchery.chronicle;

import art.arcane.witchery.power.AltarPower;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.registry.WitcheryRecipes;
import art.arcane.witchery.ritual.ItemRiteRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.item.WitcheryIngredient.*;
import static net.minecraft.world.effect.MobEffects.*;

final class RitualStudy {
    enum Sky {
        DAWN("First light, ticks 0–1499", "Regeneration", MANDRAKE_ROOT.item()),
        RAIN("Stand in falling rain", "Water breathing", BELLADONNA_FLOWER.item()),
        THUNDER("Open sky in a thunderstorm", "Absorption", SPECTRAL_DUST.item()),
        ECLIPSE("Eclipse omen at night", "Sight and luck", WitcheryItems.PRISM_SHARD.get());
        final String window, boon;
        final Item specimen;
        Sky(String window, String boon, Item specimen) { this.window = window; this.boon = boon; this.specimen = specimen; }
        boolean visible(Chronicle b, BlockPos pos) {
            var level = b.player.serverLevel();
            if (level.dimension() != Level.OVERWORLD || !level.hasChunkAt(pos) || !level.canSeeSky(pos.above())) return false;
            return switch (this) {
                case DAWN -> Math.floorMod(b.time(), 24000) < 1500;
                case RAIN -> level.isRainingAt(pos.above());
                case THUNDER -> level.isThundering();
                case ECLIPSE -> Adventures.Omen.on(b.day()) == Adventures.Omen.ECLIPSE && ChronicleRules.isNight(b.time());
            };
        }
    }
    static void page(Ledger l) {
        var b = l.b;
        boolean study = Homestead.linked(b, ARCANE_LIBRARY) && Homestead.linked(b, OBSERVATORY);
        var d = b.data;
        for (var sky : Sky.values()) {
            boolean known = d.getBoolean("paper" + sky);
            boolean armed = sky.name().equals(d.getString("skySeal"));
            boolean open = sky.visible(b, l.p.blockPosition());
            String requirement = known ? "Prepare with 1 glowstone dust. A successful outdoor rite in this window spends it."
                    : "Study at Library and Observatory with paper and " + sky.specimen.getDescription().getString() + ".";
            l.row((armed ? "★ " : known ? "Attune " : "Research ") + sky + (open ? " • now" : ""),
                    sky.window + " • " + sky.boon + ". " + requirement, "sky" + sky + known,
                    !armed && (known ? !d.contains("skySeal") : study && open), () -> {
                        if (known) {
                            if (l.pay(Items.GLOWSTONE_DUST, 1)) d.putString("skySeal", sky.name());
                            return;
                        }
                        if (l.count(Items.PAPER) == 0) { l.result = "Need one sheet of paper"; return; }
                        if (l.pay(sky.specimen, 1) && l.pay(Items.PAPER, 1)) d.putBoolean("paper" + sky, true);
                    });
        }
        l.row("Forget prepared sky seal", "Keeps the research. Spent glowstone is lost.",
                "skyClear" + d.getString("skySeal"), d.contains("skySeal"), () -> d.remove("skySeal"));
        var altar = AltarPower.nearest(l.p.serverLevel(), l.p.blockPosition());
        int power = altar == null ? 0 : (int) altar.power();
        l.note("Rite recipes • altar " + power, "Search by name or ingredient. ✓ in pack, − missing. Checks main inventory only. Place actual offerings and chalk at the circle.");
        var recipes = l.p.level().getRecipeManager().getAllRecipesFor(WitcheryRecipes.ITEM_RITE.get()).stream()
                .sorted(Comparator.comparing(ItemRiteRecipe::id)).toList();
        for (var recipe : recipes) {
            if (l.rows.size() >= 250) { l.note("More recipes", "This view lists the first 250 entries."); break; }
            var required = recipe.sacrifices();
            var got = match(required, l.p.getInventory().items);
            var ingredients = new ArrayList<String>();
            for (int i = 0; i < required.size(); i++) {
                var choices = required.get(i).getItems();
                String item = choices.length == 0 ? "custom offering" : choices[0].getHoverName().getString();
                ingredients.add((got[i] ? "✓ " : "− ") + item + (choices.length > 1 ? " or equivalent" : ""));
            }
            String rings = recipe.rings().stream().map(r -> r.pattern() + " " + r.glyph().getName().getString())
                    .collect(Collectors.joining(", "));
            String needs = recipe.livingOffering() == null ? "" : " • Living offering " + recipe.livingOffering().getDescription().getString();
            int missing = Math.max(0, recipe.power() - power);
            l.note(recipe.id().getPath().replace('_', ' ') + " • " + recipe.power() + " power",
                    String.join(", ", ingredients) + needs + " • " + rings + (missing > 0 ? " • Need " + missing + " more power" : "")
                    + (recipe.nightOnly() ? " • Night" : recipe.dayOnly() ? " • Day" : ""));
        }
    }

    /** Find a matching per unit, including repeated ingredients and overlapping Forge tags. Never mutate a stack. */
    static boolean[] match(List<Ingredient> ingredients, List<ItemStack> stock) {
        int n = ingredients.size();
        var result = new boolean[n];
        if (n == 0 || n > 64) return result;
        var units = new ArrayList<ItemStack>();
        for (var stack : stock) if (!stack.isEmpty())
            for (int i = 0; i < Math.min(n, stack.getCount()); i++) units.add(stack);
        var owners = new int[units.size()];
        java.util.Arrays.fill(owners, -1);
        for (int i = 0; i < n; i++) result[i] = fit(i, ingredients, units, owners, new boolean[units.size()]);
        return result;
    }

    private static boolean fit(int i, List<Ingredient> needs, List<ItemStack> units, int[] owners, boolean[] seen) {
        for (int j = 0; j < units.size(); j++) {
            if (seen[j] || !needs.get(i).test(units.get(j))) continue;
            seen[j] = true;
            if (owners[j] == -1 || fit(owners[j], needs, units, owners, seen)) {
                owners[j] = i;
                return true;
            }
        }
        return false;
    }
    static void complete(Chronicle b, BlockPos pos) {
        for (var sky : Sky.values()) if (sky.name().equals(b.data.getString("skySeal")) && sky.visible(b, pos)) {
            b.data.remove("skySeal");
            if (LocalAffairs.onsite(b) && LocalAffairs.center(b).distSqr(pos) <= 1024) LocalAffairs.help(b, 1);
            switch (sky) {
                case DAWN -> PathPerks.give(b.player, REGENERATION, 12);
                case RAIN -> PathPerks.give(b.player, WATER_BREATHING, 120);
                case THUNDER -> PathPerks.give(b.player, ABSORPTION, 60);
                case ECLIPSE -> { PathPerks.give(b.player, NIGHT_VISION, 180); PathPerks.give(b.player, LUCK, 120); }
            }
            b.notifyPlayer(sky + " • " + sky.boon);
        }
    }
}

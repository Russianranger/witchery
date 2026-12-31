package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.item.GuideBookItem;
import art.arcane.witchery.item.GuideBookPages;
import art.arcane.witchery.registry.WitcheryItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.UUID;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.Specializations.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class PathTests {
    private static final String ROOM = "qa_coven_arena";
    private static final ExileCharacter SLOT = new ExileCharacter("slot_0", 80, true);

    private static FakePlayer reader(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "PathReader"));
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(5, 2, 5))));
        return player;
    }

    @GameTest(template = ROOM)
    public static void booksHaveDistinctSurvivalRecipes(GameTestHelper test) {
        var level = test.getLevel();
        var grid = new TransientCraftingContainer(new CraftingMenu(0, reader(test).getInventory()), 2, 2);
        grid.setItem(0, new ItemStack(Items.FEATHER));
        grid.setItem(1, new ItemStack(Items.BOOK));
        grid.setItem(2, new ItemStack(Items.INK_SAC));
        for (var extra : new net.minecraft.world.item.Item[]{Items.AIR, Items.WHEAT_SEEDS, Items.AMETHYST_SHARD}) {
            grid.setItem(3, new ItemStack(extra));
            var expected = extra == Items.AIR ? Items.WRITABLE_BOOK
                    : extra == Items.WHEAT_SEEDS ? WitcheryItems.FIELD_GRIMOIRE.get() : WitcheryItems.SEVEN_PATHS.get();
            var recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, level);
            test.assertTrue(recipes.size() == 1 && recipes.get(0).assemble(grid, level.registryAccess()).is(expected),
                    "Expected a unique recipe for " + expected + " but found " + recipes.size());
        }
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void allPathsReachSixRanksWithOrderedChoices(GameTestHelper test) {
        var player = reader(test);
        var state = WitcheryPlayerDataProvider.get(player).orElseThrow(IllegalStateException::new);
        var book = Chronicle.open(player, SLOT, true);
        book.add(Deed.DREAM);
        for (Path path : Path.values()) {
            state.setVampireLevel(path == Path.VAMPIRE ? 1 : 0);
            state.setWerewolfLevel(path == Path.WOLF ? 1 : 0);
            if (book.active() != path) book.chooseOrCast(path);
            test.assertTrue(book.active() == path && book.training(path) == 0, "Fresh " + path);
            for (int rank = 2; rank <= 6; rank++) {
                int target = path.threshold(rank);
                for (int i = book.training(path); i < target - 1; i++) book.add(path.deed);
                test.assertTrue(path.rank(book.training(path)) == rank - 1, "Early rank " + rank + " for " + path);
                select(book, rank, 1);
                book.add(path.deed);
                var build = training(book, path);
                test.assertTrue(build.rank() == rank && build.next() == Math.max(3, rank), "Threshold " + rank + " for " + path);
                if (rank == 2) continue;
                var page = FieldGrimoire.page(book, 4, rank - 1);
                test.assertTrue(page.enabled() && page.paired(), "Both choices shown " + path + " " + rank);
                TalentPages.act(book, page, page.command(0));
                select(book, rank, 1);
                var chosen = FieldGrimoire.page(book, 4, rank - 1);
                test.assertTrue(!chosen.enabled() && chosen.choices().selected() == 0, "Selected once " + path);
            }
            book.add(path.deed);
            test.assertTrue(book.training(path) == path.threshold(6), "Capped training " + path);
        }
        test.assertTrue(cooldown(6, 8) - 300 == 520 && RelicFocus.power(6, 4) == 22.5F, "Endgame balance");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void legacyCreditKeepsChoicesAndTimersPerSlot(GameTestHelper test) {
        var player = reader(test);
        var book = Chronicle.open(player, SLOT, true);
        book.data.remove("sixRanks");
        book.data.putInt("study_HEDGE", 5);
        book.data.putString("branch_HEDGE", "BRIAR");
        book.data.putInt("study_HUNTER", 15);
        book.data.putString("branch_HUNTER", "TRACKER");
        book.data.putString("vow_HUNTER", "KINSHIP");
        book.data.putInt("study_WOLF", 4);
        book.data.putString("branch_WOLF", "BAT");
        book.data.putInt("study_DEMONOLOGIST", 6);
        book.data.putLong("pathAfter", book.clock() + 600);
        book.data.putInt("stage", 3);
        var upgraded = Chronicle.open(player, SLOT, false);
        test.assertTrue(upgraded.training(Path.HEDGE) == 15 && training(upgraded, Path.HEDGE).branch() == Branch.BRIAR,
                "Legacy branch kept");
        test.assertTrue(upgraded.training(Path.HUNTER) == 30 && training(upgraded, Path.HUNTER).vow() == Vow.KINSHIP,
                "Inactive legacy vow kept");
        test.assertTrue(upgraded.training(Path.WOLF) == 4 && upgraded.training(Path.DEMONOLOGIST) == 6,
                "No credit for another path's branch or unspent ranks");
        test.assertTrue(upgraded.stage() == 3 && upgraded.remaining("pathAfter") == 30, "Other progress intact");
        var saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy();
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved.copy());
        var reload = Chronicle.open(player, SLOT, false);
        test.assertTrue(reload.training(Path.HUNTER) == 30 && saved.equals(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)),
                "Reload does not reapply credit");
        var fresh = Chronicle.open(player, new ExileCharacter("slot_1", 80, true), true);
        test.assertTrue(fresh.training(Path.HEDGE) == 0 && fresh.stage() == 0, "Slot isolation");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void everyBranchHasTwoDistinctTechniques(GameTestHelper test) {
        var player = reader(test);
        var arts = new HashSet<PathArt>();
        for (Path path : Path.values()) {
            for (int side = 0; side <= 1; side++) {
                var branch = Branch.forPath(path, side);
                test.assertTrue(branch.path == path && arts.add(branch.left) && arts.add(branch.right), "Unique pair for " + branch);
                branch.left.invoke(player);
                branch.right.invoke(player);
            }
        }
        test.assertTrue(arts.size() == 28 && PathArt.values().length == 28, "All 28 techniques execute");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void livingAndTwinArtsRespectDeedsCooldownAndReset(GameTestHelper test) {
        var player = reader(test);
        var book = Chronicle.open(player, SLOT, true);
        book.data.putInt("study_HEDGE", 75);
        select(book, 5, 1);
        select(book, 6, 1);
        test.assertTrue(training(book, Path.HEDGE).next() == 3, "No skipping prerequisites");
        for (int rank = 3; rank <= 6; rank++) select(book, rank, rank < 5 ? 0 : 1);
        book.add(Deed.HUNT);
        test.assertTrue(book.remaining("artAfter") == 0, "Unrelated deed");
        book.add(Deed.HERB);
        test.assertTrue(player.hasEffect(MobEffects.DIG_SPEED) && !player.hasEffect(MobEffects.ABSORPTION)
                && book.remaining("artAfter") == 30 && book.remaining("pathAfter") == 0, "Living Art at cap");
        player.removeEffect(MobEffects.DIG_SPEED);
        book.add(Deed.HERB);
        test.assertTrue(!player.hasEffect(MobEffects.DIG_SPEED), "Passive rate limit");
        var profile = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy();
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, profile);
        book = Chronicle.open(player, SLOT, false);
        test.assertTrue(training(book, Path.HEDGE).mastery() == Mastery.LIVING && book.remaining("artAfter") == 30,
                "Living Art persists");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        reset(book);
        reset(book);
        test.assertTrue(training(book, Path.HEDGE).next() == 3 && player.getOffhandItem().getCount() == 1
                && book.remaining("artAfter") == 30 && book.training(Path.HEDGE) == 75, "One reset, no cooldown bypass");
        for (int rank = 3; rank <= 6; rank++) select(book, rank, 0);
        player.addEffect(new MobEffectInstance(MobEffects.WITHER, 100));
        test.assertTrue(book.chooseOrCast(Path.HEDGE) && player.hasEffect(MobEffects.ABSORPTION)
                && player.hasEffect(MobEffects.DIG_SPEED) && !player.hasEffect(MobEffects.WITHER), "Twin Art casts both");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void staleMessagesCannotSpendChoices(GameTestHelper test) {
        var player = reader(test);
        var book = Chronicle.open(player, SLOT, true);
        book.data.putInt("study_HEDGE", 75);
        select(book, 3, 0);
        select(book, 4, 1);
        var page = FieldGrimoire.page(book, 4, 4);
        var request = new FieldGrimoire.Request(4, 4, page.profile(), page.command(1));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            request.write(buf);
            test.assertTrue(FieldGrimoire.Request.read(buf).matches(page), "Valid action round trip");
        } finally {
            buf.release();
        }
        select(book, 5, 2);
        test.assertTrue(training(book, Path.HEDGE).art() == null, "Malformed side");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.AMETHYST_SHARD));
        reset(book);
        select(book, 3, 1);
        select(book, 4, 1);
        var changed = FieldGrimoire.page(book, 4, 4);
        test.assertTrue(changed.enabled() && !request.matches(changed)
                && !new FieldGrimoire.Request(4, 4, "another", changed.command(1)).matches(changed),
                "Old branch or wrong character");
        book.data.putString("art_HEDGE", "GATHERER");
        book.data.putString("mastery_HEDGE", "TWIN");
        test.assertTrue(training(book, Path.HEDGE).next() == 5, "A technique from another branch cannot activate mastery");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void guideCoversAllBranchesAndKeepsBookmarks(GameTestHelper test) {
        var level = test.getLevel();
        var recipe = level.getRecipeManager().byKey(ResourceLocation.parse("witchery:book_seven_paths")).orElseThrow();
        var stack = recipe.getResultItem(level.registryAccess()).copy();
        test.assertTrue(stack.is(WitcheryItems.SEVEN_PATHS.get()) && GuideBookItem.volume(stack) == GuideBookItem.Volume.PATHS,
                "Guide registration and recipe");
        var pages = GuideBookPages.entries(GuideBookItem.Volume.PATHS, level, 0);
        test.assertTrue(pages.size() == 86 && GuideBookItem.Volume.fromPath("book_seven_paths") == GuideBookItem.Volume.PATHS,
                "Guide page count");
        for (var branch : Branch.values()) {
            var entry = pages.stream().filter(p -> p.title().getString().equals(branch.title)).findFirst().orElseThrow();
            test.assertTrue(entry.text().stream().anyMatch(line -> line.getString().contains(branch.left.title))
                    && entry.text().stream().anyMatch(line -> line.getString().contains(branch.right.title)), "Guide covers " + branch);
        }
        for (var path : Path.values()) {
            var spread = pages.subList(74,pages.size()).stream()
                    .filter(p -> p.title().getString().equals(path.title+" workings")).findFirst().orElseThrow();
            test.assertTrue(spread.text().size()==5, "Two trials and three fittings for "+path);
            for (var part : Oath.values()) if (part.path==path && (part.rank==3 || part.rank<=0))
                test.assertTrue(spread.text().stream().anyMatch(line -> line.getString().startsWith(part.label)),
                        "Guide covers "+part.label);
        }
        GuideBookItem.setBookmark(stack, 17);
        test.assertTrue(GuideBookItem.bookmark(stack.copy()) == 17, "Bookmark survives copying");
        test.succeed();
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.integration.ResidentCompat;
import art.arcane.witchery.world.WitcheryDimensions;
import com.mojang.authlib.GameProfile;
import com.robertx22.mine_and_slash.database.registry.ExileDB;
import com.robertx22.mine_and_slash.uncommon.datasaving.Load;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.AdvancementTask;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Compiled only inside the scratch project built by tools/cte_smoke.py. */
@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class PackInteropTests {
    @GameTest(template = "qa_coven_arena")
    public static void sleepingBellLoadsAsEightLinkedQuests(GameTestHelper test) {
        var file = ServerQuestFile.INSTANCE;
        test.assertTrue(file != null, "FTB Quests did not initialize");
        var chapter = file.getChapter(0x65AA001000000001L);
        test.assertTrue(chapter != null && chapter.getQuests().size() == 8, "Sleeping Bell chapter did not load");
        Quest previous = null;
        for (int i = 1; i <= 8; i++) {
            Quest quest = file.getQuest(0x65AA001100000000L + i);
            test.assertTrue(quest != null && quest.getQuestChapter() == chapter, "Wrong quest parent at " + i);
            test.assertTrue(quest.getTasks().size() == 1 && quest.getTasksAsList().get(0) instanceof AdvancementTask,
                    "Each milestone must track one advancement");
            var tag = new CompoundTag();
            quest.getTasksAsList().get(0).writeData(tag);
            var seal = ChronicleRules.Chapter.values()[i - 1].name().toLowerCase(Locale.ROOT);
            test.assertTrue(tag.getString("advancement").equals("witchery:chronicle/" + seal),
                    "Mismatched seal for " + i);
            test.assertTrue(quest.streamDependencies().toList().equals(previous == null ? List.of() : List.of(previous)),
                    "Broken chain at " + i);
            previous = quest;
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void openLoaderInstallsMineAndSlashRanges(GameTestHelper test) {
        int[][] ranges = {{50, 65}, {65, 80}, {80, 100}};
        int i = 0;
        for (var key : List.of(WitcheryDimensions.DREAM, WitcheryDimensions.MIRROR, WitcheryDimensions.TORMENT)) {
            var level = test.getLevel().getServer().getLevel(key);
            test.assertTrue(level != null, "Missing level " + key.location());
            var actual = ExileDB.getDimensionConfig(level);
            test.assertTrue(actual != null && key.location().toString().equals(actual.dimension_id)
                            && actual.min_lvl == ranges[i][0] && actual.max_lvl == ranges[i][1],
                    "Unexpected Mine and Slash settings for " + key.location());
            i++;
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void livingMcaResidentsCountForRites(GameTestHelper test) {
        for (String sex : List.of("male", "female")) {
            var id = ResourceLocation.parse("mca:" + sex + "_villager");
            var type = ForgeRegistries.ENTITY_TYPES.getValue(id);
            test.assertTrue(type != null && ResidentCompat.replacesVillager(type), "Resident registry match for " + id);
            test.assertTrue(type.create(test.getLevel()) instanceof Villager, "Inherited villager interactions for " + id);
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void focusesUseLiveMineAndSlashDamage(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RelicTester"));
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(test.absolutePos(new net.minecraft.core.BlockPos(5, 2, 5))));
        var unit = Load.Unit(player);
        int initial = unit.getLevel();
        try {
            var profile = ExileCharacter.current(player);
            var book = Chronicle.open(player, profile, true);
            book.data.putInt("stage", 5);
            for (var faction : Faction.values()) {
                unit.setLevel(faction.level - 1);
                var below = Chronicle.open(player, ExileCharacter.current(player), false);
                test.assertTrue(RelicFocus.blocked(below, faction) != null, "Early access to " + faction);
                unit.setLevel(faction.level);
                book = Chronicle.open(player, ExileCharacter.current(player), false);
                var focus = (RelicFocus) faction.focus();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(focus));
                boolean landed = false;
                // Mine and Slash can evade a hit. Each attempt uses a fresh target.
                for (int attempt = 0; attempt < 5 && !landed; attempt++) {
                    var foe = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                    foe.setPos(player.position().add(2, 0, 0));
                    foe.setNoAi(true);
                    level.addFreshEntity(foe);
                    try {
                        book.data.remove("focusAfter");
                        float before = foe.getHealth();
                        var result = focus.cast(book, foe);
                        test.assertTrue(result != art.arcane.witchery.integration.ExileCombat.Result.UNAVAILABLE,
                                "Mine and Slash damage API failed for " + faction);
                        landed = result == art.arcane.witchery.integration.ExileCombat.Result.HIT && foe.getHealth() < before;
                    } finally {
                        foe.discard();
                    }
                }
                test.assertTrue(landed && book.remaining("focusAfter") == 8, "No RPG damage for " + faction);
                book.data.remove("focusAfter");
            }
        } finally {
            unit.setLevel(initial);
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void mineAndSlashLevelChangeUnlocksHunter(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "ChronicleTester"));
        var unit = Load.Unit(player);
        var initial = unit.getLevel();
        try {
            unit.setLevel(9);
            var first = ExileCharacter.current(player);
            test.assertTrue(first.inPack() && first.level() == 9, "Expected the live level below the threshold");
            var book = Chronicle.open(player, first, true);
            book.add(ChronicleRules.Deed.HERB);
            test.assertTrue(!book.available(ChronicleRules.Path.HUNTER), "Hunter gated below 10");
            unit.setLevel(10);
            var next = ExileCharacter.current(player);
            var unlocked = Chronicle.open(player, next, false);
            test.assertTrue(next.level() == 10 && unlocked != null && unlocked.count(ChronicleRules.Deed.HERB) == 1
                    && unlocked.available(ChronicleRules.Path.HUNTER), "Level 10 unlocks Hunter without resetting training");
        } finally {
            unit.setLevel(initial);
        }
        test.succeed();
    }
}

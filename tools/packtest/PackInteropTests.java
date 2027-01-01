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
    public static void atlasParticipantsAndReplay(GameTestHelper test) {
        test.assertTrue(ExileAtlas.subscribed, "Server map-clear callback registered");
        var a = PerkTests.reader(test);
        var b = PerkTests.reader(test);
        var observer = PerkTests.reader(test);
        var clear = new com.robertx22.dungeon_realm.api.OnMapFullyClearedEvent(
                "fixture", List.of(a.player, b.player), false, false, test.getLevel(), a.player.blockPosition());
        String run = UUID.randomUUID().toString();
        ExileAtlas.credit(clear, run);
        test.assertTrue(a.data.getBoolean("routeClue") && b.data.getBoolean("routeClue")
                && !observer.data.getBoolean("routeClue"), "Only participants get a route choice");
        a.data.remove("routeClue");
        ExileAtlas.credit(clear, run);
        test.assertTrue(!a.data.getBoolean("routeClue"), "Replaying a clear cannot replace a spent clue");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void fieldNotesMatchEveryQuest(GameTestHelper test) {
        var file = ServerQuestFile.INSTANCE;
        int[] sizes = {12, 15, 15, 12, 15, 18, 12, 15, 15, 20, 15, 20, 15, 15, 24,
                5, 5, 5, 5, 5, 5, 5};
        var goals = FieldNotes.GOALS.values().iterator();
        for (int i = 0; i < sizes.length; ++i) {
            long id = 0x65AB000000000000L + ((long) (i + 1) << 32);
            var chapter = file.getChapter(id);
            test.assertTrue(chapter != null && chapter.getQuests().size() == sizes[i], "Missing journal " + (i + 1));
            for (int step = 1; step <= sizes[i]; ++step) {
                var goal = goals.next();
                var quest = file.getQuest(id + 0x10000L + step);
                test.assertTrue(quest != null && quest.getQuestChapter() == chapter && quest.getTasks().size() == 1
                        && quest.getTasksAsList().get(0) instanceof AdvancementTask, "Missing field note " + goal.key());
                var tag = new CompoundTag();
                quest.getTasksAsList().get(0).writeData(tag);
                var path = "witchery:chronicle/ledger/" + goal.key().toLowerCase(Locale.ROOT);
                test.assertTrue(path.equals(tag.getString("advancement")) && test.getLevel().getServer()
                        .getAdvancements().getAdvancement(ResourceLocation.parse(path)) != null, "Bad FTB link " + goal.key());
            }
        }
        test.assertTrue(!goals.hasNext(), "No orphan notes");
        test.succeed();
    }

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
    public static void sevenPathsLoadsIndependentTalentRoutes(GameTestHelper test) {
        var file = ServerQuestFile.INSTANCE;
        var chapter = file.getChapter(0x65AA002000000001L);
        test.assertTrue(chapter != null && chapter.getQuests().size() == 28, "Missing optional talent journal");
        int row = 0;
        for (var path : ChronicleRules.Path.values()) {
            Quest previous = null;
            int rank = 3;
            for (String step : List.of("branch", "vow", "art", "mastery")) {
                var quest = file.getQuest(0x65AA002100000001L + row * 4 + rank - 3);
                test.assertTrue(quest != null && quest.getQuestChapter() == chapter && quest.getTasks().size() == 1
                        && quest.getTasksAsList().get(0) instanceof AdvancementTask, "Bad choice task " + path + step);
                test.assertTrue(quest.streamDependencies().toList().equals(previous == null ? List.of() : List.of(previous)),
                        "No dependencies on other paths or the main campaign");
                var tag = new CompoundTag();
                quest.getTasksAsList().get(0).writeData(tag);
                var id = ResourceLocation.parse("witchery:chronicle/paths/" + path.name().toLowerCase(Locale.ROOT) + "_" + step);
                test.assertTrue(id.toString().equals(tag.getString("advancement"))
                        && test.getLevel().getServer().getAdvancements().getAdvancement(id) != null,
                        "Resolved talent advancement for " + path + " rank " + rank);
                previous = quest;
                rank++;
            }
            row++;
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

    @GameTest(template = "qa_coven_arena", timeoutTicks = 180)
    public static void focusesUseLiveMineAndSlashDamage(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RelicTester"));
        var pos = test.absolutePos(new net.minecraft.core.BlockPos(5, 2, 5));
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
        level.addNewPlayer(player);
        var unit = Load.Unit(player);
        int initial = unit.getLevel();
        var targets = new java.util.ArrayList<net.minecraft.world.entity.monster.Husk>();
        var book = Chronicle.open(player, ExileCharacter.current(player), true);
        book.data.putInt("stage", 5);
        for (int x = 0; x <= 5; x++) {
            level.setBlockAndUpdate(pos.offset(x, -1, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            for (int y = 0; y <= 2; y++) level.setBlockAndUpdate(pos.offset(x, y, 0),
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        for (var faction : Faction.values()) {
            unit.setLevel(faction.level);
            var foe = net.minecraft.world.entity.EntityType.HUSK.create(level);
            foe.setPos(player.position().add(2 + faction.ordinal(), 0, 0));
            foe.setNoAi(true);
            level.addFreshEntity(foe);
            Load.Unit(foe).SetMobLevelAtSpawn(player);
            targets.add(foe);
        }
        unit.setLevel(60);
        for (int x : List.of(1, 5)) {
            var husk = net.minecraft.world.entity.EntityType.HUSK.create(level);
            husk.setPos(player.position().add(x, 0, 0));
            husk.setNoAi(true);
            level.addFreshEntity(husk);
            Load.Unit(husk).SetMobLevelAtSpawn(player);
            targets.add(husk);
        }
        // Spawn protection and the initial RPG stat calculation must finish on both sides.
        test.startSequence().thenWaitUntil(() -> test.assertTrue(unit.immuneTicks <= 0
                && targets.stream().allMatch(target -> target.tickCount >= 30 && Load.Unit(target).immuneTicks <= 0
                && !Load.Unit(target).needsToBeGivenStats()), "Waiting for Mine and Slash combatants"))
        .thenExecute(() -> {
            try {
                for (var faction : Faction.values()) {
                    var foe = targets.get(faction.ordinal());
                    unit.setLevel(faction.level - 1);
                    var below = Chronicle.open(player, ExileCharacter.current(player), false);
                    test.assertTrue(RelicFocus.blocked(below, faction) != null, "Early access to " + faction);
                    unit.setLevel(faction.level);
                    var current = Chronicle.open(player, ExileCharacter.current(player), false);
                    var focus = (RelicFocus) faction.focus();
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(focus));
                    test.assertTrue(RelicFocus.blocked(current, faction) == null && player.hasLineOfSight(foe),
                            "Focus readiness and sight check failed");
                    float before = foe.getHealth();
                    var result = focus.cast(current, foe);
                    Witchery.LOGGER.info("{} focus at RPG level {} gave {} on target health {} -> {}", faction,
                            unit.getLevel(), result, before, foe.getHealth());
                    test.assertTrue(result != art.arcane.witchery.integration.ExileCombat.Result.UNAVAILABLE,
                            "Mine and Slash damage API failed for " + faction);
                    test.assertTrue(result == art.arcane.witchery.integration.ExileCombat.Result.HIT && foe.getHealth() < before,
                            "No RPG damage for " + faction);
                    test.assertTrue(current.remaining("focusAfter") == 8, "Expected focus cooldown");
                    current.data.remove("focusAfter");
                }

                unit.setLevel(60);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                var host = Chronicle.open(player, ExileCharacter.current(player), false);
                var path = ChronicleRules.Path.NECROMANCER;
                host.data.putString("path", path.name());
                host.data.putInt("study_" + path.name(), path.threshold(3));
                Specializations.select(host, 3, 1);
                var member = targets.get(targets.size() - 2);
                var enemy = targets.get(targets.size() - 1);
                art.arcane.witchery.infusion.InfernalInfusion.bind(member, player);
                member.setTarget(enemy);
                float before = enemy.getHealth();
                var strike = GraveHost.strike(host, enemy);
                Witchery.LOGGER.info("Wraith host at RPG level {} gave {} on target health {} -> {}", unit.getLevel(),
                        strike, before, enemy.getHealth());
                test.assertTrue(strike == art.arcane.witchery.integration.ExileCombat.Result.HIT && enemy.getHealth() < before,
                        "Bound undead failed to inflict Mine and Slash damage");
                test.assertTrue(host.remaining("hostAfter") == 3 && GraveHost.strike(host, enemy)
                        == art.arcane.witchery.integration.ExileCombat.Result.MISSED, "Orders must share the host cooldown");
            } finally {
                unit.setLevel(initial);
                targets.forEach(net.minecraft.world.entity.Entity::discard);
                level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
        }).thenSucceed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery_ward_damage", timeoutTicks = 240)
    public static void watchHitsAfterRpgSpawnProtection(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new net.minecraft.core.BlockPos(4, 2, 5));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WardTester"));
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.north()));
        level.addNewPlayer(player);
        var unit = Load.Unit(player);
        int initial = unit.getLevel();
        unit.setLevel(60);
        // Hold both combatants at the ward's elevation while the RPG initializes them.
        for (int x = 0; x <= 4; x++) {
            level.setBlockAndUpdate(pos.offset(x, -1, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            for (int y = 0; y <= 2; y++) level.setBlockAndUpdate(pos.offset(x, y, 0),
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        var target = net.minecraft.world.entity.EntityType.HUSK.create(level);
        target.setNoAi(true);
        target.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.east(4)));
        level.addFreshEntity(target);
        Load.Unit(target).SetMobLevelAtSpawn(player);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(unit.immuneTicks <= 0 && target.tickCount >= 30
                && Load.Unit(target).immuneTicks <= 0 && !Load.Unit(target).needsToBeGivenStats(),
                "Wait for RPG spawn protection and stats")).thenExecute(() -> {
            try {
                var power = ExpeditionTests.altar(level, pos.offset(-2, 0, -3));
                level.setBlockAndUpdate(pos, art.arcane.witchery.registry.WitcheryBlocks.GRAVEWATCH.get().defaultBlockState());
                var watch = (Gravewatch) level.getBlockEntity(pos);
                var tier = new CompoundTag();
                tier.putInt("Tier", 1);
                watch.load(tier);
                watch.assign(player);
                test.assertTrue(PathPerks.hostile(player, target), "Live, non-allied hostile without invulnerability");
                test.assertTrue(player.canAttack(target) && target.isAttackable(), "Attackable by the ward keeper");
                test.assertTrue(watch.target(level, player, target), "Clear line from " + pos + " to " + target.position());
                float before = target.getHealth();
                watch.pulse(level, player, 120);
                Witchery.LOGGER.info("Gravewatch at RPG level {} changed health {} -> {} at power {}", unit.getLevel(),
                        before, target.getHealth(), power.power());
                test.assertTrue(power.power() == 4994 && target.getHealth() < before, "One paid RPG ward hit");
            } finally {
                unit.setLevel(initial);
                target.discard();
                level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
        }).thenSucceed();
    }

    /** One joined character, one servant and one monster. Witchery's own numbers have to arrive on the RPG side. */
    @GameTest(template = "qa_coven_arena", batch = "witchery_exile_bridge", timeoutTicks = 300)
    public static void witcheryNumbersReachTheRpg(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var pos = test.absolutePos(new net.minecraft.core.BlockPos(5, 2, 5));
        for (int x = 0; x <= 5; x++) {
            level.setBlockAndUpdate(pos.offset(x, -1, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            for (int y = 0; y <= 2; y++) level.setBlockAndUpdate(pos.offset(x, y, 0),
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        // Stand-ins get no credit for RPG damage and servants look their owner up, so this one joins like a client.
        var player = new net.minecraft.server.level.ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "BridgeTester"));
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
        var unit = Load.Unit(player);
        unit.setLevel(60);
        var mobs = new java.util.ArrayList<net.minecraft.world.entity.monster.Husk>();
        for (int x : List.of(2, 4)) {
            var husk = net.minecraft.world.entity.EntityType.HUSK.create(level);
            husk.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.east(x)));
            husk.setNoAi(true);
            level.addFreshEntity(husk);
            Load.Unit(husk).SetMobLevelAtSpawn(player);
            mobs.add(husk);
        }
        var servant = mobs.get(0);
        var foe = mobs.get(1);
        art.arcane.witchery.infusion.InfernalInfusion.bind(servant, player);
        test.startSequence().thenWaitUntil(() -> {
            // No client keeps this character ticking, and its health bar is part of the tick.
            player.doTick();
            test.assertTrue(com.robertx22.mine_and_slash.uncommon.utilityclasses.HealthUtils.getMaxHealth(player) > 0
                    && mobs.stream().allMatch(mob -> mob.tickCount >= 30 && Load.Unit(mob).immuneTicks <= 0
                    && !Load.Unit(mob).needsToBeGivenStats()), "Waiting for Mine and Slash combatants");
        })
        .thenExecute(() -> {
            try {
                var sides = com.robertx22.mine_and_slash.uncommon.utilityclasses.AllyOrEnemy.enemies;
                test.assertTrue(!sides.is(player, servant) && sides.is(player, foe), "Area skills spare the servant alone");
                test.assertTrue(sides.is(servant, foe) && !sides.is(servant, player), "A servant takes its owner's side in a map");
                float before = foe.getHealth();
                servant.doHurtTarget(foe);
                test.assertTrue(foe.getHealth() < before && foe.getLastHurtByMob() == servant, "Servant failed to hurt a monster");
                test.assertTrue(com.robertx22.library_of_exile.components.EntityInfoComponent.get(foe).getDamageStats()
                        .getTotalPlayerDamage() > 0, "Servant damage must count for its owner");

                foe.setHealth(foe.getMaxHealth());
                before = foe.getHealth();
                var curse = level.damageSources().indirectMagic(player, player);
                test.assertTrue(art.arcane.witchery.integration.ExileCombat.hurt(foe, curse, 10, "Shadow") && foe.getHealth() < before,
                        "An empty hand must still curse at the character's level");
                float cursed = foe.getHealth();
                test.assertTrue(!art.arcane.witchery.integration.ExileCombat.hurt(foe, curse, 10, "Shadow") && foe.getHealth() == cursed,
                        "An equal hit inside the grace period must not count twice");

                player.setHealth(4);
                OracleBrew.restore(player, 5);
                test.assertTrue(Math.abs(player.getHealth() - 9) < 0.1F, "Five of twenty health is a quarter of the bar, got " + player.getHealth());

                var active = unit.getStatusEffectsData();
                for (var id : List.of("guard", "might", "frailty", "mending", "ward", "vigour"))
                    test.assertTrue(ExileDB.ExileEffects().isRegistered("witchery_" + id), "RPG effect witchery_" + id);
                art.arcane.witchery.integration.ExileEffects.add(player, new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 200, 1));
                art.arcane.witchery.integration.ExileEffects.add(player, new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100, 0));
                test.assertTrue(active.getStacks("witchery_guard") == 2, "Resistance II keeps two stacks when a weaker dose follows");
                player.removeAllEffects();
                test.assertTrue(active.getStacks("witchery_guard") == 0, "Milk ends both halves");

                var book = Chronicle.open(player, ExileCharacter.current(player), true);
                for (int own : List.of(10, 35, 72)) {
                    unit.setLevel(own);
                    var boss = Encounters.spawnAt(book, Faction.BLOOD, true, pos.east(3));
                    test.assertTrue(boss != null, "No room for the boss");
                    int actual = Load.Unit(boss).getLevel();
                    boss.discard();
                    test.assertTrue(actual == Math.max(Faction.BLOOD.level, own), "Boss level " + actual + " for a level " + own + " character");
                }
            } finally {
                mobs.forEach(net.minecraft.world.entity.Entity::discard);
                server.getPlayerList().remove(player);
            }
        }).thenSucceed();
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

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.registry.WitcheryEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class EncounterTests {
    @GameTest(template = "qa_coven_arena")
    public static void hostileNightsRequireConsentAndKeepTheirOwnBudget(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "Watchman"));
        var book = Chronicle.open(player, new ExileCharacter("slot_1", 30, true), true);
        Encounters.act(book, 1);
        test.assertTrue(!book.data.getBoolean("patrols"), "No patrols before watching");
        Encounters.act(book, 0);
        Encounters.act(book, 1);
        test.assertTrue(!Encounters.enabled(book), "Two sealed chapters required");
        book.data.putInt("stage", 3);
        test.assertTrue(!Encounters.enabled(book), "Watching alone never invites patrols");
        Encounters.act(book, 1);
        test.assertTrue(Encounters.enabled(book), "Explicit opt in");
        var forecast = new Faction[]{Faction.BLOOD, Faction.ASH, Faction.VEIL, Faction.ASH,
                null, Faction.BLOOD, Faction.VEIL, null};
        for (int i = 0; i < 16; i++) {
            test.assertTrue(Faction.tonight(i) == forecast[i % 8], "Phases repeat over eight nights");
        }
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Faction.ASH.sigil(), 2));
        Encounters.act(book, 3);
        test.assertTrue(player.getOffhandItem().getCount() == 2 && !book.data.contains("bossDay"),
                "Locked bosses never charge an offering");
        book.data.putLong("bossDay", book.day());
        test.assertTrue(!FieldGrimoire.page(book, 2, 2).enabled() && !book.resolved(), "Separate budgets");
        Encounters.act(book, 0);
        Encounters.act(book, 0);
        test.assertTrue(!Encounters.enabled(book), "Leaving the watch withdraws consent");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void summonsChargeOnlyForALiveBossAndLockOtherFactions(GameTestHelper test) {
        var level = test.getLevel();
        var world = (net.minecraft.world.level.storage.PrimaryLevelData) level.getServer().getWorldData();
        var spawning = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING);
        boolean wasSpawning = spawning.get();
        var difficulty = level.getDifficulty();
        long daytime = level.getDayTime();
        var pos = test.absolutePos(new BlockPos(6, 2, 5));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Summoner"));
        player.setPos(Vec3.atBottomCenterOf(pos.east(3)));
        var book = Chronicle.open(player, new ExileCharacter("slot_0", 50, true), true);
        book.data.putInt("stage", 5);
        book.data.putBoolean("watch", true);
        Encounters.act(book, 1);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Faction.BLOOD.sigil(), 3));
        NightAdversary boss = null;
        try {
            world.setDifficulty(net.minecraft.world.Difficulty.NORMAL);
            level.setDayTime(15000);
            spawning.set(true, level.getServer());
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            test.assertTrue(FieldGrimoire.page(book, 2, 2).enabled() && !FieldGrimoire.page(book, 2, 3).enabled(),
                    "Matching sigils required");
            test.assertTrue(Encounters.summonAt(book, Faction.BLOOD, pos) == null && player.getOffhandItem().getCount() == 3
                    && !book.data.contains("bossDay"), "Obstructed ground must not consume or lock");
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            boss = Encounters.summonAt(book, Faction.BLOOD, pos);
            test.assertTrue(boss != null && boss.isAlive() && boss.getTarget() == player
                    && player.getOffhandItem().getCount() == 1, "One active boss costs two sigils");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Faction.VEIL.sigil(), 2));
            test.assertTrue(!FieldGrimoire.page(book, 2, 4).enabled() && !book.resolved(), "Shared boss limit only");
            level.setDayTime(23000);
            test.assertTrue(!Encounters.active(book), "Dawn ends the fight");
            level.setDayTime(39000);
            test.assertTrue(FieldGrimoire.page(book, 2, 4).enabled() && !boss.belongsTo(book), "New night, new budget");
        } finally {
            if (boss != null) boss.discard();
            level.setDayTime(daytime);
            world.setDifficulty(difficulty);
            spawning.set(wasSpawning, level.getServer());
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void adversariesKeepTheirOwnerSlotAndExpiry(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Challenger"));
        var book = Chronicle.open(player, new ExileCharacter("slot_0", 80, true), true);
        var other = Chronicle.open(player, new ExileCharacter("slot_1", 80, true), true);
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        player.setPos(Vec3.atBottomCenterOf(pos.east(3)));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        test.assertTrue(Encounters.spawnAt(book, Faction.ASH, true, pos) == null, "Refuse obstructed ground");
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        for (var faction : Faction.values()) {
            var foe = Encounters.spawnAt(book, faction, true, pos);
            test.assertTrue(foe != null && foe.boss() && foe.belongsTo(book) && !foe.belongsTo(other), "Slot lock");
            try {
                var tag = new CompoundTag();
                foe.saveWithoutId(tag);
                var clone = WitcheryEntities.NIGHT_ADVERSARY.get().create(level);
                clone.load(tag);
                test.assertTrue(clone.faction() == faction && clone.boss() && clone.belongsTo(book)
                        && clone.getMaxHealth() >= 75, "Boss state survives reload");
                test.assertTrue((clone.getMobType() == MobType.UNDEAD) == (faction == Faction.BLOOD), "Undead credit");
                tag.putLong("Expires", level.getGameTime());
                clone.load(tag);
                test.assertTrue(!clone.belongsTo(book), "Expired fights cannot award sigils");
            } finally {
                foe.discard();
            }
        }
        test.succeed();
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.integration.ResidentCompat;
import art.arcane.witchery.lycanthropy.WolfTrials;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static art.arcane.witchery.chronicle.ChronicleRules.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ChronicleTests {
    private static final String TEMPLATE = "qa_coven_arena";

    @GameTest(template = TEMPLATE)
    public static void progressionStaysWithTheCharacter(GameTestHelper test) {
        var player = player(test);
        var first = new ExileCharacter("slot_0", 1, true);
        var second = new ExileCharacter("slot_1", 50, true);
        test.assertTrue(Chronicle.open(player, first, false) == null, "An untouched slot should not progress");
        var book = Chronicle.open(player, first, true);
        for (int i = 0; i < 6; i++) book.add(Deed.HERB);
        test.assertTrue(book.canSeal(Chapter.ROOTS) && !book.available(Path.HUNTER), "First chapter and level lock");
        test.assertTrue(!book.chooseOrCast(Path.HUNTER) && book.active() == Path.HEDGE, "Cannot equip a locked path");
        var other = Chronicle.open(player, second, true);
        test.assertTrue(other.count(Deed.HERB) == 0 && other.available(Path.HUNTER), "Counts and levels are slot local");
        test.assertTrue(!other.available(Path.VAMPIRE) && !other.available(Path.WOLF) && !other.available(Path.DREAMER),
                "Level does not grant transformations or a dream visit");
        other.add(Deed.DREAM);
        test.assertTrue(other.available(Path.DREAMER), "Dream return is recorded");
        other.chooseOrCast(Path.DREAMER);
        test.assertTrue(other.active() == Path.DREAMER, "Secondary path selected");
        CompoundTag saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy();
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved);
        var restored = Chronicle.open(player, first, false);
        test.assertTrue(restored.training(Path.HEDGE) == 6 && restored.active() == Path.HEDGE,
                "Original training survives an NBT reload and a slot change");
        test.assertTrue(!restored.canSeal(Chapter.CHALK) && !restored.use(Gift.IMP), "No skipping chapters or pets");
        test.assertTrue(Chronicle.open(player, new ExileCharacter("", 0, true), true) == null, "No guessing a slot");
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void pagesRoundTripAndGiftsHaveCooldowns(GameTestHelper test) {
        var player = player(test);
        var book = Chronicle.open(player, new ExileCharacter("local", Integer.MAX_VALUE, false), true);
        test.assertTrue(WitcheryItems.FIELD_GRIMOIRE.get() instanceof FieldGrimoire, "Grimoire registered");
        for (Chapter chapter : Chapter.values()) {
            var id = ResourceLocation.fromNamespaceAndPath("witchery", "chronicle/" + chapter.name().toLowerCase(java.util.Locale.ROOT));
            test.assertTrue(player.server.getAdvancements().getAdvancement(id) != null, "Missing " + id);
        }
        for (int tab = 0; tab < 5; tab++) {
            int size = FieldGrimoire.page(book, tab, 0).total();
            for (int index = 0; index < size; index++) {
                var expected = FieldGrimoire.page(book, tab, index);
                var buf = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    expected.write(buf);
                    test.assertTrue(expected.equals(FieldGrimoire.Page.read(buf)), "Page should survive encoding");
                } finally {
                    buf.release();
                }
            }
        }
        book.chooseOrCast(Path.DEMONOLOGIST);
        test.assertTrue(book.chooseOrCast(Path.DEMONOLOGIST), "First cast works");
        book.chooseOrCast(Path.HUNTER);
        test.assertTrue(!book.chooseOrCast(Path.HUNTER), "Path swapping must not reset cooldowns");
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void onlyBoundNearbyFamiliarTrains(GameTestHelper test) {
        var level = test.getLevel();
        var owner = player(test);
        var owl = WitcheryEntities.OWL.get().create(level);
        owl.setPos(owner.position());
        owl.tame(owner);
        owl.setFamiliar(true);
        owl.setNoAi(true);
        level.addFreshEntity(owl);
        try {
            var profile = new ExileCharacter("local", Integer.MAX_VALUE, false);
            var book = Chronicle.open(owner, profile, true);
            var link = new CompoundTag();
            link.putLong("UUIDMost", owl.getUUID().getMostSignificantBits());
            link.putLong("UUIDLeast", owl.getUUID().getLeastSignificantBits());
            link.putInt("FamiliarType", 3);
            link.putBoolean("FamiliarSummoned", true);
            owner.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).put("WITCFamiliar", link);
            book.add(Deed.RITE);
            book.add(Deed.HUNT);
            test.assertTrue(book.trust("OWL") == 1 && !book.use(Gift.RAVEN), "Rate limit and aspect gate");
            test.assertTrue(book.use(Gift.OWL) && !book.use(Gift.OWL), "Only one assisted action");
            book.data.remove("bondAfter");
            owl.setFamiliar(false);
            book.add(Deed.HERB);
            test.assertTrue(book.trust("OWL") == 1, "A stale link cannot earn bond points");
        } finally {
            owl.discard();
        }
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void residentAndTrialBoundaries(GameTestHelper test) {
        for (String sex : new String[]{"male", "female"}) {
            test.assertTrue(ResidentCompat.matchesResident(ResourceLocation.parse("mca:" + sex + "_villager")), "MCA resident");
            test.assertTrue(!ResidentCompat.matchesResident(ResourceLocation.parse("mca:" + sex + "_zombie_villager")), "Not undead");
        }
        for (var type : new EntityType<?>[]{EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.HOGLIN, EntityType.ZOMBIFIED_PIGLIN}) {
            test.assertTrue(WolfTrials.isNetherHuntTarget(type), "All four Nether hunt targets");
        }
        test.assertTrue(!WolfTrials.isNetherHuntTarget(EntityType.PIG) && !WolfTrials.isNetherHuntTarget(EntityType.ZOGLIN),
                "Ordinary pigs and zoglins do not count");
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void victoryRequiresAnOptInAndSurvivesTimeChanges(GameTestHelper test) {
        var player = player(test);
        var level = player.server.overworld();
        var book = Chronicle.open(player, new ExileCharacter("local", Integer.MAX_VALUE, false), true);
        long previous = level.getDayTime();
        try {
            for (int day = 0; day < Moon.values().length; day++) {
                Moon moon = Moon.on(day);
                long dusk = 24000L * day + 13000;
                level.setDayTime(dusk - 1);
                test.assertTrue(!book.openNight(), "Daytime cannot start the challenge");
                level.setDayTime(dusk);
                if (day == 0) {
                    book.add(moon.deed);
                    test.assertTrue(book.progress() == 0, "Opt-in is required");
                    book.toggleWatch();
                }
                book.nightTick();
                test.assertTrue(book.openNight() && book.progress() == 0, "Each night starts fresh");
                book.add(Deed.BIND);
                test.assertTrue(book.progress() == 0, "Unrelated deeds do not advance " + moon.title);
                for (int i = 0; i < moon.goal; i++) book.add(moon.deed);
                book.add(moon.deed);
                test.assertTrue(book.resolved() && book.progress() == moon.goal && book.count(Deed.NIGHT) == day + 1,
                        "Each moon awards exactly one victory");
                level.setDayTime(dusk + 10000);
                test.assertTrue(!isNight(level.getDayTime()), "Dawn closes the window");
            }
            level.setDayTime(13000);
            test.assertTrue(!book.openNight(), "Clock rollback cannot repeat rewards");
        } finally {
            level.setDayTime(previous);
        }
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void campaignRequiresEachSealInOrder(GameTestHelper test) {
        var player = player(test);
        var book = Chronicle.open(player, new ExileCharacter("slot_2", 80, true), true);
        for (Chapter chapter : Chapter.values()) {
            test.assertTrue(!book.canSeal(chapter), "Missing deed for " + chapter.title);
            while (book.count(chapter.deed) < chapter.goal) book.add(chapter.deed);
            test.assertTrue(book.canSeal(chapter), "Ready to seal " + chapter.title);
            book.seal(chapter);
            book.seal(chapter);
            test.assertTrue(book.stage() == chapter.ordinal() + 1, "Duplicate seal must not skip a chapter");
        }
        test.assertTrue(Chapter.ELDER.objective(false) == Deed.RITE && Chapter.ELDER.required(false) == 12
                && Chapter.MOON.required(false) == 3, "Alternative when the server disables night events");
        test.assertTrue(cooldown(1, 0) == 1800 && cooldown(3, book.stage()) == 1000, "Endgame recovery bonus");
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void resolveLiveCharacterWhenInstalled(GameTestHelper test) {
        var player = player(test);
        var profile = ExileCharacter.current(player);
        boolean installed = net.minecraftforge.fml.ModList.get().isLoaded("mmorpg");
        test.assertTrue(profile.ready() && profile.level() >= 1 && profile.inPack() == installed,
                "Character API should report the active slot or use standalone mode");
        test.assertTrue(installed ? profile.key().startsWith("slot_") : profile.key().equals("local"), "Profile key");
        test.assertTrue(Chronicle.get(player, true) == null, "Automated players never start a profile");
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void talentsAreExclusiveAndResetKeepsProgress(GameTestHelper test) {
        var player = player(test);
        var profile = new ExileCharacter("slot_1", 80, true);
        var book = Chronicle.open(player, profile, true);
        for (var path : Path.values()) {
            var first = Specializations.Branch.forPath(path, 0);
            var second = Specializations.Branch.forPath(path, 1);
            test.assertTrue(first.path == path && second.path == path && first != second, "Two branches per study");
        }
        Specializations.select(book, 1);
        test.assertTrue(Specializations.branch(book) == null, "Rank one is locked");
        for (int i = 0; i < 5; i++) book.add(Deed.HERB);
        Specializations.select(book, 0);
        Specializations.select(book, 1);
        Specializations.select(book, 3);
        test.assertTrue(Specializations.branch(book) == Specializations.Branch.HERBALIST
                && Specializations.vow(book) == null, "Branch is exclusive and vow still locked");
        for (int i = 0; i < 10; i++) book.add(Deed.HERB);
        Specializations.select(book, 2);
        Specializations.select(book, 3);
        var other = Chronicle.open(player, new ExileCharacter("slot_2", 80, true), true);
        test.assertTrue(Specializations.branch(other) == null, "Fresh character");
        book.chooseOrCast(Path.HUNTER);
        test.assertTrue(Specializations.vow(book) == null, "Fresh study");
        book.chooseOrCast(Path.HEDGE);
        test.assertTrue(book.chooseOrCast(Path.HEDGE)
                && player.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION).getDuration() == 400
                && player.getEffect(net.minecraft.world.effect.MobEffects.HUNGER).getDuration() == 200, "Solitary Flame");
        Specializations.select(book, 4);
        test.assertTrue(Specializations.vow(book) == Specializations.Vow.SOLITUDE, "No free reset");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD));
        Specializations.select(book, 4);
        test.assertTrue(player.getOffhandItem().isEmpty() && Specializations.branch(book) == null
                && book.training(Path.HEDGE) == 15 && !book.chooseOrCast(Path.HEDGE), "Paid reset preserves cooldown");
        Specializations.select(book, 1);
        Specializations.select(book, 3);
        test.assertTrue(Specializations.recovery(book) == 200, "Keeper without a familiar");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "ChronicleReader"));
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(5, 2, 5))));
        return player;
    }
}

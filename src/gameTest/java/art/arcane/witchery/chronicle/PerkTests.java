package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.brewing.BrewMixture;
import art.arcane.witchery.brewing.BrewRituals;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.infusion.InfusionEnergy;
import art.arcane.witchery.infusion.SymbolSpell;
import art.arcane.witchery.item.TaglockItem;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.registry.WitcheryEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.Specializations.*;
import static net.minecraft.world.effect.MobEffects.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class PerkTests {
    private static final String ROOM = "qa_coven_arena";

    // Item callbacks deliberately reject FakePlayer. Use an isolated player with a local packet sink.
    private static Chronicle reader(GameTestHelper test) {
        var level = test.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "PerkTester"));
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(5, 2, 5))));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND) {
            @Override public boolean isConnected() { return true; }
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, player);
        reachEndgame(player);
        return Chronicle.get(player, true);
    }

    static void reachEndgame(ServerPlayer player) {
        if (ModList.get().isLoaded("mmorpg")) {
            try {
                var load = Class.forName("com.robertx22.mine_and_slash.uncommon.datasaving.Load");
                var unit = load.getMethod("Unit", Entity.class).invoke(null, player);
                unit.getClass().getMethod("setLevel", int.class).invoke(unit, 80);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }
    }

    private static void specialize(Chronicle book, Path path, int branch, int rank) {
        book.data.putString("path", path.name());
        book.data.putInt("study_" + path.name(), path.threshold(rank));
        for (int i = 3; i <= rank; i++) select(book, i, i == 3 ? branch : 0);
    }

    @GameTest(template = ROOM)
    public static void bottleDurationRespectsDeliveryAndEffectType(GameTestHelper test) {
        var book = reader(test);
        var player = book.player;
        var brew = BrewMixture.from(List.of(new ItemStack(Items.NETHER_WART), new ItemStack(Items.SUGAR)));
        brew.drink(player);
        int plain = player.getEffect(MOVEMENT_SPEED).getDuration();
        player.removeEffect(MOVEMENT_SPEED);
        specialize(book, Path.HEDGE, 0, 6);
        brew.drink(player);
        test.assertTrue(player.getEffect(MOVEMENT_SPEED).getDuration() == plain + Math.min(plain / 2, 2400),
                "Twin Herbalist should extend a real speed brew");
        var drink = PathPerks.bottle(player, player, false);
        test.assertTrue(drink.duration(POISON, 300) == 300 && drink.duration(HEAL, 1) == 1
                && drink.duration(MOVEMENT_SPEED, 9000) == 11400, "Category and cap on drinking");
        var foe = test.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(6, 2, 5));
        test.assertTrue(PathPerks.bottle(player, foe, true) == null, "Herbalist must not boost splashes");
        var ward = reader(test);
        specialize(ward, Path.HEDGE, 1, 6);
        var splash = PathPerks.bottle(ward.player, foe, true);
        test.assertTrue(splash.duration(POISON, 1000) == 1200 && splash.duration(REGENERATION, 500) == 500,
                "Hostile splash cap and category");
        BrewMixture.from(List.of(new ItemStack(Items.NETHER_WART), new ItemStack(Items.SPIDER_EYE)))
                .applySplash(foe, ward.player, ward.player, 1, false);
        test.assertTrue(foe.hasEffect(POISON) && ward.player.hasEffect(ABSORPTION) && ward.remaining("rootsAfter") == 20,
                "Only a landed splash should activate Roots");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void wandPaymentCarriesFractionsAndStopsOnSwitch(GameTestHelper test) {
        var book = reader(test);
        var player = book.player;
        book.add(Deed.DREAM);
        specialize(book, Path.DREAMER, 1, 6);
        InfusionEnergy.grant(player, InfernalInfusion.ID, 20);
        var energy = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        SymbolSpell.STUPEFY.cast(test.getLevel(), player);
        test.assertTrue(energy.getInt("witcheryInfusionCharges") == 17 && book.data.getInt("wandQuarters") == 2
                && player.hasEffect(ABSORPTION), "Spend five, refund two and bank half a charge");
        SymbolSpell.STUPEFY.cast(test.getLevel(), player);
        test.assertTrue(energy.getInt("witcheryInfusionCharges") == 15 && book.data.getInt("wandQuarters") == 0,
                "The second shot must refund three");
        book.data.putString("path", Path.HEDGE.name());
        SymbolSpell.STUPEFY.cast(test.getLevel(), player);
        test.assertTrue(energy.getInt("witcheryInfusionCharges") == 10, "Inactive Oracle must pay full cost");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void ownershipTradesAndSelfContractsRespectRealCosts(GameTestHelper test) {
        var book = reader(test);
        specialize(book, Path.DEMONOLOGIST, 0, 5);
        var player = book.player;
        var imp = test.spawnWithNoFreeWill(WitcheryEntities.IMP.get(), new BlockPos(6, 2, 5));
        test.getLevel().addNewPlayer(player);
        try {
            var deal = new ItemStack(WitcheryIngredient.CONTRACT_OF_OWNERSHIP.item());
            TaglockItem.bindSignature(deal, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, deal);
            player.giveExperienceLevels(14);
            imp.interact(player, InteractionHand.MAIN_HAND);
            test.assertTrue(!deal.isEmpty() && !imp.isTame(), "Insufficient XP must leave the contract intact");
            player.giveExperienceLevels(1);
            imp.interact(player, InteractionHand.MAIN_HAND);
            test.assertTrue(imp.isOwnedBy(player) && player.experienceLevel == 0 && deal.isEmpty(), "Plate must charge 15 levels");
            var demon = WitcheryEntities.DEMON.get().create(test.getLevel());
            demon.setTradingPlayer(player);
            var trade = demon.getOffers().get(0);
            int price = trade.getBaseCostA().getCount();
            test.assertTrue(trade.getCostA().getCount() == Math.max(1, price - (price + 9) / 10), "Demon customer discount");
            demon.notifyTrade(trade);
            demon.setTradingPlayer(null);
            test.assertTrue(trade.getSpecialPriceDiff() == 0 && book.count(Deed.INFERNAL) == 0
                    && book.training(Path.DEMONOLOGIST) == Path.DEMONOLOGIST.threshold(5) + 2, "No price leak or phantom kills");
        } finally {
            test.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        var cinder = reader(test);
        specialize(cinder, Path.DEMONOLOGIST, 1, 6);
        test.getLevel().addNewPlayer(cinder.player);
        try {
            imp.tame(cinder.player);
            var tag = imp.saveWithoutId(new CompoundTag());
            tag.putInt("Affection", 20);
            tag.putLong("LastGiftTime", System.currentTimeMillis() / 50 - 2000);
            imp.load(tag);
            var spell = new ItemStack(WitcheryIngredient.CONTRACT_FIERY_TOLERANCE.item());
            TaglockItem.bindSignature(spell, cinder.player);
            cinder.player.setItemInHand(InteractionHand.MAIN_HAND, spell);
            imp.interact(cinder.player, InteractionHand.MAIN_HAND);
            test.assertTrue(spell.isEmpty() && cinder.player.hasEffect(FIRE_RESISTANCE)
                    && cinder.player.getEffect(FIRE_RESISTANCE).getDuration() == 27000, "Cinder Tolerance, 90s wait and 22.5m duration");
        } finally {
            test.getLevel().removePlayerImmediately(cinder.player, Entity.RemovalReason.DISCARDED);
        }
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void raisingRitualKeepsTheCasterAndTheOriginalLifespan(GameTestHelper test) {
        var book = reader(test);
        test.assertTrue(!GraveHost.canRaise(book.player), "An inactive path cannot claim cauldron summons");
        specialize(book, Path.NECROMANCER, 1, 3);
        var trigger = new ItemStack(WitcheryIngredient.DOG_TONGUE.item());
        var offerings = List.of(new ItemStack(Items.NETHER_STAR), new ItemStack(Items.BONE),
                new ItemStack(Items.GUNPOWDER), trigger);
        var mixture = BrewMixture.from(offerings);
        var level = test.getLevel();
        var origin = test.absolutePos(new BlockPos(5, 2, 6));
        test.assertTrue(GraveHost.canRaise(book.player) && mixture != null && mixture.splash(), "Raising ritual setup");
        var result = BrewRituals.pulse(level, origin, mixture, mixture.bottleTag(offerings), trigger, 1, false, book.player);
        var raised = level.getEntitiesOfClass(Mob.class, new AABB(origin).inflate(2),
                mob -> mob.hasEffect(WitcheryEffects.MORTAL_COIL.get()));
        test.assertTrue(result == BrewRituals.Result.COMPLETE && raised.size() == 1
                && InfernalInfusion.owns(raised.get(0), book.player), "Bind the timed ritual summon to the thrower");
        var minion = raised.get(0);
        int life = minion.getEffect(WitcheryEffects.MORTAL_COIL.get()).getDuration();
        book.chooseOrCast(Path.NECROMANCER);
        test.assertTrue(minion.hasEffect(MOVEMENT_SPEED) && !minion.hasEffect(MOVEMENT_SLOWDOWN)
                && life == minion.getEffect(WitcheryEffects.MORTAL_COIL.get()).getDuration(),
                "Rally supports a temporary minion without extending its life");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void feedingAndShiftedHuntsUseDifferentTimers(GameTestHelper test) {
        var book = reader(test);
        var state = WitcheryPlayerDataProvider.get(book.player).orElseThrow(IllegalStateException::new);
        state.setVampireLevel(1);
        specialize(book, Path.VAMPIRE, 0, 6);
        book.add(Deed.FEED);
        test.assertTrue(book.remaining("feedAfter") == 20 && book.player.hasEffect(INVISIBILITY)
                && book.player.hasEffect(SLOW_FALLING) && book.player.hasEffect(MOVEMENT_SPEED), "Bat Veil feeding");
        book.player.removeEffect(INVISIBILITY);
        book.add(Deed.FEED);
        test.assertTrue(!book.player.hasEffect(INVISIBILITY), "Additional blood must respect the existing wait");
        state.setVampireLevel(0);
        state.setWerewolfLevel(1);
        specialize(book, Path.WOLF, 0, 6);
        test.getLevel().addNewPlayer(book.player);
        try {
            var wolf = test.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 2, 5));
            wolf.tame(book.player);
            wolf.setHealth(1);
            book.add(Deed.WOLF);
            test.assertTrue(book.remaining("huntAfter") == 15 && wolf.getHealth() > 1
                    && wolf.hasEffect(DAMAGE_RESISTANCE) && wolf.hasEffect(MOVEMENT_SPEED), "Pack Leader on a hunt");
        } finally {
            test.getLevel().removePlayerImmediately(book.player, Entity.RemovalReason.DISCARDED);
        }
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void hostProtectsOnlyOwnedMinionsAndTrainsOnTheirKills(GameTestHelper test) {
        var book = reader(test);
        specialize(book, Path.NECROMANCER, 0, 5);
        var own = test.spawnWithNoFreeWill(WitcheryEntities.SPECTRE.get(), new BlockPos(6, 2, 5));
        var other = test.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(7, 2, 5));
        own.setSummoner(book.player);
        InfernalInfusion.bind(other, reader(test).player);
        own.setHealth(1);
        other.setHealth(1);
        test.assertTrue(book.chooseOrCast(Path.NECROMANCER), "The rally must use the grimoire gift");
        test.assertTrue(own.getHealth() > 1 && own.hasEffect(DAMAGE_RESISTANCE) && own.hasEffect(ABSORPTION)
                && other.getHealth() == 1 && !other.hasEffect(DAMAGE_RESISTANCE), "Marrow must respect ownership");
        var victim = EntityType.CREEPER.create(test.getLevel());
        victim.setPos(own.position());
        GraveHost.killed(book.player, other, victim);
        GraveHost.killed(book.player, own, other);
        GraveHost.killed(book.player, own, victim);
        test.assertTrue(book.count(Deed.UNDEAD) == 0 && book.training(Path.NECROMANCER)
                == Path.NECROMANCER.threshold(5) + 1, "Exactly one qualifying kill and no faction credit");
        specialize(book, Path.HUNTER, 0, 6);
        PathPerks.bolt(book.player, own);
        PathPerks.bolt(book.player, victim);
        test.assertTrue(!own.hasEffect(GLOWING) && victim.hasEffect(GLOWING) && victim.hasEffect(MOVEMENT_SLOWDOWN)
                && book.player.hasEffect(NIGHT_VISION), "Tracker should spare an enslaved spectre");
        test.succeed();
    }
}

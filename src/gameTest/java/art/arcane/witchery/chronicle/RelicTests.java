package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Locale;
import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class RelicTests {
    @GameTest(template = "qa_coven_arena")
    public static void threeSetsAndBossRewardsRespectCharacterGates(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RelicKeeper"));
        for (var faction : Faction.values()) {
            var low = Chronicle.open(player, new ExileCharacter("slot_0", faction.level - 1, true), true);
            low.data.putInt("stage", faction.seals);
            test.assertTrue(RelicFocus.blocked(low, faction) != null, "RPG level gate on traded focus");
            var book = Chronicle.open(player, new ExileCharacter("slot_0", faction.level, true), false);
            test.assertTrue(RelicFocus.blocked(book, faction) == null, "Unlock at " + faction.level);
            var fresh = Chronicle.open(player, new ExileCharacter("slot_1", 100, true), true);
            test.assertTrue(RelicFocus.blocked(fresh, faction) != null, "A new slot lacks seals");
            var mob = WitcheryEntities.NIGHT_ADVERSARY.get().create(level);
            mob.challenge(book, faction, false);
            test.assertTrue(mob.trophy().is(faction.sigil()), "Patrol drops a sigil");
            mob.challenge(book, faction, true);
            test.assertTrue(mob.trophy().is(faction.focus()) && faction.focus() instanceof RelicFocus, "Boss focus");
            int count = 0;
            for (var type : ArmorItem.Type.values()) {
                var key = faction.id() + "_" + type.name().toLowerCase(Locale.ROOT);
                var recipe = level.getRecipeManager().byKey(ResourceLocation.parse("witchery:" + key));
                test.assertTrue(recipe.isPresent(), "Missing armor recipe " + key);
                var piece = recipe.get().getResultItem(level.registryAccess());
                test.assertTrue(piece.is(WitcheryItems.REGALIA.get(key).get()), "Wrong recipe output " + key);
                player.setItemSlot(type.getSlot(), piece.copy());
                test.assertTrue(Regalia.count(player, faction) == ++count, "Count only matching armor");
            }
            Regalia.onGift(book);
            var effect = switch (faction) {
                case BLOOD -> MobEffects.NIGHT_VISION;
                case ASH -> MobEffects.FIRE_RESISTANCE;
                case VEIL -> MobEffects.SLOW_FALLING;
            };
            test.assertTrue(player.hasEffect(effect), "Set effect " + faction);
            test.assertTrue(RelicFocus.power(3, 4) == 15 && RelicFocus.power(1, 3) == 8, "Rank and full set");
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void hostileOnlyCastsShareRecovery(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Spellbinder"));
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(4, 2, 5))));
        var book = Chronicle.open(player, new ExileCharacter("local", Integer.MAX_VALUE, false), true);
        book.data.putInt("stage", 5);
        var ash = (RelicFocus) Faction.ASH.focus();
        var veil = (RelicFocus) Faction.VEIL.focus();
        var friend = EntityType.COW.create(level);
        friend.setPos(player.position().add(2, 0, 0));
        test.assertTrue(ash.cast(book, friend) == ExileCombat.Result.MISSED && book.remaining("focusAfter") == 0,
                "No PvE cast on a passive animal");
        var foe = EntityType.ZOMBIE.create(level);
        foe.setPos(player.position().add(18, 0, 0));
        test.assertTrue(ash.cast(book, foe) == ExileCombat.Result.MISSED && book.remaining("focusAfter") == 0,
                "No cast outside range");
        if (!ModList.get().isLoaded("mmorpg")) {
            foe.setPos(friend.position());
            float health = foe.getHealth();
            test.assertTrue(ash.cast(book, foe) == ExileCombat.Result.HIT && foe.getHealth() < health
                    && foe.hasEffect(MobEffects.WEAKNESS), "Vanilla PvE damage with secondary effect");
            test.assertTrue(book.remaining("focusAfter") == 8 && veil.cast(book, foe) == ExileCombat.Result.MISSED
                    && !foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Switching does not clear cooldown");
            for (var type : ArmorItem.Type.values()) {
                var id = "veil_" + type.name().toLowerCase(Locale.ROOT);
                player.setItemSlot(type.getSlot(), new ItemStack(WitcheryItems.REGALIA.get(id).get()));
            }
            book.data.remove("focusAfter");
            foe.invulnerableTime = 0;
            test.assertTrue(veil.cast(book, foe) == ExileCombat.Result.HIT && book.remaining("focusAfter") == 5
                    && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Veil snare and set recovery");
        }
        test.succeed();
    }
}

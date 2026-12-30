package art.arcane.witchery.vampirism;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.item.VampireBookItem;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyBossTests {
    private static List<EntityType<? extends Mob>> bosses() {
        return List.of(WitcheryEntities.BABA_YAGA.get(), WitcheryEntities.DEATH.get(),
                WitcheryEntities.GULG.get(), WitcheryEntities.MOG.get(), WitcheryEntities.HORNED_HUNTSMAN.get(),
                WitcheryEntities.LEONARD.get(), WitcheryEntities.LILITH.get(), WitcheryEntities.LORD_OF_TORMENT.get(),
                WitcheryEntities.REFLECTION.get());
    }

    @GameTest(template = "qa_coven_arena")
    public static void originalBossesDropPagesAndBypassVampireProtection(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BossReader"));
        var book = new ItemStack(WitcheryItems.getRequired("vampirebook").get());
        player.getInventory().setItem(0, book);
        WitcheryPlayerDataProvider.get(player).orElseThrow(IllegalStateException::new).setVampireLevel(1);
        var point = helper.absolutePos(new BlockPos(3, 2, 3));
        var bounds = new AABB(point).inflate(2);
        try {
            for (var type : bosses()) {
                var boss = type.create(level);
                boss.moveTo(point, 0, 0);
                helper.assertTrue(Vampirism.isBoss(boss), "Missing legacy boss " + type);
                helper.assertTrue(!VampireMortality.preventDeath(player, level.damageSources().mobAttack(boss)),
                        type + " must be able to kill a vampire");
                VampireBookItem.setTornPages(book, 8);
                Vampirism.onKilled(boss, player, level.damageSources().playerAttack(player));
                VampireBookItem.setTornPages(book, 9);
                Vampirism.onKilled(boss, player, level.damageSources().playerAttack(player));
                var pages = level.getEntitiesOfClass(ItemEntity.class, bounds,
                        item -> item.getItem().is(WitcheryIngredient.TORN_VAMPIRE_PAGE.item()));
                helper.assertTrue(pages.size() == 1 && pages.get(0).getItem().getCount() == 1,
                        type + " should supply one page only for the incomplete book");
                pages.forEach(ItemEntity::discard);
                boss.discard();
            }
            var cow = EntityType.COW.create(level);
            helper.assertTrue(!Vampirism.isBoss(cow) && VampireMortality.preventDeath(player,
                    level.damageSources().mobAttack(cow)), "Ordinary mob damage still leaves a vampire alive");
            cow.discard();
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void paralysisDoesNotFreezeOriginalBosses(GameTestHelper helper) {
        var paralysis = WitcheryEffects.PARALYSIS.get();
        for (var type : bosses()) {
            var boss = type.create(helper.getLevel());
            double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
            boss.setDeltaMovement(0.25, 0.25, 0);
            boss.addEffect(new MobEffectInstance(paralysis, 100, 3));
            paralysis.applyEffectTick(boss, 3);
            helper.assertTrue(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed
                    && boss.getDeltaMovement().x == 0.25 && boss.getDeltaMovement().y == 0.25,
                    "Howl paralysis must preserve movement and attributes for " + type);
            boss.discard();
        }
        var cow = EntityType.COW.create(helper.getLevel());
        cow.setDeltaMovement(0.25, 0.25, 0);
        cow.addEffect(new MobEffectInstance(paralysis, 100, 3));
        paralysis.applyEffectTick(cow, 3);
        helper.assertTrue(cow.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0
                && cow.getDeltaMovement().lengthSqr() == 0, "Howl still immobilizes a normal mob");
        cow.discard();
        helper.succeed();
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.ThrownBrew;
import art.arcane.witchery.integration.ResidentCompat;
import art.arcane.witchery.item.ThrowableBrewItem;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.registry.WitcheryDamageTypes;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.ritual.ItemRiteRecipe;
import com.mojang.authlib.GameProfile;
import com.robertx22.mine_and_slash.uncommon.datasaving.Load;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

/** Pack-only checks. Preserve the old exact vanilla assertions on plain Forge. */
@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyInteropTests {
    @GameTest(template = "qa_coven_arena", batch = "resident_ritual")
    public static void mcaUndeadOnGlyph(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(6, 5, 6));
        var source = (ItemRiteRecipe)level.getRecipeManager().byKey(ResourceLocation.parse("witchery:rite_of_infusing_grave")).orElseThrow();
        for (String sex : List.of("male", "female")) {
            var type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.parse("mca:" + sex + "_zombie_villager"));
            test.assertTrue(type != null && ResidentCompat.zombieResident(type), "Supported MCA patient " + sex);
            var z = (ZombieVillager)type.create(level);
            z.setNoAi(true);
            z.setPos(Vec3.atLowerCornerOf(center).add(-5.8, .2, .2));
            test.assertTrue(level.addFreshEntity(z), "Track the actual replacement");
            try { test.assertTrue(source.findLivingOffering(level, center) == z, "MCA accepted at glyph height"); }
            finally { z.discard(); }
        }
        test.succeed();
    }

    public static final class Probe {
        final Map<Entity, LivingAttackEvent> attacks = new HashMap<>();
        @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
        public void attack(LivingAttackEvent e) { attacks.putIfAbsent(e.getEntity(), e); }
    }
    @GameTest(template = "qa_coven_arena", batch = "legacy_rpg", timeoutTicks = 260)
    public static void afterSpawnProtection(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "CombatObserver"));
        var center = test.absolutePos(new BlockPos(6, 4, 6));
        for (int x = -4; x <= 5; x++) for (int z = -4; z <= 3; z++)
            level.setBlockAndUpdate(center.offset(x, -1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var pos = Vec3.atBottomCenterOf(center);
        player.setPos(pos);
        level.addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        Load.Unit(player).setLevel(40);
        var acid = EntityType.HUSK.create(level);
        var pig = EntityType.PIG.create(level);
        var pulse = EntityType.PIG.create(level);
        var spare = EntityType.PIG.create(level);
        var boss = WitcheryEntities.LORD_OF_TORMENT.get().create(level);
        var demon = WitcheryEntities.DEMON.get().create(level);
        var victim = EntityType.PIG.create(level);
        var ghost = WitcheryEntities.BANSHEE.get().create(level);
        List<Mob> actors = List.of(acid, pig, pulse, spare, boss, demon, victim, ghost);
        for (int i = 0; i < actors.size(); ++i) {
            var m = actors.get(i);
            m.setNoGravity(true); m.setNoAi(true);
            m.setPos(pos.add(i % 4 * 2 - 3, 0, i < 4 ? 2 : -3));
            level.addFreshEntity(m);
            Load.Unit(m).SetMobLevelAtSpawn(player);
        }
        test.startSequence().thenWaitUntil(() -> test.assertTrue(Load.Unit(player).immuneTicks <= 0
                && actors.stream().allMatch(m -> m.tickCount >= 40 && Load.Unit(m).immuneTicks <= 0
                && !Load.Unit(m).needsToBeGivenStats()), "Actors finished spawn protection"))
        .thenExecute(() -> {
            var probe = new Probe();
            MinecraftForge.EVENT_BUS.register(probe);
            try {
                var brew = new ThrownBrew(player, level);
                brew.setItem(WitcheryIngredient.BREW_OF_EROSION.item().getDefaultInstance());
                brew.setPos(acid.position());
                float acidBefore = acid.getHealth(), pigBefore = pig.getHealth(), pulseBefore = pulse.getHealth();
                ((ThrowableBrewItem)brew.getItem().getItem()).impact(brew, new EntityHitResult(acid));
                test.assertTrue(acid.getHealth() < acidBefore, "Live erosion hit after spawn protection");
                var bat = WitcheryEntities.ATTACK_BAT.get().create(level);
                bat.setNoAi(true); bat.setNoGravity(true); bat.setResting(false);
                bat.setPos(pig.position()); bat.tick();
                test.assertTrue(bat.isRemoved() && pig.getHealth() < pigBefore && probe.attacks.containsKey(pig)
                        && probe.attacks.get(pig).getAmount() == 4, "Bat delivers one four-point input");
                ghost.setPos(pulse.position().add(0, 0, 2));
                ghost.setTarget(pulse); ghost.setLastHurtByMob(spare);
                ghost.tickCount = 100; ghost.aiStep();
                test.assertTrue(ghost.screaming() && probe.attacks.containsKey(pulse)
                        && !probe.attacks.containsKey(spare), "Only selected banshee target");
                demon.setTarget(victim);
                demon.setPos(victim.position().add(1.8, 0, 0));
                demon.setOnGround(true);
                var goals = (net.minecraft.world.entity.ai.goal.GoalSelector)net.minecraftforge.fml.util.ObfuscationReflectionHelper
                        .findField(Mob.class, "f_21345_").get(demon);
                var melee = goals.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal)
                        .findFirst().orElseThrow();
                test.assertTrue(melee.canUse(), "Within pursuit distance");
                melee.start(); melee.tick();
                test.assertTrue(probe.attacks.containsKey(victim), "Demon delivers its attack");
                float before = boss.getHealth();
                boss.hurt(WitcheryDamageTypes.directFire(level), 40);
                var hit = probe.attacks.get(boss);
                test.assertTrue(hit != null && hit.getAmount() == 5 && before - boss.getHealth() <= 5.001f,
                        "Five-point Torment cap holds after scaling");
                Witchery.LOGGER.info("Settled actors • acid {}, bat {}, banshee {}, demon {}, Lord {}",
                        acidBefore - acid.getHealth(), pigBefore - pig.getHealth(),
                        pulseBefore - pulse.getHealth(), victim.getMaxHealth() - victim.getHealth(), before - boss.getHealth());
                test.assertTrue(pulseBefore - pulse.getHealth() > 0 && pulseBefore - pulse.getHealth() <= Math.max(1, pulse.getMaxHealth() * .1f) + .001f,
                        "Banshee pulse meets the bounded damage contract");
            } catch (IllegalAccessException ex) { throw new IllegalStateException(ex); } finally {
                MinecraftForge.EVENT_BUS.unregister(probe);
                actors.forEach(Entity::discard);
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        }).thenSucceed();
    }
}

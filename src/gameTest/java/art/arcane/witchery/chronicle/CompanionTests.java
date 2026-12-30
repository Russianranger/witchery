package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.CovenCompanion;
import art.arcane.witchery.familiar.FamiliarBinding;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class CompanionTests {
    @GameTest(template = "qa_coven_arena", timeoutTicks = 200)
    public static void allFourCompanionsBindAndReturn(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        // The template supplies a floor only. Clear any existing terrain at the actual call site.
        level.setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        var owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Keeper"));
        owner.setPos(Vec3.atBottomCenterOf(pos.east(2)));
        level.addNewPlayer(owner);
        var area = new net.minecraft.world.phys.AABB(pos).inflate(7, 0, 7);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(level.isPositionEntityTicking(pos)
                && level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, area).contains(owner),
                "Waiting for both pet and owner to be tracked by the calling circle")).thenExecute(() -> {
            try {
                for (var type : List.of(FamiliarBinding.Type.RAVEN, FamiliarBinding.Type.SNAKE,
                        FamiliarBinding.Type.WOLF, FamiliarBinding.Type.IMP)) {
                    var key = type.name().toLowerCase(Locale.ROOT) + "_charm";
                    var recipe = level.getRecipeManager().byKey(ResourceLocation.parse("witchery:" + key));
                    test.assertTrue(recipe.isPresent() && recipe.get().getResultItem(level.registryAccess()).getItem()
                            instanceof art.arcane.witchery.item.CompanionCharm, "Survival recipe " + key);
                    var pet = (CovenCompanion) type.entityType().create(level);
                    pet.tame(owner);
                    pet.setPos(Vec3.atBottomCenterOf(pos));
                    pet.setColor(5);
                    test.assertTrue(level.addFreshEntity(pet), "Spawn " + type);
                    test.assertTrue(FamiliarBinding.bindNear(level, pos, false) && FamiliarBinding.nearby(owner) == pet,
                            "Bound living companion for " + type);
                    var name = pet.getName().getString();
                    var skill = ChronicleRules.Gift.valueOf(type.name());
                    test.assertTrue(skill.usable(type.name(), 0) && !skill.usable("CAT", 0)
                            && skill.usable("CAT", skill.bond), "Native and cross-species talents");
                    boolean flies = type == FamiliarBinding.Type.IMP || type == FamiliarBinding.Type.RAVEN;
                    test.assertTrue((pet.getNavigation() instanceof FlyingPathNavigation) == flies, "Correct navigation");
                    test.assertTrue(level.noCollision(pet), "Calling point blocked by " + level.getBlockState(pos) + " at " + pet.getBoundingBox());
                    FamiliarBinding.dismiss(owner, pet);
                    test.assertTrue(pet.isRemoved() && FamiliarBinding.nearby(owner) == null, "Dismiss " + type);
                    test.assertTrue(FamiliarBinding.callNear(level, pos, false), "Recall " + type);
                    var recalled = FamiliarBinding.nearby(owner);
                    test.assertTrue(recalled instanceof CovenCompanion other && other.species() == type
                            && other.color() == 5 && other.getName().getString().equals(name), "Restore identity and color");
                    FamiliarBinding.dismiss(owner, recalled);
                }
            } finally {
                level.removePlayerImmediately(owner, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
        }).thenSucceed();
    }
}

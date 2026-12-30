package art.arcane.witchery.entity;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.item.TaglockItem;
import art.arcane.witchery.registry.WitcheryItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ResidentGuardianTests {
    public static Mob resident(GameTestHelper test, String gender) {
        var type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.parse("mca:" + gender + "_villager"));
        Mob resident = (Mob) type.create(test.getLevel());
        resident.setCustomName(Component.literal("Test " + gender));
        return resident;
    }

    public static ItemStack sample(Mob resident) {
        var sample = new ItemStack(WitcheryItems.getRequired("taglockkit").get());
        TaglockItem.bindSignature(sample, resident);
        return sample;
    }

    @GameTest(template = "qa_coven_arena")
    public static void treefydRecognizesBothResidentTypesAfterReload(GameTestHelper test) {
        var owner = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "TownGardener"));
        var first = resident(test, "male");
        var other = resident(test, "female");
        var zombie = EntityType.ZOMBIE_VILLAGER.create(test.getLevel());
        var id = UUID.randomUUID();
        var list = new TreefydAllowlist();
        var sample = sample(first);
        test.assertTrue(first.getUUID().equals(TaglockItem.boundCreatureId(sample))
                && list.update(sample, owner, id, false), "Store the group without changing a unique taglock");
        CompoundTag saved = new CompoundTag();
        list.save(saved);
        var restored = new TreefydAllowlist();
        restored.load(saved);
        test.assertTrue(restored.knows(other) && !restored.knows(zombie), "Only living residents share the group");
        test.assertTrue(restored.update(sample(other), owner, id, true) && !restored.knows(first),
                "Remove the same group with either resident");
        owner.discard();
        test.succeed();
    }
}

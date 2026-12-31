package art.arcane.witchery.integration;

import art.arcane.witchery.config.WitcheryCommonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** MCA living residents inherit Villager, but registry-based rules need a common identity. */
public final class ResidentCompat {
    private ResidentCompat() {}

    public static boolean zombieResident(EntityType<?> type) {
        if (type == EntityType.ZOMBIE_VILLAGER) return true;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id.getNamespace().equals("mca") && WitcheryCommonConfig.ALLOW_MOD_INTEGRATION.get()
                && (id.getPath().equals("male_zombie_villager") || id.getPath().equals("female_zombie_villager"));
    }

    public static boolean matchesResident(ResourceLocation id) {
        return id.getNamespace().equals("mca") &&
                (id.getPath().equals("male_villager") || id.getPath().equals("female_villager"));
    }

    public static boolean replacesVillager(EntityType<?> type) {
        return replacesVillager(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    public static boolean replacesVillager(ResourceLocation id) {
        return matchesResident(id) && WitcheryCommonConfig.ALLOW_MOD_INTEGRATION.get();
    }

    public static ResourceLocation groupId(ResourceLocation id) {
        return replacesVillager(id) ? BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.VILLAGER) : id;
    }
}

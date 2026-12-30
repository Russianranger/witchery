package art.arcane.witchery.integration;

import art.arcane.witchery.config.WitcheryCommonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** Only bridge type-based recipes. MCA's living residents already extend Villager. */
public final class ResidentCompat {
    private ResidentCompat() {}

    public static boolean matchesResident(ResourceLocation id) {
        return id.getNamespace().equals("mca") &&
                (id.getPath().equals("male_villager") || id.getPath().equals("female_villager"));
    }

    public static boolean replacesVillager(EntityType<?> type) {
        return matchesResident(BuiltInRegistries.ENTITY_TYPE.getKey(type))
                && WitcheryCommonConfig.ALLOW_MOD_INTEGRATION.get();
    }
}

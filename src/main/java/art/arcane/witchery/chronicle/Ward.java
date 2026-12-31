package art.arcane.witchery.chronicle;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import static net.minecraft.world.effect.MobEffects.*;

/** Alternate Gravewatch heads share the core's owner, projectile checks and exponential tier cost. */
enum Ward {
    GRAVEWATCH("Gravewatch", Items.BONE), THORNHEART("Thornheart", Items.SWEET_BERRIES),
    BRAZIER("Witchfire Brazier", Items.BLAZE_POWDER), OBELISK("Mirror Obelisk", Items.AMETHYST_SHARD),
    TOTEM("Moonstone Totem", Items.QUARTZ), MONOLITH("Warding Monolith", Items.OBSIDIAN),
    BEACON("Soul Beacon", Items.SOUL_TORCH), LANTERN("Dream Lantern", Items.PHANTOM_MEMBRANE);

    final String title;
    final Item catalyst;
    Ward(String title, Item catalyst) { this.title = title; this.catalyst = catalyst; }
    static Ward load(String id) {
        for (var ward : values()) if (ward.name().equals(id)) return ward;
        return GRAVEWATCH;
    }
    void trigger(ServerPlayer owner, Mob mob, int tier) {
        switch (this) {
            case THORNHEART -> PathPerks.give(mob, MOVEMENT_SLOWDOWN, tier + 1);
            case BRAZIER -> mob.setSecondsOnFire(1 + tier);
            case OBELISK -> PathPerks.give(mob, GLOWING, 2 + tier * 2);
            case TOTEM -> PathPerks.give(mob, WEAKNESS, tier + 1);
            case MONOLITH -> PathPerks.give(owner, DAMAGE_RESISTANCE, 1 + tier);
            case BEACON -> {
                if (owner.getRandom().nextInt(12) < tier) OracleBrew.restore(owner, 1);
            }
            case LANTERN -> mob.knockback(0.15 * tier, owner.getX() - mob.getX(), owner.getZ() - mob.getZ());
            default -> { }
        }
    }
}

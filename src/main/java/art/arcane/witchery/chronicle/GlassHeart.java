package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Reusable tier-three trophy. The cooldown is shared by all hearts in a player's inventory. */
public final class GlassHeart extends Item {
    public GlassHeart() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC)); }

    @Override public void appendHoverText(ItemStack item, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.literal("Spend 1 Prism Shard • Absorption II for 20s"));
        lines.add(Component.literal("Douse and heal up to 5 bound undead within 16 blocks by 30%"));
        lines.add(Component.literal("Recovery • 90s"));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack held = user.getItemInHand(hand);
        if (user instanceof ServerPlayer owner) {
            if (user.getCooldowns().isOnCooldown(this) || !MirrorChart.spend(owner, WitcheryItems.PRISM_SHARD.get()))
                return MirrorChart.fail(user, held, "The Glass Heart needs a Prism Shard and 90 seconds to recover.");
            owner.getCooldowns().addCooldown(this, 1800);
            ExileEffects.add(owner, new MobEffectInstance(MobEffects.ABSORPTION, 400, 1));
            var dead = level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(16), mob -> GraveHost.bound(owner, mob)
                    && (mob.isOnFire() || mob.getHealth() < mob.getMaxHealth()));
            dead.sort(Comparator.<Mob>comparingInt(m -> m.isOnFire() ? 0 : 1)
                    .thenComparingDouble(m -> m.getHealth() / m.getMaxHealth()).thenComparingDouble(m -> m.distanceToSqr(owner)));
            for (var mob : dead.subList(0, Math.min(dead.size(), 5))) {
                mob.clearFire();
                OracleBrew.restore(mob, mob.getMaxHealth() * 0.30F);
                owner.serverLevel().sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY(0.6), mob.getZ(),
                        10, 0.3, 0.4, 0.3, 0.04);
            }
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }
}

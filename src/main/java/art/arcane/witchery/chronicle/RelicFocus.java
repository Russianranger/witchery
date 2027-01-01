package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Server-side, one target, one damage event. A miss during combat still respects recovery. */
public final class RelicFocus extends Item {
    private final Faction faction;

    public RelicFocus(Faction faction) {
        super(new Properties().rarity(Rarity.EPIC).stacksTo(1));
        this.faction = faction;
    }

    static String skill(Faction faction) {
        return switch (faction) {
            case BLOOD -> "Shadow • Drain up to one heart";
            case ASH -> "Fire • Weaken for 5s";
            case VEIL -> "Cold • Slow for 4s";
        };
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flags) {
        text.add(Component.literal("§6" + faction.champion + " • " + faction.seals + " seals • RPG Lv " + faction.level));
        text.add(Component.literal(skill(faction)));
        text.add(Component.literal("Use on a hostile within 16 blocks • 8s shared recovery"));
        text.add(Component.literal("Scales with study rank, RPG level and " + faction.title + " regalia"));
    }

    static float power(int rank, int pieces) {
        return (6 + 2 * rank) * (pieces == 4 ? 1.25F : 1);
    }

    static String blocked(Chronicle book, Faction faction) {
        if (book == null) return "Open your Field Grimoire on an active character first";
        if (book.stage() < faction.seals) return "Seal " + faction.seals + " Journey chapters first";
        if (book.character.level() < faction.level) return "Requires RPG level " + faction.level;
        if (!book.available(book.active())) return "Select an available study";
        if (book.remaining("focusAfter") > 0) return "Focus recovering • " + book.remaining("focusAfter") + "s";
        return null;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            var book = Chronicle.get(server, false);
            String reason = blocked(book, faction);
            if (reason == null) {
                var eye = player.getEyePosition();
                var end = player.pick(16, 1, false).getLocation();
                var hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                        player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                        e -> e.isPickable() && !e.isSpectator(), eye.distanceToSqr(end));
                if (hit != null && hit.getEntity() instanceof LivingEntity target && valid(book, target)) {
                    var result = cast(book, target);
                    reason = switch (result) {
                        case UNAVAILABLE -> "Focus unavailable • Check the server log";
                        case MISSED -> "The strike did not land";
                        case HIT -> null;
                    };
                } else reason = "Aim at a visible hostile within 16 blocks";
            }
            if (reason != null) server.displayClientMessage(Component.literal(reason), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static boolean valid(Chronicle book, LivingEntity target) {
        var player = book.player;
        return target instanceof Enemy && !(target instanceof Player) && target.isAlive() && target.isAttackable()
                && !target.isAlliedTo(player) && !player.isAlliedTo(target) && player.level() == target.level()
                && (!(target instanceof NightAdversary foe) || foe.belongsTo(book))
                && player.distanceToSqr(target) <= 256 && player.hasLineOfSight(target);
    }

    ExileCombat.Result cast(Chronicle book, LivingEntity target) {
        if (blocked(book, faction) != null || !valid(book, target)) return ExileCombat.Result.MISSED;
        var player = book.player;
        int pieces = Regalia.count(player, faction);
        int rank = book.active().rank(book.training(book.active()));
        int cooldown = pieces == 4 ? 100 : 160;
        book.data.putLong("focusAfter", player.server.overworld().getGameTime() + cooldown);
        WitcheryItems.FOCI.values().forEach(item -> player.getCooldowns().addCooldown(item.get(), cooldown));
        String element = switch (faction) {
            case BLOOD -> "Shadow";
            case ASH -> "Fire";
            case VEIL -> "Cold";
        };
        var result = ExileCombat.strike(player, target, element, power(rank, pieces),
                book.character.inPack() ? book.character.level() : 1);
        if (result != ExileCombat.Result.HIT) return result;
        switch (faction) {
            case BLOOD -> OracleBrew.restore(player, 2);
            case ASH -> ExileEffects.add(target, new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            case VEIL -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
        }
        var particle = switch (faction) {
            case BLOOD -> ParticleTypes.CRIMSON_SPORE;
            case ASH -> ParticleTypes.FLAME;
            case VEIL -> ParticleTypes.SNOWFLAKE;
        };
        player.serverLevel().sendParticles(particle, target.getX(), target.getY(0.5), target.getZ(),
                18, 0.3, 0.5, 0.3, 0.05);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL,
                SoundSource.PLAYERS, 0.6F, 0.9F + faction.ordinal() * 0.2F);
        return result;
    }
}

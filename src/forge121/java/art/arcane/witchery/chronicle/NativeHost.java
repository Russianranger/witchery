package art.arcane.witchery.chronicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Comparator;
import java.util.UUID;

import static art.arcane.witchery.chronicle.NativeJournal.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;

/** One sentry per keeper. Only the key travels in the stack. The keeper stores the actual mob. */
final class NativeHost extends Item {
    static final String OWNER = "WitcheryHostOwner", KEY = "WitcheryHostKey";
    NativeHost() { super(new Properties().stacksTo(1)); }

    static boolean bound(Entity entity) {
        return entity instanceof WitherSkeleton && entity.getPersistentData().hasUUID(OWNER);
    }
    static boolean foe(LivingEntity enemy) {
        return enemy instanceof Enemy && enemy.isAlive() && !(enemy instanceof ZombieVillager) && !bound(enemy) && !enemy.getPersistentData().hasUUID("oathMaster");
    }
    static boolean ours(ServerPlayer p, Entity e) {
        return bound(e) && p.getUUID().equals(e.getPersistentData().getUUID(OWNER))
                && book(p).hasUUID("fieldGuard") && e.getUUID().equals(book(p).getUUID("fieldGuard"));
    }
    static CompoundTag key(ItemStack seal) {
        return seal.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }
    static void seal(ServerPlayer p, ItemStack item) {
        UUID token = UUID.randomUUID();
        book(p).putUUID(KEY, token);
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putUUID(KEY, token));
        item.set(DataComponents.CUSTOM_NAME, Component.literal("Sealed • " + p.getScoreboardName()));
    }
    static boolean bind(ServerPlayer p, ItemStack item) {
        var d = book(p);
        if (!item.is(RELIQUARY.get()) || key(item).hasUUID(KEY)) return false;
        if (d.contains("keptGuard")) {
            seal(p, item);
            tell(p, "New seal issued. The previous key has expired.");
            return true;
        }
        if (d.hasUUID("fieldGuard") && !new OathPlay(p,d).active(ChronicleRules.Path.NECROMANCER)) { tell(p, "Crouch-use a blank reliquary on your deployed sentry first."); return false; }
        if (path(d) != ChronicleRules.Path.NECROMANCER || !ChronicleRules.isNight(p.level().getDayTime())) {
            tell(p, "Study Necromancer. Return at night with a bone block and one Lucid Thread."); return false;
        }
        int bone = p.getInventory().findSlotMatchingItem(new ItemStack(Items.BONE_BLOCK));
        int thread = p.getInventory().findSlotMatchingItem(new ItemStack(THREAD.get()));
        if (bone < 0 || thread < 0) { tell(p, "Bring a bone block and one Lucid Thread."); return false; }
        var mob = EntityType.WITHER_SKELETON.create(p.serverLevel());
        if (mob == null) return false;
        mob.setCustomName(Component.literal(p.getScoreboardName() + " • Sentry"));
        mob.getPersistentData().putUUID(OWNER, p.getUUID());
        mob.setPersistenceRequired();
        mob.setCanPickUpLoot(false);
        d.put("keptGuard", mob.saveWithoutId(new CompoundTag()));
        p.getInventory().removeItem(bone, 1);
        p.getInventory().removeItem(thread, 1);
        seal(p, item);
        tell(p, "Bound. Deploy on a dry solid block with three blocks clear.");
        return true;
    }
    static boolean store(ServerPlayer p, ItemStack item, LivingEntity target) {
        var d = book(p);
        if (!item.is(RELIQUARY.get()) || !ours(p, target) || !target.isAlive() || target.isPassenger()
                || target.isVehicle() || target.isRemoved() || target.distanceToSqr(p) > 36
                || d.contains("keptGuard") || key(item).hasUUID(KEY)) return false;
        var mob = (WitherSkeleton)target;
        if (mob.isLeashed()) return false;
        d.put("keptGuard", mob.saveWithoutId(new CompoundTag()));
        d.remove("fieldGuard");
        seal(p, item);
        mob.discard();
        return true;
    }
    static boolean deploy(ServerPlayer p, ItemStack item, BlockPos pos) {
        var d = book(p);
        var level = p.serverLevel();
        var token = key(item);
        if (!item.is(RELIQUARY.get()) || !token.hasUUID(KEY) || !d.hasUUID(KEY)
                || !token.getUUID(KEY).equals(d.getUUID(KEY)) || !d.contains("keptGuard")
                || d.hasUUID("fieldGuard") || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos.above(2))
                || !level.hasChunkAt(pos) || !level.mayInteract(p, pos)
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return false;
        var mob = EntityType.WITHER_SKELETON.create(level);
        if (mob == null) return false;
        mob.load(d.getCompound("keptGuard").copy());
        mob.setPos(pos.getBottomCenter());
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0;
        if (!bound(mob) || !mob.isAlive() || !mob.getPersistentData().getUUID(OWNER).equals(p.getUUID())
                || level.getEntity(mob.getUUID()) != null || !level.noCollision(mob)
                || !level.getEntities(mob, mob.getBoundingBox(), Entity::isAlive).isEmpty()
                || level.containsAnyLiquid(mob.getBoundingBox()) || !level.addFreshEntity(mob)) return false;
        d.putUUID("fieldGuard", mob.getUUID());
        OathHooks.raised(p,mob);
        d.remove(KEY);
        d.remove("keptGuard");
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.remove(KEY));
        item.remove(DataComponents.CUSTOM_NAME);
        return true;
    }

    @Override public InteractionResult useOn(UseOnContext hit) {
        if (hit.getClickedFace() != Direction.UP || !key(hit.getItemInHand()).hasUUID(KEY)) return InteractionResult.PASS;
        if (hit.getPlayer() instanceof ServerPlayer p && canWork(p)
                && !deploy(p, hit.getItemInHand(), hit.getClickedPos().above()))
            tell(p, "Check the keeper, active seal and three clear, dry blocks. Your item is safe.");
        return InteractionResult.sidedSuccess(hit.getLevel().isClientSide);
    }
    @Override public InteractionResult interactLivingEntity(ItemStack item, Player player, LivingEntity target, InteractionHand hand) {
        if (!player.isShiftKeyDown() || !bound(target)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && canWork(p) && !store(p, item, target))
            tell(p, "Only your own free sentry can enter a blank seal.");
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @SubscribeEvent public void join(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !bound(e.getEntity())) return;
        var mob = (WitherSkeleton)e.getEntity();
        mob.removeAllGoals(goal -> true);
        mob.setTarget(null);
        mob.goalSelector.addGoal(2, new MeleeAttackGoal(mob, 1.1, true));
    }
    @SubscribeEvent public void target(LivingChangeTargetEvent e) {
        if (bound(e.getEntity()) && e.getNewTarget() != null && !foe(e.getNewTarget())) e.setCanceled(true);
    }
    @SubscribeEvent public void tick(LivingEvent.LivingTickEvent e) {
        if (e.getEntity().level().isClientSide || !bound(e.getEntity()) || e.getEntity().tickCount % 10 != 0) return;
        var mob = (WitherSkeleton)e.getEntity();
        var p = mob.getServer().getPlayerList().getPlayer(mob.getPersistentData().getUUID(OWNER));
        if (p != null && !ours(p, mob)) { mob.discard(); return; }
        if (p == null || !p.isAlive() || p.level() != mob.level() || p.distanceToSqr(mob) > 1024) {
            mob.setTarget(null); mob.getNavigation().stop(); return;
        }
        var target = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(12),
                m -> foe(m) && !m.getPersistentData().contains("witcheryTrialExpiry") && !m.isAlliedTo(p) && mob.hasLineOfSight(m) && m.distanceToSqr(p) < 256)
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        mob.setTarget(target);
        if (target==null && mob.getPersistentData().getLong("postUntil")>p.level().getGameTime()) {
            var q=BlockPos.of(mob.getPersistentData().getLong("post"));
            if (q.closerThan(p.blockPosition(),24)) mob.getNavigation().moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,1.2);
            return;
        }
        if (target == null && mob.distanceToSqr(p) > 16) mob.getNavigation().moveTo(p, 1.05);
    }
}

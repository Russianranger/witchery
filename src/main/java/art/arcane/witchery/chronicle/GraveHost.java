package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.CreatureAlignment;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.registry.WitcheryEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Enemy;

import java.util.Comparator;
import java.util.List;

import static art.arcane.witchery.chronicle.ChronicleRules.Path.NECROMANCER;
import static art.arcane.witchery.chronicle.PathArt.*;
import static art.arcane.witchery.chronicle.Specializations.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Use Witchery's existing ownership, orders and lifetimes for raised undead and released spirits. */
public final class GraveHost {
    private GraveHost() {}

    static boolean bound(ServerPlayer player, Mob mob) {
        return mob.isAlive() && mob.getMobType() == MobType.UNDEAD && !CreatureAlignment.boss(mob)
                && mob.level() == player.level() && mob.distanceToSqr(player) <= 16 * 16
                && mob.hasEffect(WitcheryEffects.ENSLAVED.get()) && InfernalInfusion.owns(mob, player);
    }

    private static List<Mob> squad(Chronicle book, Training build) {
        var player = book.player;
        var mobs = player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16),
                mob -> bound(player, mob));
        // No persistent entity list. Give priority to those already fighting.
        mobs.sort(Comparator.comparing((Mob mob) -> mob.getTarget() == null)
                .thenComparingDouble(mob -> mob.distanceToSqr(player)).thenComparingInt(Mob::getId));
        return mobs.subList(0, Math.min(mobs.size(), Math.min(5, build.rank() + 1)));
    }

    static void rally(Chronicle book) {
        var build = training(book, NECROMANCER);
        var members = squad(book, build);
        for (Mob member : members) {
            OracleBrew.restore(member, member.getMaxHealth() * (build.knows(PURIFY) ? 0.50F : 0.25F));
            if (build.knows(PURIFY)) member.clearFire();
            if (build.branch() == Branch.MARROW) PathPerks.give(member, DAMAGE_RESISTANCE, 20);
            if (build.knows(OSSUARY)) PathPerks.give(member, ABSORPTION, 20);
            if (build.branch() == Branch.WRAITH) PathPerks.give(member, MOVEMENT_SPEED, 20);
            book.player.serverLevel().sendParticles(ParticleTypes.SOUL, member.getX(), member.getY(0.6),
                    member.getZ(), 6, 0.3, 0.35, 0.3, 0.02);
        }
        if (!members.isEmpty()) book.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "Rallied undead • " + members.size()), true);
    }

    public static boolean canRaise(ServerPlayer player) {
        return PathPerks.active(player, NECROMANCER) != null;
    }

    public static void ordered(ServerPlayer player, LivingEntity target) {
        var book = PathPerks.active(player, NECROMANCER);
        if (book != null) strike(book, target);
    }

    // One bonus per character, independent of the number of summons, their attack speed or repeated orders.
    static ExileCombat.Result strike(Chronicle book, LivingEntity ordered) {
        if (book.active() != NECROMANCER || !book.available(NECROMANCER) || book.remaining("hostAfter") > 0)
            return ExileCombat.Result.MISSED;
        var build = training(book, NECROMANCER);
        if (build.rank() < 2) return ExileCombat.Result.MISSED;
        var player = book.player;
        var members = squad(book, build);
        int reach = build.knows(WISP) ? 14 : 10;
        for (var member : members) {
            var target = member.getTarget();
            if (target == null || ordered != null && target != ordered || target.level() != player.level()
                    || Frost.protectedFrom(player, target) || !PathPerks.hostile(player, target) || !target.isAttackable() || member.isAlliedTo(target)
                    || target.distanceToSqr(player) > 24 * 24 || member.distanceToSqr(target) > reach * reach
                    || !member.hasLineOfSight(target) || !player.hasLineOfSight(target)) continue;
            book.data.putLong("hostAfter", book.clock() + (build.branch() == Branch.WRAITH ? 60 : 80));
            float base = 4 + build.rank() + Math.min(3, members.size() - 1);
            var result = ExileCombat.strike(ExileCombat.Channel.HOST, player, target, "Shadow", base,
                    book.character.inPack() ? book.character.level() : 1);
            if (result == ExileCombat.Result.HIT) {
                if (ordered != null) Frost.shatter(book, target);
                if (build.knows(HAUNT) && target.isAlive()) PathPerks.give(target, WEAKNESS, 6);
                player.serverLevel().sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.6),
                        target.getZ(), 8, 0.35, 0.4, 0.35, 0.04);
            }
            return result;
        }
        return ExileCombat.Result.MISSED;
    }

    static void killed(ServerPlayer owner, Mob minion, LivingEntity victim) {
        if (!(victim instanceof Enemy) || victim.getPersistentData().hasUUID("oathMaster") || RiteBridge.protectedKill(owner,victim)
                || owner.isAlliedTo(victim) || victim.isAlliedTo(owner) || !bound(owner, minion)
                || victim.level() != owner.level() || victim.distanceToSqr(owner) > 24 * 24) return;
        var book = Chronicle.get(owner,false);
        if (book != null && (book.active()==NECROMANCER || OathBook.physical(book.data,NECROMANCER)) && book.available(NECROMANCER)) {
            book.train(NECROMANCER);
            var oath=new OathPlay(owner,book.data);
            if ((Retinue.role(minion, book) != null || oath.has(Oath.DEATHLORD) && oath.capacity()==3)
                    && !CreatureAlignment.boss(victim)) {
                var tag = minion.getPersistentData();
                tag.putInt("HostKills", Math.min(24, tag.getInt("HostKills") + 1));
            }
        }
    }
}

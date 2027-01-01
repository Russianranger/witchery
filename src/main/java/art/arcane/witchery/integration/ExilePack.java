package art.arcane.witchery.integration;

import com.robertx22.library_of_exile.components.EntityInfoComponent;
import com.robertx22.library_of_exile.events.base.EventConsumer;
import com.robertx22.library_of_exile.events.base.ExileEvents;
import com.robertx22.mine_and_slash.config.forge.ServerContainer;
import com.robertx22.mine_and_slash.database.data.spells.entities.CalculatedSpellData;
import com.robertx22.mine_and_slash.database.data.stats.types.offense.WeaponDamage;
import com.robertx22.mine_and_slash.database.data.stats.types.resources.magic_shield.MagicShield;
import com.robertx22.mine_and_slash.database.registry.ExileDB;
import com.robertx22.mine_and_slash.mixin_ducks.DamageSourceDuck;
import com.robertx22.mine_and_slash.saveclasses.unit.ResourceType;
import com.robertx22.mine_and_slash.uncommon.datasaving.Load;
import com.robertx22.mine_and_slash.uncommon.effectdatas.DamageEvent;
import com.robertx22.mine_and_slash.uncommon.effectdatas.EventBuilder;
import com.robertx22.mine_and_slash.uncommon.effectdatas.GiveOrTake2;
import com.robertx22.mine_and_slash.uncommon.effectdatas.rework.EventData;
import com.robertx22.mine_and_slash.uncommon.effectdatas.rework.RestoreType;
import com.robertx22.mine_and_slash.uncommon.utilityclasses.AllyOrEnemy;
import com.robertx22.mine_and_slash.uncommon.utilityclasses.HealthUtils;
import com.robertx22.mine_and_slash.uncommon.utilityclasses.TeamUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Every typed call into Mine and Slash 6.4. Nothing may touch this class unless the RPG mod is installed, and callers
 * catch {@link LinkageError} so an API change switches one feature off instead of stopping the game.
 */
final class ExilePack {
    private ExilePack() {}

    static int level(LivingEntity entity) { return Load.Unit(entity).getLevel(); }

    static void level(LivingEntity entity, int level) {
        var unit = Load.Unit(entity);
        unit.setLevel(level);
        // Health and damage follow from the level, and from attributes that may have changed since the spawn.
        unit.setEquipsChanged();
    }

    /** Boss, uber and pinnacle are the ranks that never roll on an ordinary spawn. Summons are the other one. */
    static boolean boss(LivingEntity target) {
        var rank = Load.Unit(target).getMobRarity();
        return rank.weight <= 0 && !rank.id.equals("summon");
    }

    static float weapon(ServerPlayer player) {
        return Load.Unit(player).getUnit().getCalculatedStat(WeaponDamage.getInstance()).getValue();
    }

    /** Villagers and traders are on the pack's list of creatures that only take ordinary damage. */
    static boolean ordinary(LivingEntity target) { return ServerContainer.get().isMnsDamageBlacklisted(target); }

    static boolean sameSide(Player one, Player two) { return TeamUtils.areOnSameTeam(one, two, false); }

    /** Should this hit be stopped as friendly fire? Null leaves the question to the pack. */
    @Nullable
    static Boolean truce(Object event) {
        var hit = (DamageEvent) event;
        if (!(AllyOrEnemy.resolveOwner(hit.source) instanceof Player side)) return ExileBonds.servant(hit.target) ? false : null;
        if (!ExileBonds.servant(hit.source) || !AllyOrEnemy.allies.is(side, hit.target)) return null;
        hit.cancelDamage();
        return true;
    }

    /**
     * A share of the RPG health bar, sent as a heal so that healing stats and map rules apply. False while the
     * character has no bar yet, as in the first moments after joining.
     */
    static boolean heal(LivingEntity target, float share) {
        float bar = HealthUtils.getMaxHealth(target);
        if (!(bar > 0)) return false;
        EventBuilder.ofRestore(target, target, ResourceType.health, RestoreType.heal, bar * share).build().Activate();
        return true;
    }

    /** The hearts Mine and Slash has settled for this hit, or NaN when it left the hit to Minecraft. */
    static float settled(DamageSource source) {
        return source instanceof DamageSourceDuck hit && hit.hasMnsDamageOverride() ? hit.getMnsDamage() : Float.NaN;
    }

    static void settle(DamageSource source, float hearts) { ((DamageSourceDuck) source).setMnsDamage(hearts); }

    /** Put the shield that an effect grants into the pool. Mine and Slash only raises the ceiling. */
    static void fillShield(LivingEntity target, String id) {
        if (!ExileDB.ExileEffects().isRegistered(id)) return;
        var effect = ExileDB.ExileEffects().get(id);
        var active = Load.Unit(target).getStatusEffectsData();
        if (!active.has(effect)) return;
        var dose = active.get(effect);
        float granted = 0;
        for (var stat : effect.getExactStats(target, null, dose.stacks, dose.str_multi))
            if (stat.getType().isFlat() && stat.getStatId().equals(MagicShield.GUID)) granted += stat.getValue();
        if (granted > 0) Load.Unit(target).getResources().restore(target, ResourceType.magic_shield, granted);
    }

    /** Raise an effect to the wanted stacks. Like a potion, a weaker or shorter dose never replaces a better one. */
    static boolean give(LivingEntity caster, LivingEntity target, String id, int stacks, int ticks, boolean endless) {
        if (!ExileDB.ExileEffects().isRegistered(id)) return false;
        var effect = ExileDB.ExileEffects().get(id);
        var active = Load.Unit(target).getStatusEffectsData();
        int wanted = Math.min(stacks, effect.max_stacks), held = 0;
        if (active.has(effect)) {
            var running = active.get(effect);
            held = running.stacks;
            if (held > wanted || held == wanted && (running.is_infinite || !endless && running.ticks_left >= ticks)) return false;
        }
        var event = EventBuilder.ofEffect(CalculatedSpellData.NO_SPELL_RELATED, caster, target, Load.Unit(caster).getLevel(),
                effect, GiveOrTake2.give, endless ? 1 : ticks, endless).build();
        event.data.getNumber(EventData.STACKS).number = wanted - held;
        event.Activate();
        return true;
    }

    static void take(LivingEntity target, String id) {
        if (!ExileDB.ExileEffects().isRegistered(id)) return;
        var effect = ExileDB.ExileEffects().get(id);
        var active = Load.Unit(target).getStatusEffectsData();
        if (!active.has(effect)) return;
        var removed = active.get(effect);
        // Leave the map before the callback, the order Mine and Slash itself relies on.
        active.delete(effect);
        effect.onRemove(target, removed);
    }

    /** File a servant's damage under its owner, as the pack does for mercenaries, so its kills pay out. */
    static void creditServants() {
        ExileEvents.DAMAGE_AFTER_CALC.register(new EventConsumer<>() {
            @Override public void accept(ExileEvents.OnDamageEntity hit) {
                if (hit.source == null || hit.mob instanceof Player || !(hit.damage > 0) || hit.damage >= Integer.MAX_VALUE) return;
                var owner = ExileBonds.owner(hit.source.getEntity());
                if (owner == null || ExileBonds.servant(hit.mob)) return;
                EntityInfoComponent.get(hit.mob).getDamageStats().onDamagedBy(owner, hit.damage);
                hit.mob.setLastHurtByPlayer(owner);
            }

            /** Straight after the library has settled the number, next to the pack's own mercenary rule. */
            @Override public int callOrder() { return 11; }
        });
    }
}

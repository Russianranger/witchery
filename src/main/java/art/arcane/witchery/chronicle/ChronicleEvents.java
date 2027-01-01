package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.Demon;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileHealth;
import art.arcane.witchery.registry.WitcheryEffects;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import art.arcane.witchery.lycanthropy.Lycanthropy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static art.arcane.witchery.chronicle.ChronicleRules.Deed;

@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class ChronicleEvents {
    private ChronicleEvents() {}

    // LordOfTorment.hurt clamps the input. Also limit the final debit after RPG conversion.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void capTorment(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        if (event.getSource().getEntity() instanceof art.arcane.witchery.entity.SpectralUndead spirit
                && spirit.getType() == art.arcane.witchery.registry.WitcheryEntities.BANSHEE.get()) {
            float pulse = Math.max(1f, event.getEntity().getMaxHealth() * .1f);
            if (event.getAmount() > pulse) ExileHealth.settle(event, pulse);
        }
        if (!(event.getEntity() instanceof art.arcane.witchery.entity.LordOfTorment)) return;
        int cap = event.getSource().is(art.arcane.witchery.registry.WitcheryDamageTypes.DEMONIC) ? 8 : 5;
        if (event.getAmount() > cap) ExileHealth.settle(event, cap);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getAmount() <= 0) return;
        if (event.getEntity() instanceof ServerPlayer defender) {
            var book = Chronicle.get(defender, false);
            if (book != null) Lineages.protect(book, event);
        }
        if (event.getSource().getEntity() instanceof ServerPlayer player && PathPerks.hostile(player, event.getEntity())) {
            var book = Chronicle.get(player, false);
            if (book == null) return;
            Witchcraft.hit(book, event.getEntity());
            Lineages.hit(book, event.getEntity());
        }
    }

    @SubscribeEvent
    public static void arrival(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (event.getTo() == Level.END) Chronicle.record(player, Deed.END);
            if (event.getFrom() == art.arcane.witchery.world.WitcheryDimensions.TORMENT) {
                var b = Chronicle.get(player, false);
                if (b != null) Adventures.clearTrial(b.data);
            }
        }
    }

    public static void kill(ServerPlayer player, net.minecraft.world.entity.LivingEntity target) {
        if (!(target instanceof Enemy || target instanceof Demon) || target.getPersistentData().hasUUID("oathMaster")
                || RiteBridge.protectedKill(player,target)) return;
        Chronicle book = Chronicle.get(player, false);
        if (book == null) return;
        book.add(Deed.HUNT);
        LocalAffairs.slain(book, target);
        if (target.getMobType() == MobType.UNDEAD) book.add(Deed.UNDEAD);
        if (target instanceof Demon || target.level().dimension() == Level.NETHER) book.add(Deed.INFERNAL);
        if (Lycanthropy.isShifted(player)) book.add(Deed.WOLF);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void minionKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer fallen) {
            Chronicle.endOrdeal(fallen);
        }
        if (event.getSource().getEntity() instanceof Mob mob && mob.getMobType() == MobType.UNDEAD
                && mob.hasEffect(WitcheryEffects.ENSLAVED.get())) {
            var owner = InfernalInfusion.ownerOf(mob);
            if (owner != null) GraveHost.killed(owner, mob, event.getEntity());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        int tick = player.tickCount + player.getId();
        if (tick % 20 != 0) return;
        DreamBounties.explore(player);
        Chronicle book = Chronicle.get(player, false);
        if (book == null) return;
        if (tick % 100 == 0) {
            Homestead.work(book);
            FieldNotes.scan(book);
        }
        Retinue.tick(book);
        Adventures.tick(book);
        Lineages.tick(book);
        if (book.active() == ChronicleRules.Path.NECROMANCER) GraveHost.strike(book, null);
        if (tick % 200 == 0 && ChronicleRules.isNight(player.server.overworld().getDayTime())) book.nightTick();
    }
}

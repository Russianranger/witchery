package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.Demon;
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

    @SubscribeEvent
    public static void arrival(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTo() == Level.END) Chronicle.record(player, Deed.END);
    }

    public static void kill(ServerPlayer player, net.minecraft.world.entity.LivingEntity target) {
        if (!(target instanceof Enemy || target instanceof Demon)) return;
        Chronicle book = Chronicle.get(player, false);
        if (book == null) return;
        book.add(Deed.HUNT);
        if (target.getMobType() == MobType.UNDEAD) book.add(Deed.UNDEAD);
        if (target instanceof Demon || target.level().dimension() == Level.NETHER) book.add(Deed.INFERNAL);
        if (Lycanthropy.isShifted(player)) book.add(Deed.WOLF);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || (player.tickCount + player.getId()) % 200 != 0
                || !ChronicleRules.isNight(player.server.overworld().getDayTime())) return;
        Chronicle book = Chronicle.get(player, false);
        if (book != null) book.nightTick();
    }
}

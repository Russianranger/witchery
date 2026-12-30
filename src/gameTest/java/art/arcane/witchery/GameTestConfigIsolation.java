package art.arcane.witchery;

import art.arcane.witchery.config.WitcheryServerConfig;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

/** GameTests change and restore server values within one tick. Use the loaded settings in memory so
 * a simultaneous file reload cannot undo a change or read a half-written TOML file mid-assertion. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class GameTestConfigIsolation {
    private GameTestConfigIsolation() {}

    @SubscribeEvent
    public static void onStart(ServerStartingEvent event) {
        if (!(event.getServer() instanceof GameTestServer)) return;
        for (ModConfig config : ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER)) {
            if (config.getSpec() == WitcheryServerConfig.SPEC) {
                WitcheryServerConfig.SPEC.acceptConfig(CommentedConfig.copy(config.getConfigData()));
                Witchery.LOGGER.info("Isolated Witchery server config for the GameTest run");
            }
        }
    }
}

package sonar.fluxnetworks.dev;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.ModAPIManager;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import sonar.fluxnetworks.FluxNetworks;

/**
 * Registers the dev tools; only called when {@link DevMode#isEnabled()}.
 */
public final class DevRegistry {

    public static Block devEnergy;

    private DevRegistry() {
    }

    public static void preInit() {
        // the dev energy blocks implement the RF API
        if (ModAPIManager.INSTANCE.hasAPI("CoFHAPI|energy")) {
            devEnergy = new BlockDevEnergy();
            GameRegistry.registerBlock(devEnergy, BlockDevEnergy.ItemDevEnergy.class, "dev_energy");
            GameRegistry.registerTileEntity(TileDevRFSource.class, FluxNetworks.MODID + ":DevRFSource");
            GameRegistry.registerTileEntity(TileDevRFSink.class, FluxNetworks.MODID + ":DevRFSink");
        }
        FMLCommonHandler.instance().bus().register(DevSelfTest.TICKER);
        FMLCommonHandler.instance().bus().register(DevServerTasks.TICKER);
        FluxNetworks.logger.info("Flux Networks dev tools enabled");
    }

    public static void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandFluxTest());
    }
}

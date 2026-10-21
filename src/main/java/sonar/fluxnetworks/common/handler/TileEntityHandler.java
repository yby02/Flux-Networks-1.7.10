package sonar.fluxnetworks.common.handler;

import com.google.common.collect.Lists;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModAPIManager;
import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.energy.ITileEnergyHandler;
import sonar.fluxnetworks.api.tiles.IFluxConnector;
import sonar.fluxnetworks.common.integration.energy.GTEnergyHandler;
import sonar.fluxnetworks.common.integration.energy.IC2EnergyHandler;
import sonar.fluxnetworks.common.integration.energy.RedstoneFluxHandler;
import sonar.fluxnetworks.common.tileentity.TileFluxController;
import sonar.fluxnetworks.common.tileentity.TileFluxPlug;
import sonar.fluxnetworks.common.tileentity.TileFluxPoint;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TileEntityHandler {

    public static List<ITileEnergyHandler> tileEnergyHandlers = Lists.newArrayList();
    public static Map<String, Integer> blockBlacklist = new HashMap<>();

    public static void registerTileEntity() {
        GameRegistry.registerTileEntity(TileFluxController.class, FluxNetworks.MODID + ":FluxController");
        GameRegistry.registerTileEntity(TileFluxPoint.class, FluxNetworks.MODID + ":FluxPoint");
        GameRegistry.registerTileEntity(TileFluxPlug.class, FluxNetworks.MODID + ":FluxPlug");
        GameRegistry.registerTileEntity(TileFluxStorage.class, FluxNetworks.MODID + ":FluxStorage");
        GameRegistry.registerTileEntity(TileFluxStorage.Herculean.class, FluxNetworks.MODID + ":HerculeanFluxStorage");
        GameRegistry.registerTileEntity(TileFluxStorage.Gargantuan.class, FluxNetworks.MODID + ":GargantuanFluxStorage");
    }

    /**
     * 1.7.10 has no Forge Energy: RF (CoFH API) takes its place. GT5 goes first so that GT machines
     * get EU at their own voltage instead of through an IC2 / RF bridge.
     */
    public static void registerEnergyHandler() {
        if (Loader.isModLoaded("gregtech")) {
            tileEnergyHandlers.add(GTEnergyHandler.INSTANCE);
        }
        if (ModAPIManager.INSTANCE.hasAPI("CoFHAPI|energy")) {
            tileEnergyHandlers.add(RedstoneFluxHandler.INSTANCE);
            ItemEnergyHandler.itemEnergyHandlers.add(RedstoneFluxHandler.INSTANCE);
        }
        if (Loader.isModLoaded("IC2")) {
            tileEnergyHandlers.add(IC2EnergyHandler.INSTANCE);
            ItemEnergyHandler.itemEnergyHandlers.add(IC2EnergyHandler.INSTANCE);
        }
    }

    private static boolean isBlacklisted(TileEntity tile) {
        Block block = tile.getBlockType();
        if (block == null) {
            return false;
        }
        String s = GameData.getBlockRegistry().getNameForObject(block);
        if (s != null && blockBlacklist.containsKey(s)) {
            int meta = blockBlacklist.get(s);
            return meta == -1 || meta == tile.getBlockMetadata();
        }
        return false;
    }

    @Nullable
    public static ITileEnergyHandler getEnergyHandler(TileEntity tile, ForgeDirection side) {
        if (tile instanceof IFluxConnector) {
            return null;
        }
        if (isBlacklisted(tile)) {
            return null;
        }
        for (ITileEnergyHandler handler : tileEnergyHandlers) {
            if (handler.hasCapability(tile, side)) {
                return handler;
            }
        }
        return null;
    }

    public static boolean canRenderConnection(TileEntity tile, ForgeDirection side) {
        if (tile == null) {
            return false;
        }
        if (tile instanceof IFluxConnector) {
            return false;
        }
        if (isBlacklisted(tile)) {
            return false;
        }
        for (ITileEnergyHandler handler : tileEnergyHandlers) {
            if (handler.hasCapability(tile, side)) {
                return true;
            }
        }
        return false;
    }
}

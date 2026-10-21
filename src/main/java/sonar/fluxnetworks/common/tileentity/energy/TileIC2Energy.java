package sonar.fluxnetworks.common.tileentity.energy;

import cpw.mods.fml.common.Optional;
import ic2.api.energy.event.EnergyTileLoadEvent;
import ic2.api.energy.event.EnergyTileUnloadEvent;
import ic2.api.energy.tile.IEnergySink;
import ic2.api.energy.tile.IEnergySource;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.FluxNetworks;

/**
 * IC2 EU side of a flux plug / point (1 EU = 4 RF, same ratio as 1.12.2).
 * 1.7.10 tiles have no onLoad(), so the tile joins the IC2 energy net on its first server tick.
 */
@Optional.InterfaceList({
        @Optional.Interface(iface = "ic2.api.energy.tile.IEnergySink", modid = "IC2"),
        @Optional.Interface(iface = "ic2.api.energy.tile.IEnergySource", modid = "IC2")
})
public abstract class TileIC2Energy extends TileRedstoneFlux implements IEnergySink, IEnergySource {

    private boolean IC2Connected = false;

    @Override
    public void updateEntity() {
        super.updateEntity();
        if (!IC2Connected && !worldObj.isRemote && FluxNetworks.proxy.ic2Loaded) {
            loadIC2Tile();
            IC2Connected = true;
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        unloadIC2();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        unloadIC2();
    }

    private void unloadIC2() {
        if (IC2Connected && !worldObj.isRemote) {
            unloadIC2Tile();
            IC2Connected = false;
        }
    }

    @Optional.Method(modid = "IC2")
    private void loadIC2Tile() {
        MinecraftForge.EVENT_BUS.post(new EnergyTileLoadEvent(this));
    }

    @Optional.Method(modid = "IC2")
    private void unloadIC2Tile() {
        MinecraftForge.EVENT_BUS.post(new EnergyTileUnloadEvent(this));
    }

    /**
     * 1.12.2 always demanded Integer.MAX_VALUE; the IC2 1.7.10 energy net handles rejected energy less
     * gracefully, so the demand here is what the plug can really take this tick.
     */
    @Override
    @Optional.Method(modid = "IC2")
    public double getDemandedEnergy() {
        if (!getConnectionType().isPlug() || !isActive()) {
            return 0;
        }
        long max = 0;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            max = Math.max(max, getTransferHandler().receiveFromSupplier(Long.MAX_VALUE >> 3, side, true));
        }
        return max / 4D;
    }

    @Override
    @Optional.Method(modid = "IC2")
    public int getSinkTier() {
        return 5;
    }

    @Override
    @Optional.Method(modid = "IC2")
    public boolean acceptsEnergyFrom(TileEntity emitter, ForgeDirection direction) {
        return getConnectionType().isPlug();
    }

    /**
     * @param directionFrom the side of this tile the energy enters from (IC2 1.7.10 semantics)
     */
    @Override
    @Optional.Method(modid = "IC2")
    public double injectEnergy(ForgeDirection directionFrom, double amount, double voltage) {
        if (getConnectionType().isPlug() && isActive()) {
            return amount - getTransferHandler().receiveFromSupplier((long) amount * 4, directionFrom, false) / 4D;
        }
        return amount;
    }

    @Override
    @Optional.Method(modid = "IC2")
    public boolean emitsEnergyTo(TileEntity receiver, ForgeDirection direction) {
        return getConnectionType().isPoint();
    }

    @Override
    @Optional.Method(modid = "IC2")
    public double getOfferedEnergy() {
        return 0;
    }

    @Override
    @Optional.Method(modid = "IC2")
    public void drawEnergy(double amount) {
    }

    @Override
    @Optional.Method(modid = "IC2")
    public int getSourceTier() {
        return 5;
    }
}

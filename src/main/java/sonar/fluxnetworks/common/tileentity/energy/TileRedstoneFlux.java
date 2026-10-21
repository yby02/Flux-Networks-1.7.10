package sonar.fluxnetworks.common.tileentity.energy;

import cofh.api.energy.IEnergyHandler;
import cofh.api.energy.IEnergyProvider;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.common.Optional;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;

/**
 * RF (CoFH API) side of a flux plug / point. In 1.7.10 RF replaces 1.12.2's Forge Energy as the native unit.
 */
@Optional.InterfaceList({
        @Optional.Interface(iface = "cofh.api.energy.IEnergyReceiver", modid = "CoFHAPI|energy"),
        @Optional.Interface(iface = "cofh.api.energy.IEnergyProvider", modid = "CoFHAPI|energy"),
        @Optional.Interface(iface = "cofh.api.energy.IEnergyHandler", modid = "CoFHAPI|energy")
})
public abstract class TileRedstoneFlux extends TileFluxCore implements IEnergyReceiver, IEnergyProvider, IEnergyHandler {

    @Override
    @Optional.Method(modid = "CoFHAPI|energy")
    public boolean canConnectEnergy(ForgeDirection from) {
        return true;
    }

    /**
     * Same values as 1.12.2's Forge Energy reader (the buffer and the transfer limit), which probes
     * like Waila show; the RF receive / extract logic does not depend on them.
     */
    @Override
    @Optional.Method(modid = "CoFHAPI|energy")
    public int getEnergyStored(ForgeDirection from) {
        return (int) Math.min(getTransferBuffer(), Integer.MAX_VALUE);
    }

    @Override
    @Optional.Method(modid = "CoFHAPI|energy")
    public int getMaxEnergyStored(ForgeDirection from) {
        return (int) Math.min(getMaxTransferLimit(), Integer.MAX_VALUE);
    }

    @Override
    @Optional.Method(modid = "CoFHAPI|energy")
    public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate) {
        if (getConnectionType().isPlug() && isActive() && from != ForgeDirection.UNKNOWN) {
            return (int) getTransferHandler().receiveFromSupplier(maxReceive, from, simulate);
        }
        return 0;
    }

    @Override
    @Optional.Method(modid = "CoFHAPI|energy")
    public int extractEnergy(ForgeDirection from, int maxExtract, boolean simulate) {
        return 0;
    }
}

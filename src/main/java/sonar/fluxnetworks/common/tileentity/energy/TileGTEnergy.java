package sonar.fluxnetworks.common.tileentity.energy;

import cpw.mods.fml.common.Optional;
import gregtech.api.interfaces.tileentity.IEnergyConnected;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * GregTech 5 EU side of a flux plug / point (replaces 1.12.2's GTCE energy container capability).
 * GT cables and generators push EU into a plug through {@link IEnergyConnected#injectEnergyUnits}.
 */
@Optional.Interface(iface = "gregtech.api.interfaces.tileentity.IEnergyConnected", modid = "gregtech")
public abstract class TileGTEnergy extends TileIC2Energy implements IEnergyConnected {

    @Override
    @Optional.Method(modid = "gregtech")
    public long injectEnergyUnits(ForgeDirection side, long voltage, long amperage) {
        if (!getConnectionType().isPlug() || !isActive() || voltage <= 0 || amperage <= 0 || side == ForgeDirection.UNKNOWN) {
            return 0;
        }
        long perAmp = saturatedMultiply(voltage, 4);
        long simulated = getTransferHandler().receiveFromSupplier(saturatedMultiply(perAmp, amperage), side, true);
        long amps = Math.min(amperage, simulated / perAmp);
        if (amps <= 0) {
            return 0;
        }
        getTransferHandler().receiveFromSupplier(perAmp * amps, side, false);
        return amps;
    }

    @Override
    @Optional.Method(modid = "gregtech")
    public boolean inputEnergyFrom(ForgeDirection side) {
        return getConnectionType().isPlug();
    }

    @Override
    @Optional.Method(modid = "gregtech")
    public boolean outputsEnergyTo(ForgeDirection side) {
        return getConnectionType().isPoint();
    }

    @Override
    @Optional.Method(modid = "gregtech")
    public byte getColorization() {
        return -1;
    }

    @Override
    @Optional.Method(modid = "gregtech")
    public byte setColorization(byte color) {
        return -1;
    }

    private static long saturatedMultiply(long a, long b) {
        long r = a * b;
        if (a != 0 && (r / a != b || r < 0)) {
            return Long.MAX_VALUE;
        }
        return r;
    }
}

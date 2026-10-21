package sonar.fluxnetworks.common.integration.energy;

import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IBasicEnergyContainer;
import gregtech.api.interfaces.tileentity.IEnergyConnected;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTECable;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.energy.IItemEnergyHandler;
import sonar.fluxnetworks.api.energy.ITileEnergyHandler;

import javax.annotation.Nonnull;

/**
 * GregTech 5 (GTNH) EU, replacing 1.12.2's GTCE energy container capability (1 EU = 4 RF).
 * Machines are charged at their own input voltage; cables at their rated voltage and amperage, so a
 * flux point never overloads them. GT electric items use the IC2 item API, which IC2EnergyHandler covers.
 */
public class GTEnergyHandler implements ITileEnergyHandler, IItemEnergyHandler {

    public static final GTEnergyHandler INSTANCE = new GTEnergyHandler();

    /** cleared if the cable class of this GT5 version differs from the one compiled against */
    private static boolean cableSupport = true;

    private GTEnergyHandler() {
    }

    @Override
    public boolean hasCapability(@Nonnull TileEntity tile, ForgeDirection side) {
        return !tile.isInvalid() && tile instanceof IEnergyConnected;
    }

    /**
     * GT cables report no energy input side; like GT's own generators, energy is injected into them directly
     * and the cable answers with the amperes it took.
     */
    @Override
    public boolean canAddEnergy(@Nonnull TileEntity tile, ForgeDirection side) {
        return hasCapability(tile, side) && (isCable(tile) || ((IEnergyConnected) tile).inputEnergyFrom(side));
    }

    private static boolean isCable(TileEntity tile) {
        if (cableSupport && tile instanceof IGregTechTileEntity) {
            try {
                return ((IGregTechTileEntity) tile).getMetaTileEntity() instanceof MTECable;
            } catch (LinkageError e) {
                cableSupport = false;
                FluxNetworks.logger.warn("Unsupported GregTech version, flux points will not charge GT cables directly", e);
            }
        }
        return false;
    }

    @Override
    public boolean canRemoveEnergy(@Nonnull TileEntity tile, ForgeDirection side) {
        return false;
    }

    @Override
    public long addEnergy(long amount, @Nonnull TileEntity tile, ForgeDirection side, boolean simulate) {
        if (!(tile instanceof IEnergyConnected)) {
            return 0;
        }
        long[] rating = getRating(tile);
        if (rating == null) {
            return 0;
        }
        long voltage = rating[0], amperage = rating[1], demand = rating[2];
        if (voltage <= 0 || amperage <= 0 || demand <= 0) {
            return 0;
        }
        if (simulate) {
            return Math.min(Math.min(demand, voltage * amperage) << 2, amount);
        }
        long vol = Math.min(Math.min(voltage, demand), amount >> 2);
        if (vol <= 0) {
            return 0;
        }
        long amp = Math.min(amperage, (amount >> 2) / vol);
        if (amp <= 0) {
            return 0;
        }
        return vol * ((IEnergyConnected) tile).injectEnergyUnits(side, vol, amp) << 2;
    }

    /**
     * @return {voltage, amperage, demand in EU} the tile can take, or null if unknown
     */
    private static long[] getRating(TileEntity tile) {
        if (cableSupport && tile instanceof IGregTechTileEntity) {
            try {
                IMetaTileEntity mte = ((IGregTechTileEntity) tile).getMetaTileEntity();
                if (mte instanceof MTECable) {
                    MTECable cable = (MTECable) mte;
                    // the cable passes energy on, so its demand is what it can carry this tick
                    return new long[]{cable.mVoltage, cable.mAmperage, cable.mVoltage * cable.mAmperage};
                }
            } catch (LinkageError e) {
                cableSupport = false;
                FluxNetworks.logger.warn("Unsupported GregTech version, flux points will not charge GT cables directly", e);
            }
        }
        if (tile instanceof IBasicEnergyContainer) {
            IBasicEnergyContainer container = (IBasicEnergyContainer) tile;
            long demand = container.getEUCapacity() - container.getStoredEU();
            return new long[]{container.getInputVoltage(), container.getInputAmperage(), demand};
        }
        return null;
    }

    @Override
    public long removeEnergy(long amount, @Nonnull TileEntity tile, ForgeDirection side) {
        return 0;
    }

    @Override
    public boolean hasCapability(@Nonnull ItemStack stack) {
        return false;
    }

    @Override
    public boolean canAddEnergy(@Nonnull ItemStack stack) {
        return false;
    }

    @Override
    public boolean canRemoveEnergy(@Nonnull ItemStack stack) {
        return false;
    }

    @Override
    public long addEnergy(long amount, @Nonnull ItemStack stack, boolean simulate) {
        return 0;
    }

    @Override
    public long removeEnergy(long amount, @Nonnull ItemStack stack) {
        return 0;
    }
}

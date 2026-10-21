package sonar.fluxnetworks.dev;

import cofh.api.energy.IEnergyProvider;
import cofh.api.energy.IEnergyReceiver;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Dev only: an endless RF generator that pushes up to {@link #rate} RF per tick into its neighbours,
 * the way RF generators do in 1.7.10 (the receiver decides how much it takes).
 */
public class TileDevRFSource extends TileEntity implements IEnergyProvider {

    public int rate = 5000;
    public long totalSent;
    public long lastTickSent;

    @Override
    public void updateEntity() {
        if (worldObj.isRemote) {
            return;
        }
        long sentThisTick = 0;
        int left = rate;
        for (ForgeDirection dir : ForgeDirection.VALID_DIRECTIONS) {
            if (left <= 0) {
                break;
            }
            TileEntity tile = worldObj.getTileEntity(xCoord + dir.offsetX, yCoord + dir.offsetY, zCoord + dir.offsetZ);
            if (tile instanceof IEnergyReceiver && ((IEnergyReceiver) tile).canConnectEnergy(dir.getOpposite())) {
                int sent = ((IEnergyReceiver) tile).receiveEnergy(dir.getOpposite(), left, false);
                left -= sent;
                sentThisTick += sent;
            }
        }
        lastTickSent = sentThisTick;
        totalSent += sentThisTick;
    }

    @Override
    public int extractEnergy(ForgeDirection from, int maxExtract, boolean simulate) {
        return Math.min(maxExtract, rate);
    }

    @Override
    public int getEnergyStored(ForgeDirection from) {
        return Integer.MAX_VALUE / 2;
    }

    @Override
    public int getMaxEnergyStored(ForgeDirection from) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean canConnectEnergy(ForgeDirection from) {
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        if (tag.hasKey("rate")) {
            rate = tag.getInteger("rate");
        }
        totalSent = tag.getLong("total");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("rate", rate);
        tag.setLong("total", totalSent);
    }
}

package sonar.fluxnetworks.dev;

import cofh.api.energy.IEnergyReceiver;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Dev only: an RF consumer that accepts up to {@link #rate} RF per tick and counts what arrives.
 */
public class TileDevRFSink extends TileEntity implements IEnergyReceiver {

    public int rate = Integer.MAX_VALUE;
    public long totalReceived;
    /** received during the current tick and during the last complete tick */
    private long thisTick, lastTick;
    private long tickStamp = -1;

    private void roll() {
        long now = worldObj == null ? 0 : worldObj.getTotalWorldTime();
        if (now != tickStamp) {
            lastTick = now == tickStamp + 1 ? thisTick : 0;
            thisTick = 0;
            tickStamp = now;
        }
    }

    public long getLastTickReceived() {
        roll();
        return lastTick;
    }

    @Override
    public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate) {
        roll();
        int accepted = (int) Math.max(0, Math.min(maxReceive, rate - thisTick));
        if (!simulate) {
            thisTick += accepted;
            totalReceived += accepted;
        }
        return accepted;
    }

    @Override
    public int getEnergyStored(ForgeDirection from) {
        return 0;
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
        totalReceived = tag.getLong("total");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("rate", rate);
        tag.setLong("total", totalReceived);
    }
}

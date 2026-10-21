package sonar.fluxnetworks.common.tileentity;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.common.handler.TileEntityHandler;
import sonar.fluxnetworks.common.tileentity.energy.TileGTEnergy;

/**
 * Flux plug / point: tiles that exchange energy with their neighbours.
 * (The One Probe's IBigPower from 1.12.2 is replaced by the Waila provider in 1.7.10.)
 */
public abstract class TileFluxConnector extends TileGTEnergy {

    @Override
    public void updateTransfers(ForgeDirection... facings) {
        super.updateTransfers(facings);
        boolean sendUpdate = false;
        for (ForgeDirection facing : facings) {
            int x = xCoord + facing.offsetX, y = yCoord + facing.offsetY, z = zCoord + facing.offsetZ;
            TileEntity tile = worldObj.blockExists(x, y, z) ? worldObj.getTileEntity(x, y, z) : null;
            boolean b = connections[facing.ordinal()] != 0;
            boolean c = TileEntityHandler.canRenderConnection(tile, facing.getOpposite());
            if (b != c) {
                connections[facing.ordinal()] = (byte) (c ? 1 : 0);
                sendUpdate = true;
            }
        }
        if (sendUpdate) {
            sendPackets();
        }
    }
}

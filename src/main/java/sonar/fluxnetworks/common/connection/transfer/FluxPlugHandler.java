package sonar.fluxnetworks.common.connection.transfer;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraft.world.World;
import sonar.fluxnetworks.api.energy.ITileEnergyHandler;
import sonar.fluxnetworks.common.connection.FluxNetworkServer;
import sonar.fluxnetworks.common.handler.TileEntityHandler;
import sonar.fluxnetworks.common.tileentity.TileFluxPlug;

import javax.annotation.Nonnull;
import java.util.EnumMap;
import java.util.Map;

public class FluxPlugHandler extends BasicTransferHandler<TileFluxPlug> {

    private final Map<ForgeDirection, ConnectionTransfer> transfers = new EnumMap<>(ForgeDirection.class);

    private long received;
    private long removed;

    public FluxPlugHandler(TileFluxPlug fluxPlug) {
        super(fluxPlug);
    }

    @Override
    public void onCycleStart() {
        for (ConnectionTransfer transfer : transfers.values()) {
            if (transfer != null) {
                transfer.onCycleStart();
            }
        }
    }

    @Override
    public void onCycleEnd() {
        change = received;
        received = 0;
        removed = 0;
    }

    @Override
    public long removeFromBuffer(long energy) {
        long a = Math.min(Math.min(energy, buffer), device.getLogicLimit() - removed);
        if (a <= 0) {
            return 0;
        }
        buffer -= a;
        removed += a;
        return a;
    }

    @Override
    public long receiveFromSupplier(long amount, @Nonnull ForgeDirection side, boolean simulate) {
        if (device.getNetwork().isInvalid()) {
            return 0;
        }
        ConnectionTransfer transfer = transfers.get(side);
        if (transfer != null) {
            long a = ((FluxNetworkServer) device.getNetwork()).bufferLimiter - buffer;
            if (a <= 0) {
                return 0;
            }
            a = Math.min(amount, Math.min(a, device.getLogicLimit()) - buffer);
            if (a <= 0) {
                return 0;
            }
            if (!simulate) {
                buffer += a;
                received += a; // external additions happen outside the transfer cycle.
                transfer.onEnergyReceived(a);
            }
            return a;
        }
        return 0;
    }

    @Override
    public void updateTransfers(@Nonnull ForgeDirection... faces) {
        updateSidedTransfers(device.getFluxWorld(), device.xCoord, device.yCoord, device.zCoord, transfers, faces);
    }

    static void updateSidedTransfers(World world, int x, int y, int z, Map<ForgeDirection, ConnectionTransfer> transfers, @Nonnull ForgeDirection[] faces) {
        for (ForgeDirection dir : faces) {
            int tx = x + dir.offsetX, ty = y + dir.offsetY, tz = z + dir.offsetZ;
            // don't load the neighbour chunk just to look for a tile (1.7.10 getTileEntity loads chunks)
            TileEntity tile = world.blockExists(tx, ty, tz) ? world.getTileEntity(tx, ty, tz) : null;
            ConnectionTransfer transfer = transfers.get(dir);
            ITileEnergyHandler handler;
            if (tile == null || (handler = TileEntityHandler.getEnergyHandler(tile, dir.getOpposite())) == null) {
                transfers.put(dir, null);
            } else if (transfer == null || transfer.getTile() != tile) {
                transfers.put(dir, new ConnectionTransfer(handler, tile, dir));
            } else if (transfer.getTile().isInvalid()) {
                transfers.put(dir, null);
            }
        }
    }
}

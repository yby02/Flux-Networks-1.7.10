package sonar.fluxnetworks.common.block;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.tileentity.TileFluxConnector;

/**
 * Plug and point: refresh the sided energy transfers when a neighbour changes
 * (1.12.2's observedNeighborChange; the connection arms are drawn from the tile data by the client renderer).
 */
public abstract class BlockSidedConnection extends BlockFluxCore {

    public BlockSidedConnection(String name) {
        super(name);
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
        super.onNeighborBlockChange(world, x, y, z, neighbor);
        if (!world.isRemote) {
            TileEntity tile = world.getTileEntity(x, y, z);
            if (tile instanceof TileFluxConnector) {
                ((TileFluxConnector) tile).updateTransfers(ForgeDirection.VALID_DIRECTIONS);
            }
        }
    }

    @Override
    public void onNeighborChange(IBlockAccess world, int x, int y, int z, int tileX, int tileY, int tileZ) {
        super.onNeighborChange(world, x, y, z, tileX, tileY, tileZ);
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileFluxConnector && tile.getWorldObj() != null && !tile.getWorldObj().isRemote) {
            ForgeDirection dir = FluxUtils.getBlockDirection(x, y, z, tileX, tileY, tileZ);
            if (dir != ForgeDirection.UNKNOWN) {
                ((TileFluxConnector) tile).updateTransfers(dir);
            }
        }
    }
}

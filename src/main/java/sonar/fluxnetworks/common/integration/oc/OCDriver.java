package sonar.fluxnetworks.common.integration.oc;

import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.prefab.DriverSidedTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public class OCDriver extends DriverSidedTileEntity {

    @Override
    public Class<?> getTileEntityClass() {
        return IOCPeripheral.class;
    }

    @Override
    public ManagedEnvironment createEnvironment(World world, int x, int y, int z, ForgeDirection side) {
        TileEntity tileEntity = world.getTileEntity(x, y, z);
        if (tileEntity instanceof IOCPeripheral) {
            return new OCEnvironment((IOCPeripheral) tileEntity);
        }
        return null;
    }
}

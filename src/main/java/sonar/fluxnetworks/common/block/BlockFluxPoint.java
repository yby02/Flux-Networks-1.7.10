package sonar.fluxnetworks.common.block;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.common.tileentity.TileFluxPoint;

import java.util.List;

public class BlockFluxPoint extends BlockSidedConnection {

    public BlockFluxPoint() {
        super("fluxPoint");
        setBlockBounds(0.375F, 0.375F, 0.375F, 0.625F, 0.625F, 0.625F);
    }

    @Override
    public void addInformation(ItemStack stack, List<String> tooltip) {
        tooltip.add(FluxTranslate.FLUX_POINT_TOOLTIP.t());
    }

    @Override
    public TileEntity createTileEntity(World world, int metadata) {
        return new TileFluxPoint();
    }
}

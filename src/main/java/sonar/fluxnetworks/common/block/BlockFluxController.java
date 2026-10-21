package sonar.fluxnetworks.common.block;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.common.tileentity.TileFluxController;

import java.util.List;

public class BlockFluxController extends BlockFluxCore {

    public BlockFluxController() {
        super("FluxController");
        setBlockBounds(0.0625F, 0.0625F, 0.0625F, 1 - 0.0625F, 1 - 0.0625F, 1 - 0.0625F);
    }

    @Override
    public void addInformation(ItemStack stack, List<String> tooltip) {
        tooltip.add(FluxTranslate.FLUX_CONTROLLER_TOOLTIP.t());
    }

    @Override
    public TileEntity createTileEntity(World world, int metadata) {
        return new TileFluxController();
    }
}

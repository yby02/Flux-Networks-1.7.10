package sonar.fluxnetworks.common.block;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.common.tileentity.TileFluxPlug;

import java.util.List;

public class BlockFluxPlug extends BlockSidedConnection {

    public BlockFluxPlug() {
        super("FluxPlug");
        setBlockBounds(0.25F, 0.25F, 0.25F, 0.75F, 0.75F, 0.75F);
    }

    @Override
    public void addInformation(ItemStack stack, List<String> tooltip) {
        tooltip.add(FluxTranslate.FLUX_PLUG_TOOLTIP.t());
    }

    @Override
    public TileEntity createTileEntity(World world, int metadata) {
        return new TileFluxPlug();
    }
}

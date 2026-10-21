package sonar.fluxnetworks.client.render;

import com.gtnewhorizons.angelica.api.ThreadSafeISBRH;
import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import sonar.fluxnetworks.client.FluxColorHandler;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;

/**
 * Block renderer of all flux devices; draws the 1.12.2 model of the device from the tile state
 * (connected texture, connection arms, network colour). Stateless, so it can run on Angelica's chunk threads.
 */
@SideOnly(Side.CLIENT)
@ThreadSafeISBRH(perThread = false)
public class FluxBlockRenderer implements ISimpleBlockRenderingHandler {

    private final int renderId;

    public FluxBlockRenderer(int renderId) {
        this.renderId = renderId;
    }

    @Override
    public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
        // items are drawn by FluxItemRenderer (it needs the stack for the colour); this is only a fallback
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        FluxDeviceModels.render(t, -0.5, -0.5, -0.5, block, true, null, i -> FluxColorHandler.NO_NETWORK_COLOR, false);
        t.draw();
    }

    @Override
    public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, RenderBlocks renderer) {
        TileEntity tile = world.getTileEntity(x, y, z);
        TileFluxCore flux = tile instanceof TileFluxCore ? (TileFluxCore) tile : null;
        Tessellator t = Tessellator.instance;
        t.setBrightness(block.getMixedBrightnessForBlock(world, x, y, z));
        int color = FluxColorHandler.getBlockColor(flux);
        boolean connected = flux != null && flux.connected;
        byte[] connections = flux != null ? flux.connections : new byte[6];
        FluxDeviceModels.render(t, x, y, z, block, connected, connections, i -> i == 1 ? color : -1, true);
        return true;
    }

    @Override
    public boolean shouldRender3DInInventory(int modelId) {
        return true;
    }

    @Override
    public int getRenderId() {
        return renderId;
    }
}

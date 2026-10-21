package sonar.fluxnetworks.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.client.IItemRenderer;
import org.lwjgl.opengl.GL11;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.client.FluxColorHandler;
import sonar.fluxnetworks.common.block.BlockFluxStorage;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.data.FluxNetworkData;

/**
 * Item form of the flux devices: the "inventory" variant of the 1.12.2 blockstates (all connection arms),
 * tinted from the stack (1.12.2 IItemColor), and for storages the stored energy (1.12.2 TEISR).
 */
@SideOnly(Side.CLIENT)
public class FluxItemRenderer implements IItemRenderer {

    @Override
    public boolean handleRenderType(ItemStack item, ItemRenderType type) {
        return type != ItemRenderType.FIRST_PERSON_MAP;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
        return helper == ItemRendererHelper.INVENTORY_BLOCK || helper == ItemRendererHelper.ENTITY_BOBBING
                || helper == ItemRendererHelper.ENTITY_ROTATION;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        Block block = Block.getBlockFromItem(stack.getItem());
        if (block == null) {
            return;
        }
        GL11.glPushMatrix();
        // inventory and dropped items are drawn around the origin, held items from the block corner
        if (type == ItemRenderType.INVENTORY || type == ItemRenderType.ENTITY) {
            GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        int color = FluxColorHandler.colorMultiplier(stack);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        boolean connected = !(block instanceof sonar.fluxnetworks.common.block.BlockFluxController);
        FluxDeviceModels.render(t, 0, 0, 0, block, connected, null, i -> i == 1 ? color : -1, false);
        t.draw();

        if (block instanceof BlockFluxStorage) {
            NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.FLUX_DATA);
            if (tag != null) {
                int colour = FluxColorHandler.getOrRequestNetworkColor(tag.getInteger(FluxNetworkData.NETWORK_ID));
                TileFluxStorageRenderer.render(tag.getLong("energy"), ((BlockFluxStorage) block).getMaxStorage(), colour);
            }
        }
        GL11.glPopMatrix();
    }
}

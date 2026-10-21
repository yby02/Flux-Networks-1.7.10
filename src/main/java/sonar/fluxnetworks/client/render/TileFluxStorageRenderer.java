package sonar.fluxnetworks.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import org.lwjgl.opengl.GL11;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;

/**
 * The glowing energy level inside flux storages (additive blending in the network colour).
 */
@SideOnly(Side.CLIENT)
public class TileFluxStorageRenderer extends TileEntitySpecialRenderer {

    private static final float PX = 1 / 16F;

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (tile instanceof TileFluxStorage) {
            TileFluxStorage storage = (TileFluxStorage) tile;
            GL11.glPushMatrix();
            GL11.glTranslated(x, y, z);
            render(storage.getTransferBuffer(), storage.getMaxTransferLimit(), storage.color | 0xff000000);
            GL11.glPopMatrix();
        }
    }

    /**
     * Draws the energy level in block coordinates (0..1) at the current GL position.
     */
    public static void render(long stored, long capacity, int colour) {
        if (stored <= 0 || capacity <= 0) {
            return;
        }
        stored = Math.min(stored, capacity);
        float bottom = 2 * PX;
        float top = Math.max(2.2F * PX, (float) ((double) stored * (1 - 3 * PX) / capacity) + bottom);
        float a = (colour >> 24 & 255) / 255.0F;
        float r = (colour >> 16 & 255) / 255.0F;
        float g = (colour >> 8 & 255) / 255.0F;
        float b = (colour & 255) / 255.0F;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);

        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.setColorRGBA_F(r, g, b, a);
        float lo = 2 * PX, hi = 1 - 2 * PX;
        // the four glass sides, one pixel inside the frame
        quadZ(t, 1 - PX, lo, hi, bottom, top);
        quadZ(t, PX, lo, hi, bottom, top);
        quadX(t, 1 - PX, lo, hi, bottom, top);
        quadX(t, PX, lo, hi, bottom, top);
        // the surface
        t.addVertex(PX, top, PX);
        t.addVertex(PX, top, 1 - PX);
        t.addVertex(1 - PX, top, 1 - PX);
        t.addVertex(1 - PX, top, PX);
        t.draw();

        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glPopAttrib();
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void quadZ(Tessellator t, float z, float x0, float x1, float y0, float y1) {
        t.addVertex(x0, y0, z);
        t.addVertex(x1, y0, z);
        t.addVertex(x1, y1, z);
        t.addVertex(x0, y1, z);
    }

    private static void quadX(Tessellator t, float x, float z0, float z1, float y0, float y1) {
        t.addVertex(x, y0, z0);
        t.addVertex(x, y1, z0);
        t.addVertex(x, y1, z1);
        t.addVertex(x, y0, z1);
    }
}

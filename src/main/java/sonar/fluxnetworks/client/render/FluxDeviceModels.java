package sonar.fluxnetworks.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.IIcon;
import sonar.fluxnetworks.common.block.BlockFluxController;
import sonar.fluxnetworks.common.block.BlockFluxPlug;
import sonar.fluxnetworks.common.block.BlockFluxPoint;
import sonar.fluxnetworks.common.block.BlockFluxStorage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What the deleted 1.12.2 blockstate JSONs described: which model and texture variables each device uses,
 * the texture swap of the "connected" property, and the six rotated connection arms of plugs and points.
 */
@SideOnly(Side.CLIENT)
public final class FluxDeviceModels {

    private static final String P = "fluxnetworks:model/";

    /** connection arm rotations by ForgeDirection ordinal (down, up, north, south, west, east): {x, y} */
    private static final int[][] CONNECTION_ROTATIONS = {{0, 0}, {180, 0}, {90, 180}, {90, 0}, {90, 90}, {90, 270}};

    private static FluxModel plug, point, connection, controller, storage;
    private static final Map<String, IIcon> icons = new HashMap<>();

    private FluxDeviceModels() {}

    /**
     * Loads the models and registers every texture they reference (called on block texture stitching).
     */
    public static void registerIcons(IIconRegister register) {
        IResourceManager manager = Minecraft.getMinecraft().getResourceManager();
        plug = FluxModel.load(manager, "fluxplug");
        point = FluxModel.load(manager, "fluxpoint");
        connection = FluxModel.load(manager, "fluxconnection");
        controller = FluxModel.load(manager, "fluxcontroller");
        storage = FluxModel.load(manager, "fluxstorage");

        Set<String> names = new HashSet<>();
        for (boolean connected : new boolean[]{true, false}) {
            plug.collectTextures(sidedTextures("flux_plug", connected), names);
            connection.collectTextures(sidedTextures("flux_plug", connected), names);
            point.collectTextures(sidedTextures("flux_point", connected), names);
            connection.collectTextures(sidedTextures("flux_point", connected), names);
            controller.collectTextures(controllerTextures(connected), names);
            for (int tier = 1; tier <= 3; tier++) {
                storage.collectTextures(storageTextures(tier, connected), names);
            }
        }
        icons.clear();
        for (String name : names) {
            icons.put(name, register.registerIcon(name));
        }
    }

    private static Map<String, String> sidedTextures(String base, boolean connected) {
        Map<String, String> map = new HashMap<>();
        map.put("0", P + base + (connected ? "_on" : "_off"));
        map.put("colour", P + base + "_colour");
        return map;
    }

    private static Map<String, String> controllerTextures(boolean connected) {
        Map<String, String> map = new HashMap<>();
        map.put("0", P + "fluxcontroller_bottom");
        map.put("1", P + "flux_controller");
        map.put("colour", P + "fluxcontroller_colour");
        map.put("top", P + (connected ? "fluxcontroller_on" : "fluxcontroller_off"));
        return map;
    }

    private static Map<String, String> storageTextures(int tier, boolean connected) {
        Map<String, String> map = new HashMap<>();
        map.put("colour", P + "tier" + tier + "_colour");
        map.put("1", P + "tier" + tier + (connected ? "" : "_off"));
        return map;
    }

    /**
     * Particle / breaking texture of a device (1.12.2 "particle" texture).
     */
    public static String getParticleTexture(Block block) {
        if (block instanceof BlockFluxPlug) {
            return P + "flux_plug_on";
        }
        if (block instanceof BlockFluxPoint) {
            return P + "flux_point_on";
        }
        if (block instanceof BlockFluxController) {
            return P + "fluxcontroller_bottom";
        }
        if (block instanceof BlockFluxStorage) {
            return P + "tier" + ((BlockFluxStorage) block).getTier();
        }
        return P + "gray";
    }

    /**
     * @param connections connection arms by ForgeDirection ordinal, or null for all six (item form)
     */
    public static void render(Tessellator t, double x, double y, double z, Block block, boolean connected, byte[] connections,
                              FluxModel.TintProvider tint, boolean shade) {
        if (plug == null) {
            return;
        }
        if (block instanceof BlockFluxPlug || block instanceof BlockFluxPoint) {
            boolean isPlug = block instanceof BlockFluxPlug;
            Map<String, String> textures = sidedTextures(isPlug ? "flux_plug" : "flux_point", connected);
            (isPlug ? plug : point).render(t, x, y, z, icons, textures, 0, 0, tint, shade);
            for (int side = 0; side < 6; side++) {
                if (connections == null || connections[side] == 1) {
                    connection.render(t, x, y, z, icons, textures, CONNECTION_ROTATIONS[side][0], CONNECTION_ROTATIONS[side][1], tint, shade);
                }
            }
        } else if (block instanceof BlockFluxController) {
            controller.render(t, x, y, z, icons, controllerTextures(connected), 0, 0, tint, shade);
        } else if (block instanceof BlockFluxStorage) {
            storage.render(t, x, y, z, icons, storageTextures(((BlockFluxStorage) block).getTier(), connected), 0, 0, tint, shade);
        }
    }
}

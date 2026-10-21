package sonar.fluxnetworks.client;

import com.google.common.collect.Lists;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.apache.commons.lang3.tuple.Pair;
import sonar.fluxnetworks.api.network.NetworkSettings;
import sonar.fluxnetworks.api.utils.FluxConfigurationType;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.client.gui.basic.GuiFluxCore;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.data.FluxNetworkData;
import sonar.fluxnetworks.common.handler.PacketHandler;
import sonar.fluxnetworks.common.item.ItemConfigurator;
import sonar.fluxnetworks.common.network.PacketColorRequest;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Network colour of blocks and items (1.12.2 IBlockColor / IItemColor for tintindex 1), plus the client side
 * cache of network colours and names for items whose network is not in the client network list.
 */
public class FluxColorHandler {

    public static final int DEFAULT_COLOR = FluxUtils.getIntFromColor(41, 94, 138);
    public static final int NO_NETWORK_COLOR = FluxUtils.getIntFromColor(178, 178, 178);
    public static final Map<Integer, Integer> colorCache = new HashMap<>();
    public static final Map<Integer, String> nameCache = new HashMap<>();
    private static List<Integer> requests = new ArrayList<>();
    private static List<Integer> sent_requests = new ArrayList<>();

    public static void reset() {
        colorCache.clear();
        nameCache.clear();
        requests.clear();
    }

    public static void loadColorCache(int id, int color) {
        if (id != -1) {
            colorCache.put(id, color);
        }
    }

    public static void loadNameCache(int id, String name) {
        if (id != -1) {
            nameCache.put(id, name);
        }
    }

    public static void placeRequest(int id) {
        if (id != -1 && !requests.contains(id) && !sent_requests.contains(id)) {
            requests.add(id);
        }
    }

    public static int getOrRequestNetworkColor(int id) {
        if (id == -1) {
            return NO_NETWORK_COLOR;
        }
        Integer cached = colorCache.get(id);
        if (cached != null) {
            return cached;
        }
        placeRequest(id);
        return NO_NETWORK_COLOR;
    }

    public static String getOrRequestNetworkName(int id) {
        if (id == -1) {
            return "NONE";
        }
        String cached = nameCache.get(id);
        if (cached != null) {
            return cached;
        }
        placeRequest(id);
        return "WAITING FOR SERVER";
    }

    public static int tickCount;

    public static void sendRequests() {
        if (!requests.isEmpty()) {
            tickCount++;
            if (tickCount > 40) {
                tickCount = 0;
                PacketHandler.network.sendToServer(new PacketColorRequest.ColorRequestMessage(Lists.newArrayList(requests)));
                sent_requests.addAll(requests);
                requests.clear();
            }
        }
    }

    public static void receiveCache(Map<Integer, Pair<Integer, String>> cache) {
        cache.forEach((ID, DETAILS) -> {
            loadColorCache(ID, DETAILS.getLeft());
            loadNameCache(ID, DETAILS.getRight());
            sent_requests.remove(ID);
            requests.remove(ID);
        });
    }

    /**
     * Colour of the tinted parts of a placed device.
     */
    public static int getBlockColor(TileFluxCore tile) {
        if (tile == null) {
            return DEFAULT_COLOR;
        }
        if (!tile.connected) {
            return NO_NETWORK_COLOR;
        }
        return FluxUtils.getBrighterColor(tile.color, 1.2);
    }

    /**
     * Colour of the tinted parts of a device item.
     */
    public static int colorMultiplier(ItemStack stack) {
        if (stack.hasTagCompound() && stack.getTagCompound().getBoolean(FluxUtils.GUI_COLOR)) {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (screen instanceof GuiFluxCore) {
                GuiFluxCore guiFluxCore = (GuiFluxCore) screen;
                return guiFluxCore.network.isInvalid() ? NO_NETWORK_COLOR : guiFluxCore.network.getSetting(NetworkSettings.NETWORK_COLOR) | 0xff000000;
            }
        }
        NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.FLUX_DATA);
        if (tag != null) {
            return getOrRequestNetworkColor(tag.getInteger(FluxNetworkData.NETWORK_ID));
        }
        return NO_NETWORK_COLOR;
    }

    public static int colorMultiplierForConfigurator(ItemStack stack) {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (screen instanceof GuiFluxCore) {
            GuiFluxCore guiFluxCore = (GuiFluxCore) screen;
            if (guiFluxCore.connector instanceof ItemConfigurator.NetworkConnector) {
                return guiFluxCore.network.getSetting(NetworkSettings.NETWORK_COLOR);
            }
        }
        NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.CONFIGS_TAG);
        if (tag != null) {
            return getOrRequestNetworkColor(tag.getInteger(FluxConfigurationType.NETWORK.getNBTName()));
        }
        return NO_NETWORK_COLOR;
    }
}

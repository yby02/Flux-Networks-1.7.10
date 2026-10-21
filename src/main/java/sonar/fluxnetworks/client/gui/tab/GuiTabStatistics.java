package sonar.fluxnetworks.client.gui.tab;

import sonar.fluxnetworks.client.gui.basic.GlStateManager;
import org.lwjgl.opengl.GL11;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import sonar.fluxnetworks.api.gui.EnumNavigationTabs;
import sonar.fluxnetworks.api.network.INetworkConnector;
import sonar.fluxnetworks.api.network.NetworkSettings;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.utils.NBTType;
import sonar.fluxnetworks.client.gui.LineChart;
import sonar.fluxnetworks.client.gui.basic.GuiTabCore;
import sonar.fluxnetworks.common.connection.NetworkStatistics;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.handler.PacketHandler;
import sonar.fluxnetworks.common.network.PacketNetworkUpdateRequest;
import sonar.fluxnetworks.common.registry.RegistryBlocks;

public class GuiTabStatistics extends GuiTabCore {

    private NetworkStatistics stats = network.getSetting(NetworkSettings.NETWORK_STATISTICS);
    private LineChart chart;
    private int timer = 0;
    private static NBTTagCompound GUI_COLOR_TAG;
    private static ItemStack plug;
    private static ItemStack point;
    private static ItemStack storage;
    private static ItemStack controller;

    static {
        GUI_COLOR_TAG = new NBTTagCompound();
        GUI_COLOR_TAG.setBoolean(FluxUtils.GUI_COLOR, true);
        plug = new ItemStack(RegistryBlocks.FLUX_PLUG);
        plug.setTagCompound(GUI_COLOR_TAG);
        point = new ItemStack(RegistryBlocks.FLUX_POINT);
        point.setTagCompound(GUI_COLOR_TAG);
        storage = new ItemStack(RegistryBlocks.FLUX_STORAGE_1);
        storage.setTagCompound(GUI_COLOR_TAG);
        controller = new ItemStack(RegistryBlocks.FLUX_CONTROLLER);
        controller.setTagCompound(GUI_COLOR_TAG);
    }

    public GuiTabStatistics(EntityPlayer player, INetworkConnector connector) {
        super(player, connector);
    }

    public EnumNavigationTabs getNavigationTab() {
        return EnumNavigationTabs.TAB_STATISTICS;
    }

    @Override
    protected void drawForegroundLayer(int mouseX, int mouseY) {
        super.drawForegroundLayer(mouseX, mouseY);
        if (networkValid) {
            int color = network.getSetting(NetworkSettings.NETWORK_COLOR);
            renderNetwork(network.getSetting(NetworkSettings.NETWORK_NAME), color, 20, 8);

            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.PLUGS.t() + EnumChatFormatting.GRAY + ": " +
                    EnumChatFormatting.RESET + stats.fluxPlugCount, 12, 24, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.POINTS.t() + EnumChatFormatting.GRAY + ": " +
                    EnumChatFormatting.RESET + stats.fluxPointCount, 12, 36, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.STORAGES.t() + EnumChatFormatting.GRAY + ": " +
                    EnumChatFormatting.RESET + stats.fluxStorageCount, 82, 24, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.CONTROLLERS.t() + EnumChatFormatting.GRAY + ": " +
                    EnumChatFormatting.RESET + stats.fluxControllerCount, 82, 36, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.INPUT.t() + EnumChatFormatting.GRAY + ": " + EnumChatFormatting.RESET +
                    FluxUtils.format(stats.energyInput, FluxUtils.TypeNumberFormat.COMPACT, network.getSetting(NetworkSettings.NETWORK_ENERGY), true), 12, 48, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.OUTPUT.t() + EnumChatFormatting.GRAY + ": " + EnumChatFormatting.RESET +
                    FluxUtils.format(stats.energyOutput, FluxUtils.TypeNumberFormat.COMPACT, network.getSetting(NetworkSettings.NETWORK_ENERGY), true), 12, 60, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.BUFFER.t() + EnumChatFormatting.GRAY + ": " + EnumChatFormatting.RESET +
                    FluxUtils.format(stats.totalBuffer, FluxUtils.TypeNumberFormat.COMPACT, network.getSetting(NetworkSettings.NETWORK_ENERGY), false), 12, 72, color);
            fontRendererObj.drawString(EnumChatFormatting.GRAY + FluxTranslate.ENERGY.t() + EnumChatFormatting.GRAY + ": " + EnumChatFormatting.RESET +
                    FluxUtils.format(stats.totalEnergy, FluxUtils.TypeNumberFormat.COMPACT, network.getSetting(NetworkSettings.NETWORK_ENERGY), false), 12, 84, color);

            GlStateManager.scale(0.75, 0.75, 0.75);
            drawCenteredString(fontRendererObj, FluxTranslate.AVERAGE_TICK.t() + ": " + stats.averageTickMicro + " \u00b5s/t", (int) ((xSize / 2) * (1 / 0.75)), (int) ((ySize - 2) * (1 / 0.75)), color);
            GlStateManager.scale(1 / 0.75, 1 / 0.75, 1 / 0.75);

        } else {
            renderNavigationPrompt(FluxTranslate.ERROR_NO_SELECTED.t(), FluxTranslate.TAB_SELECTION.t());
        }
    }

    @Override
    protected void drawBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        super.drawBackgroundLayer(partialTicks, mouseX, mouseY);
        if (networkValid && chart != null) {
            chart.drawChart(mc);
            chart.updateHeight(partialTicks);
        }
    }

    @Override
    public void initGui() {
        super.initGui();
        configureNavigationButtons(EnumNavigationTabs.TAB_STATISTICS, navigationTabs);

        if (networkValid) {
            chart = new LineChart(width / 2 - 48, height / 2 + 20, 50, 6, "s", "RF");
            chart.updateData(stats.energyChange);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (networkValid) {
            if (timer == 0) {
                PacketHandler.network.sendToServer(new PacketNetworkUpdateRequest.UpdateRequestMessage(network.getNetworkID(), NBTType.NETWORK_STATISTICS));
            }
            if (timer == 1) {
                chart.updateData(stats.energyChange);
            }
            timer++;
            timer %= 20;
        }
    }
}

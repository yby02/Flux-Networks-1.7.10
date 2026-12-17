package sonar.fluxnetworks.client.gui.basic;

import com.google.common.collect.Lists;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.gui.EnumFeedbackInfo;
import sonar.fluxnetworks.api.network.ConnectionType;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.network.INetworkConnector;
import sonar.fluxnetworks.api.tiles.IFluxConnector;
import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.client.gui.button.NormalButton;
import sonar.fluxnetworks.client.gui.button.SlidedSwitchButton;
import sonar.fluxnetworks.client.gui.button.TextboxButton;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.api.network.NetworkSettings;
import sonar.fluxnetworks.common.handler.PacketHandler;
import sonar.fluxnetworks.common.item.ItemAdminConfigurator;
import sonar.fluxnetworks.common.item.ItemConfigurator;
import sonar.fluxnetworks.common.network.PacketSetConfiguratorNetwork;
import sonar.fluxnetworks.common.network.PacketTile;
import sonar.fluxnetworks.common.network.PacketTileHandler;
import sonar.fluxnetworks.common.network.PacketTileType;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.api.utils.Coord4D;
import sonar.fluxnetworks.api.utils.NBTUtils;
import org.lwjgl.opengl.GL11;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.List;
import java.util.UUID;

public abstract class GuiFluxCore extends GuiPopUpHost {

    public List<List<? extends GuiButtonCore>> buttonLists = Lists.newArrayList();
    protected List<NormalButton> buttons = Lists.newArrayList();
    protected List<TextboxButton> textBoxes = Lists.newArrayList();
    protected List<SlidedSwitchButton> switches = Lists.newArrayList();

    public IFluxNetwork network;
    public volatile AccessLevel accessPermission = AccessLevel.NONE;
    /** UUID the server uses for the local player; learned from the permission reply. */
    public volatile UUID selfUUID;
    protected boolean networkValid;
    private int timer1;

    public GuiFluxCore(EntityPlayer player, INetworkConnector connector) {
        super(player, connector);
        this.network = FluxNetworkCache.instance.getClientNetwork(connector.getNetworkID());
        this.networkValid = !network.isInvalid();
        this.selfUUID = FluxNetworkCache.instance.clientPlayerUUID;
    }

    /**
     * @return the UUID used by the server for this player, or the client-side UUID when talking to
     * an older server that does not send it
     */
    public UUID getSelfUUID() {
        return selfUUID != null ? selfUUID : player.getUniqueID();
    }

    @Override
    public void initGui(){
        super.initGui();
        buttonLists.clear();
        buttons.clear();
        switches.clear();
        textBoxes.clear();

        buttonLists.add(buttons);
        buttonLists.add(switches);
    }

    protected void drawForegroundLayer(int mouseX, int mouseY) {
        super.drawForegroundLayer(mouseX, mouseY);
        textBoxes.forEach(TextboxButton::drawTextBox);
        buttonLists.forEach(list -> list.forEach(b -> b.drawButton(mc, mouseX, mouseY, guiLeft, guiTop)));
    }

    protected void drawBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        super.drawBackgroundLayer(partialTicks, mouseX, mouseY);
        buttonLists.forEach(list -> list.forEach(b -> b.updateButton(partialTicks, mouseX, mouseY)));
    }

    @Override
    public void mouseMainClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseMainClicked(mouseX, mouseY, mouseButton);
        CYCLE: for(List<? extends GuiButtonCore> list : buttonLists){
           for(GuiButtonCore button : list){
                if(button.clickable && button.isMouseHovered(mc, mouseX - guiLeft, mouseY - guiTop)) {
                    onButtonClicked(button, mouseX - guiLeft, mouseY - guiTop, mouseButton);
                    break CYCLE;
                }
            }
        }
        textBoxes.forEach(b -> b.mouseClicked(mouseX - guiLeft, mouseY - guiTop, mouseButton));
    }

    public void onButtonClicked(GuiButtonCore button, int mouseX, int mouseY, int mouseButton){}


    protected void keyTypedMain(char c, int k) {

        for(TextboxButton text : textBoxes) {
            if(text.isFocused()) {
                text.textboxKeyTyped(c, k);
            }
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if(timer1 == 0) {
            this.network = FluxNetworkCache.instance.getClientNetwork(connector.getNetworkID());
            this.networkValid = !network.isInvalid();
        }
        timer1++;
        timer1 %= 20;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        FluxNetworks.proxy.setFeedback(EnumFeedbackInfo.NONE, false);
        FluxNetworks.proxy.setFeedback(EnumFeedbackInfo.NONE, true);
    }

    @Override
    protected void drawFluxDefaultBackground() {
        GlStateManager.pushMatrix();
        mc.getTextureManager().bindTexture(BACKGROUND);
        this.drawTexturedModalRect(width / 2 - 128, height / 2 - 128, 0, 0, 256, 256);
        float f = (float)(network.getSetting(NetworkSettings.NETWORK_COLOR) >> 16 & 255) / 255.0F;
        float f1 = (float)(network.getSetting(NetworkSettings.NETWORK_COLOR) >> 8 & 255) / 255.0F;
        float f2 = (float)(network.getSetting(NetworkSettings.NETWORK_COLOR) & 255) / 255.0F;
        GlStateManager.color(f, f1, f2);
        mc.getTextureManager().bindTexture(FRAME);
        this.drawTexturedModalRect(width / 2 - 128, height / 2 - 128, 0, 0, 256, 256);
        GlStateManager.popMatrix();
    }

    protected void renderTransfer(IFluxConnector fluxConnector, int color, int x, int y) {
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0f, 1.0f, 1.0f);

        fontRendererObj.drawString(FluxUtils.getTransferInfo(fluxConnector.getConnectionType(), network.getSetting(NetworkSettings.NETWORK_ENERGY), fluxConnector.getTransferChange()), x, y, color);
        fontRendererObj.drawString((fluxConnector.getConnectionType().isStorage() ? FluxTranslate.ENERGY.t() : FluxTranslate.BUFFER.t()) +
                ": " + EnumChatFormatting.BLUE + FluxUtils.format(fluxConnector.getTransferBuffer(), FluxUtils.TypeNumberFormat.COMMAS,
                network.getSetting(NetworkSettings.NETWORK_ENERGY), false), x, y + 10, 0xffffff);

        renderItemStack(fluxConnector.getDisplayStack(), x - 20, y + 1);

        GlStateManager.popMatrix();
    }


    protected List<String> getFluxInfo(IFluxConnector flux) {
        List<String> list = Lists.newArrayList();
        list.add(EnumChatFormatting.BOLD + flux.getCustomName());
        NBTTagCompound tag = NBTUtils.getSubCompound(flux.getDisplayStack(), FluxUtils.FLUX_DATA);
        if(flux.isChunkLoaded()) {
            if(flux.isForcedLoading()) {
                list.add(EnumChatFormatting.AQUA + FluxTranslate.FORCED_LOADING.t());
            }
            list.add(FluxUtils.getTransferInfo(flux.getConnectionType(), network.getSetting(NetworkSettings.NETWORK_ENERGY), flux.getTransferChange()));
            if(flux.getConnectionType() == ConnectionType.STORAGE) {
                list.add(FluxTranslate.ENERGY_STORED.t() + ": " + EnumChatFormatting.BLUE + NumberFormat.getInstance().format(flux.getTransferBuffer()) + "RF");
            } else {
                list.add(FluxTranslate.INTERNAL_BUFFER.t() + ": " + EnumChatFormatting.BLUE + NumberFormat.getInstance().format(flux.getTransferBuffer()) + "RF");
            }
        } else {
            list.add(EnumChatFormatting.RED + FluxTranslate.CHUNK_UNLOADED.t());
            if(tag != null) {
                if (tag.hasKey("energy")) {
                    list.add(FluxTranslate.ENERGY_STORED.t() + ": " + EnumChatFormatting.BLUE + NumberFormat.getInstance().format(tag.getLong("energy")) + "RF");
                } else {
                    list.add(FluxTranslate.INTERNAL_BUFFER.t() + ": " + EnumChatFormatting.BLUE + NumberFormat.getInstance().format(tag.getLong("buffer")) + "RF");
                }
            }
        }

        list.add(FluxTranslate.TRANSFER_LIMIT.t() + ": " + EnumChatFormatting.GREEN + (flux.getDisableLimit() ? FluxTranslate.UNLIMITED.t() : flux.getLogicLimit()));
        list.add(FluxTranslate.PRIORITY.t() + ": " + EnumChatFormatting.GREEN + (flux.getSurgeMode() ? FluxTranslate.SURGE.t() : flux.getLogicPriority()));
        list.add(EnumChatFormatting.ITALIC + flux.getCoords().getStringInfo());
        return list;
    }

    public void onSuperAdminChanged(){}

    public void setConnectedNetwork(int networkID, String password){
        if(connector instanceof IFluxConnector){
            Coord4D coords = ((IFluxConnector) connector).getCoords();
            PacketHandler.network.sendToServer(new PacketTile.TileMessage(PacketTileType.SET_NETWORK, PacketTileHandler.getSetNetworkPacket(networkID, password), coords.getX(), coords.getY(), coords.getZ(), coords.getDimension()));
        }
        if(connector instanceof ItemAdminConfigurator.AdminConnector){
            FluxNetworks.proxy.admin_viewing_network_id = networkID;
            FluxNetworks.proxy.admin_viewing_network = FluxNetworkCache.instance.getClientNetwork(networkID);
        }
        if(connector instanceof ItemConfigurator.NetworkConnector){
            PacketHandler.network.sendToServer(new PacketSetConfiguratorNetwork.SetConfiguratorNetworkMessage(networkID, password));
        }
    }
}

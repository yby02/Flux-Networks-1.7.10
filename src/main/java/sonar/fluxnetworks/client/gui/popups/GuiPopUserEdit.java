package sonar.fluxnetworks.client.gui.popups;

import sonar.fluxnetworks.client.gui.basic.GlStateManager;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.api.network.INetworkConnector;
import sonar.fluxnetworks.client.gui.button.NormalButton;
import sonar.fluxnetworks.client.gui.tab.GuiTabMembers;
import sonar.fluxnetworks.common.handler.PacketHandler;
import sonar.fluxnetworks.common.network.PacketGeneral;
import sonar.fluxnetworks.common.network.PacketGeneralHandler;
import sonar.fluxnetworks.common.network.PacketGeneralType;
import org.lwjgl.opengl.GL11;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;

import java.io.IOException;

public class GuiPopUserEdit extends GuiPopCore<GuiTabMembers> {

    public NormalButton transferOwnership;
    public int transferOwnershipCount;

    public GuiPopUserEdit(GuiTabMembers host, EntityPlayer player, INetworkConnector connector) {
        super(host, player, connector);
    }

    @Override
    public void initGui() {
        super.initGui();
        popButtons.clear();
        boolean editPermission = host.accessPermission.canEdit();
        boolean ownerPermission = host.accessPermission.canDelete();
        AccessLevel targetAccess = host.selectedPlayer.getAccessPermission();
        if(targetAccess != AccessLevel.OWNER && editPermission) {
            // Always show every action and just disable the ones that are not allowed for the
            // current state. The old popup only showed the next single step, so after adding a
            // user the "set admin" button was invisible until the popup was reopened.
            int i = 0;
            String text;
            int length;

            // type 0 adds a stranger, type 2 turns an existing admin back into a user
            text = FluxTranslate.SET_USER.t();
            length = Math.max(64, fontRendererObj.getStringWidth(text) + 4);
            NormalButton setUser = new NormalButton(text, 88 - length / 2, 76 + 16 * i++, length, 12,
                    targetAccess == AccessLevel.ADMIN ? 2 : 0);
            setUser.clickable = targetAccess == AccessLevel.NONE || targetAccess == AccessLevel.SUPER_ADMIN
                    || (targetAccess == AccessLevel.ADMIN && ownerPermission);
            popButtons.add(setUser);

            text = FluxTranslate.SET_ADMIN.t();
            length = Math.max(64, fontRendererObj.getStringWidth(text) + 4);
            NormalButton setAdmin = new NormalButton(text, 88 - length / 2, 76 + 16 * i++, length, 12, 1);
            setAdmin.clickable = targetAccess == AccessLevel.USER && ownerPermission;
            popButtons.add(setAdmin);

            text = FluxTranslate.CANCEL_MEMBERSHIP.t();
            length = Math.max(64, fontRendererObj.getStringWidth(text) + 4);
            NormalButton cancel = new NormalButton(text, 88 - length / 2, 76 + 16 * i++, length, 12, 3).setTextColor(0xffff5555);
            cancel.clickable = targetAccess == AccessLevel.USER || (targetAccess == AccessLevel.ADMIN && ownerPermission);
            popButtons.add(cancel);

            text = FluxTranslate.TRANSFER_OWNERSHIP.t();
            length = Math.max(64, fontRendererObj.getStringWidth(text) + 4);
            transferOwnership = new NormalButton(text, 88 - length / 2, 76 + 16 * i, length, 12, 4).setUnclickable().setTextColor(0xffaa00aa);
            popButtons.add(transferOwnership);
        }
    }
    @Override
    public void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawRectWithBackground(20, 34, 100, 138, 0xccffffff, 0x80000000);
        super.drawGuiContainerForegroundLayer(mouseX, mouseY);
        drawCenteredString(fontRendererObj, EnumChatFormatting.RED + FluxNetworks.proxy.getFeedback(false).getInfo(), 88, 162, 0xffffff);
        drawCenteredString(fontRendererObj, EnumChatFormatting.AQUA + host.selectedPlayer.getCachedName(), 88, 38, 0xffffff);
        drawCenteredString(fontRendererObj, host.selectedPlayer.getAccessPermission().getName(), 88, 48, 0xffffff);
        String text = host.selectedPlayer.getPlayerUUID().toString();
        GlStateManager.scale(0.625, 0.625, 0.625);
        drawCenteredString(fontRendererObj, "UUID: " + text.substring(0, 16), (int) (88 * 1.6), (int) (60 * 1.6), 0xffffff);
        drawCenteredString(fontRendererObj, text.substring(16), (int) (88 * 1.6), (int) (66 * 1.6), 0xffffff);
        GlStateManager.scale(1.6, 1.6, 1.6);
    }



    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if(mouseButton != 0) {
            return;
        }
        for(NormalButton button : popButtons) {
            if(button.clickable && button.isMouseHovered(mc, mouseX - guiLeft, mouseY - guiTop)) {
                PacketHandler.network.sendToServer(new PacketGeneral.GeneralMessage(PacketGeneralType.CHANGE_PERMISSION, PacketGeneralHandler.getChangePermissionPacket(host.network.getNetworkID(), host.selectedPlayer.getPlayerUUID(), button.id)));
                // Close the popup so a second click cannot send the same change again before the
                // server has updated the member list (the old duplicate-member bug).
                host.closePopUp();
                return;
            }
        }
    }



    @Override
    public void keyTyped(char typedChar, int keyCode) {
        super.keyTyped(typedChar, keyCode);
        if(transferOwnership != null) {
            if (keyCode == 42) {
                transferOwnershipCount++;
                if (transferOwnershipCount > 1 && host.accessPermission.canDelete()
                        && host.selectedPlayer.getAccessPermission() != AccessLevel.NONE) {
                    transferOwnership.clickable = true;
                }
            } else {
                transferOwnershipCount = 0;
                transferOwnership.clickable = false;
            }
        }
    }
}

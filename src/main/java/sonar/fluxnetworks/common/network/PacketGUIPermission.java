package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.client.gui.basic.GuiFluxCore;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.common.handler.PacketHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.player.EntityPlayer;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

import java.util.UUID;

public class PacketGUIPermission implements IMessageHandler<PacketGUIPermission.GUIPermissionMessage, IMessage> {

    @Override
    public IMessage onMessage(GUIPermissionMessage message, MessageContext ctx) {
        if (message.playerUUID != null) {
            FluxNetworkCache.instance.clientPlayerUUID = message.playerUUID;
        }
        EntityPlayer player = PacketHandler.getPlayer(ctx);
        if(player != null) {
            Gui gui = Minecraft.getMinecraft().currentScreen;
            if (gui instanceof GuiFluxCore) {
                GuiFluxCore guiFluxCore = (GuiFluxCore) gui;
                guiFluxCore.accessPermission = message.accessPermission;
                if (message.playerUUID != null) {
                    guiFluxCore.selfUUID = message.playerUUID;
                }
                guiFluxCore.onSuperAdminChanged();
            }
        }
        return null;
    }

    public static class GUIPermissionMessage implements IMessage {

        public AccessLevel accessPermission;
        /** Server-side UUID of the requesting player; null when talking to an older server. */
        public UUID playerUUID;

        public GUIPermissionMessage() {
        }

        public GUIPermissionMessage(AccessLevel permission) {
            this.accessPermission = permission;
        }

        public GUIPermissionMessage(AccessLevel permission, UUID playerUUID) {
            this.accessPermission = permission;
            this.playerUUID = playerUUID;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            accessPermission = AccessLevel.values()[buf.readInt()];
            // Optional extra data so this still works with servers from before the change.
            playerUUID = buf.readableBytes() >= 16 ? new UUID(buf.readLong(), buf.readLong()) : null;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(accessPermission.ordinal());
            if (playerUUID != null) {
                buf.writeLong(playerUUID.getMostSignificantBits());
                buf.writeLong(playerUUID.getLeastSignificantBits());
            }
        }
    }
}

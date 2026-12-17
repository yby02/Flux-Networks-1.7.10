package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

import java.util.UUID;

public class PacketPermissionRequest implements IMessageHandler<PacketPermissionRequest.PermissionRequestMessage, IMessage> {

    @SuppressWarnings("ConstantConditions")
    @Override
    public IMessage onMessage(PermissionRequestMessage message, MessageContext ctx) {
        IFluxNetwork network = FluxNetworkCache.instance.getNetwork(message.networkID);
        // Use the player that actually sent the packet. On dedicated servers the client-side
        // UUID can differ from the server-side one (offline mode, UUID forwarding), and trusting
        // the UUID written by the client made the owner's GUI access level NONE.
        EntityPlayer player = FluxNetworks.proxy.getPlayer(ctx);
        UUID self = player == null ? null : EntityPlayer.func_146094_a(player.getGameProfile());
        AccessLevel access = (network.isInvalid() || player == null) ? AccessLevel.NONE : network.getMemberPermission(player);
        return new PacketGUIPermission.GUIPermissionMessage(access, self);
    }

    public static class PermissionRequestMessage implements IMessage {

        public int networkID;
        /** Kept for packet compatibility; the server ignores it and uses the sender instead. */
        public UUID uuid;

        public PermissionRequestMessage() {
        }

        public PermissionRequestMessage(int networkID, UUID uuid) {
            this.networkID = networkID;
            this.uuid = uuid;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            networkID = buf.readInt();
            uuid = new UUID(buf.readLong(), buf.readLong());
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(networkID);
            buf.writeLong(uuid.getMostSignificantBits());
            buf.writeLong(uuid.getLeastSignificantBits());
        }
    }
}

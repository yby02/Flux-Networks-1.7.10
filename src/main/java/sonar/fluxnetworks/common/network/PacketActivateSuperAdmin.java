package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.common.capabilities.DefaultSuperAdmin;
import sonar.fluxnetworks.api.network.ISuperAdmin;
import sonar.fluxnetworks.common.capabilities.DefaultSuperAdmin;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class PacketActivateSuperAdmin implements IMessageHandler<PacketActivateSuperAdmin.ActivateSuperAdminMessage, IMessage> {

    @SuppressWarnings("ConstantConditions")
    @Override
    public IMessage onMessage(ActivateSuperAdminMessage message, MessageContext ctx) {
        EntityPlayer player = FluxNetworks.proxy.getPlayer(ctx);

        ISuperAdmin iSuperAdmin = DefaultSuperAdmin.get(player);
        if(iSuperAdmin != null){
            if(iSuperAdmin.getPermission() || DefaultSuperAdmin.canActivateSuperAdmin(player)){
                iSuperAdmin.changePermission();
                return new PacketSuperAdmin.SuperAdminMessage(iSuperAdmin.getPermission());
            }
        }
        return null;
    }

    public static class ActivateSuperAdminMessage implements IMessage {

        public ActivateSuperAdminMessage() {}
        @Override
        public void fromBytes(ByteBuf buf) {}

        @Override
        public void toBytes(ByteBuf buf) {}
    }
}

package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.api.tiles.ITileByteBuf;
import sonar.fluxnetworks.common.handler.PacketHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class PacketByteBuf implements IMessageHandler<PacketByteBuf.ByteBufMessage, IMessage> {

    @Override
    public IMessage onMessage(ByteBufMessage message, MessageContext ctx) {
        EntityPlayer player = PacketHandler.getPlayer(ctx);

        if(player != null) {
            TileEntity te = player.getEntityWorld().getTileEntity(message.x, message.y, message.z);
            if (te instanceof ITileByteBuf) {
                ITileByteBuf tile = (ITileByteBuf) te;
                PacketHandler.handlePacket(() -> {
                    tile.readPacket(message.buf, message.id);
                    message.buf.release();
                }, ctx.netHandler);
            }
        }
        return null;
    }

    public static class ByteBufMessage implements IMessage {

        public ITileByteBuf tile;
        public int x, y, z;
        public int id;
        public ByteBuf buf;

        public ByteBufMessage() {}

        public ByteBufMessage(ITileByteBuf tile, int x, int y, int z, int id) {
            this.tile = tile;
            this.x = x;
            this.y = y;
            this.z = z;
            this.id = id;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            x = buf.readInt();
            y = buf.readInt();
            z = buf.readInt();
            id = buf.readInt();
            this.buf = buf.retain();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(x);
            buf.writeInt(y);
            buf.writeInt(z);
            buf.writeInt(id);
            tile.writePacket(buf, id);
        }
    }
}

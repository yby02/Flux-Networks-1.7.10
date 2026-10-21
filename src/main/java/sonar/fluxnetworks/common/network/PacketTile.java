package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.common.handler.PacketHandler;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class PacketTile implements IMessageHandler<PacketTile.TileMessage, IMessage> {

    @Override
    public IMessage onMessage(TileMessage message, MessageContext ctx) {
        EntityPlayer player = PacketHandler.getPlayer(ctx);
        if(player != null) {
            World world = player.getEntityWorld();
            if(world.provider.dimensionId != message.dimension) {
                MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
                world = server.worldServerForDimension(message.dimension);
            }
            TileEntity tile = world == null ? null : world.getTileEntity(message.x, message.y, message.z);
            if(tile instanceof TileFluxCore) {
                TileFluxCore flux = (TileFluxCore) tile;
                PacketHandler.handlePacket(() -> {
                    IMessage returned = message.handler.handler.handlePacket(flux, player, message.tag);
                    if(returned != null && player instanceof EntityPlayerMP) {
                        PacketHandler.network.sendTo(returned, (EntityPlayerMP) player);
                    }
                }, ctx.netHandler);
            }
        }
        return null;
    }

    public static class TileMessage implements IMessage {

        public PacketTileType handler;
        public NBTTagCompound tag;
        public int x, y, z;
        public int dimension;

        public TileMessage() {}

        public TileMessage(PacketTileType handler, NBTTagCompound tag, int x, int y, int z, int dimension) {
            this.handler = handler;
            this.tag = tag;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dimension = dimension;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            x = buf.readInt();
            y = buf.readInt();
            z = buf.readInt();
            dimension = buf.readInt();
            handler = PacketTileType.values()[buf.readInt()];
            tag = ByteBufUtils.readTag(buf);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(x);
            buf.writeInt(y);
            buf.writeInt(z);
            buf.writeInt(dimension);
            buf.writeInt(handler.ordinal());
            ByteBufUtils.writeTag(buf, tag);
        }
    }
}

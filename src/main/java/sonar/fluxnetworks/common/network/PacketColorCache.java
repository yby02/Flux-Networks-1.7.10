package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.FluxNetworks;
import io.netty.buffer.ByteBuf;
import org.apache.commons.lang3.tuple.Pair;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

import java.util.HashMap;
import java.util.Map;

public class PacketColorCache implements IMessageHandler<PacketColorCache.ColorCacheMessage, IMessage> {

    @Override
    public IMessage onMessage(ColorCacheMessage message, MessageContext ctx) {
        FluxNetworks.proxy.receiveColorCache(message.cache);
        return null;
    }

    public static class ColorCacheMessage implements IMessage {

        public Map<Integer, Pair<Integer, String>> cache;

        public ColorCacheMessage() {
        }

        public ColorCacheMessage(Map<Integer, Pair<Integer, String>> cache) {
            this.cache = cache;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            cache = new HashMap<>();
            int size = buf.readInt();
            for (int i = 0; i < size; i++) {
                int id = buf.readInt();
                int colour = buf.readInt();
                String name = ByteBufUtils.readUTF8String(buf);
                cache.put(id, Pair.of(colour, name));
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(cache.size());
            cache.forEach((ID,DETAILS)->{
                buf.writeInt(ID);
                buf.writeInt(DETAILS.getLeft());
                ByteBufUtils.writeUTF8String(buf, DETAILS.getRight());
            });
        }
    }
}

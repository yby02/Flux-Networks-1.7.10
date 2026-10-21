package sonar.fluxnetworks.common.data;

import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.FluxNetworks;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeChunkManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FluxChunkManager {

    public static final Map<Integer, ForgeChunkManager.Ticket> worldTickets = new HashMap<>();

    public static void clear() {
        worldTickets.clear();
    }

    public static boolean forceChunk(World world, ChunkCoordIntPair chunk) {
        if(FluxNetworkData.get().loadedChunks.computeIfAbsent(world.provider.dimensionId, l -> new ArrayList<>()).contains(chunk)) {
            return false;
        }
        ForgeChunkManager.Ticket ticket = worldTickets.computeIfAbsent(world.provider.dimensionId, t -> ForgeChunkManager.requestTicket(FluxNetworks.instance, world, ForgeChunkManager.Type.NORMAL));
        ForgeChunkManager.forceChunk(ticket, chunk);
        FluxNetworkData.get().loadedChunks.get(world.provider.dimensionId).add(chunk);
        return true;
    }

    public static void releaseChunk(World world, ChunkCoordIntPair chunk) {
        ForgeChunkManager.Ticket ticket = worldTickets.get(world.provider.dimensionId);
        if(ticket == null) {
            return;
        }
        long count = FluxNetworkData.get().loadedChunks.getOrDefault(world.provider.dimensionId, new ArrayList<>()).stream().filter(chunkPos -> chunkPos.equals(chunk)).count();
        if(count > 0) {
            FluxNetworkData.get().loadedChunks.get(world.provider.dimensionId).remove(chunk);
            if(count <= 1)
                ForgeChunkManager.unforceChunk(ticket, chunk);
        }
        if(ticket.getChunkList().isEmpty()) {
            worldTickets.remove(ticket.world.provider.dimensionId);
            ForgeChunkManager.releaseTicket(ticket);
        }
    }

    public static void callback(List<ForgeChunkManager.Ticket> tickets, World world) {
        int dim = world.provider.dimensionId;
        ForgeChunkManager.Ticket ticket = tickets.get(0); // Every world has only one ticket
        worldTickets.putIfAbsent(dim, ticket); // Unnecessary
        if(FluxConfig.enableChunkLoading) {
            for (ChunkCoordIntPair pos : FluxNetworkData.get().loadedChunks.getOrDefault(dim, new ArrayList<>())) {
                ForgeChunkManager.forceChunk(ticket, pos);
            }
        }
    }
}

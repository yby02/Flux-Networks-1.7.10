package sonar.fluxnetworks.dev;

import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.oredict.OreDictionary;
import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.gui.EnumFeedbackInfo;
import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.network.NetworkMember;
import sonar.fluxnetworks.api.network.NetworkSettings;
import sonar.fluxnetworks.api.network.SecurityType;
import sonar.fluxnetworks.api.utils.EnergyType;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.common.connection.FluxNetworkServer;
import sonar.fluxnetworks.common.connection.NetworkStatistics;
import sonar.fluxnetworks.common.core.EntityFireItem;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.data.FluxNetworkData;
import sonar.fluxnetworks.common.item.ItemFluxConnector;
import sonar.fluxnetworks.common.network.PacketFeedback;
import sonar.fluxnetworks.common.network.PacketGeneralHandler;
import sonar.fluxnetworks.common.network.PacketTileHandler;
import sonar.fluxnetworks.common.registry.RegistryBlocks;
import sonar.fluxnetworks.common.registry.RegistryItems;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.LongConsumer;

/**
 * Dev only server self test. Builds small setups next to the spawn (spawn chunks stay loaded), drives them for a
 * number of ticks and checks the numbers: RF transfer, transfer limits, priorities and surge mode, storages,
 * IC2 EU in and out, GUI operation handlers, dismantling with data, the configurator, recipes, chunk loading and
 * persistence across a restart. GUI operations are called through the same handlers the packets use.
 * The driver runs at the end of the server tick, after the flux networks have done their transfer cycle.
 */
public final class DevSelfTest {

    public static final String[] PHASES = {"rf", "priority", "storage", "ic2", "gt", "oc", "ops", "items", "recipes", "chunk", "persist", "persist-check"};
    /** phases run by "all" (persist-check needs a restart in between) */
    private static final String[] ALL = {"rf", "priority", "storage", "ic2", "gt", "oc", "ops", "items", "recipes", "chunk"};

    private static final GameProfile OWNER = new GameProfile(UUID.nameUUIDFromBytes("FluxTester".getBytes(StandardCharsets.UTF_8)), "FluxTester");
    private static final GameProfile STRANGER = new GameProfile(UUID.nameUUIDFromBytes("FluxStranger".getBytes(StandardCharsets.UTF_8)), "FluxStranger");
    private static final String PERSIST_FILE = "flux-test-persist.txt";

    public static final Ticker TICKER = new Ticker();
    private static DevSelfTest current;

    private final MinecraftServer server = MinecraftServer.getServer();
    private final WorldServer world = server.worldServerForDimension(0);
    private final FakePlayer owner = FakePlayerFactory.get(world, OWNER);
    private final FakePlayer stranger = FakePlayerFactory.get(world, STRANGER);
    private final boolean exit;
    private final List<String> report = new ArrayList<>();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private boolean failed;
    private int bx, by, bz;
    private String phase = "";

    private static final class Step {
        final Runnable action;
        final int delayAfter;

        Step(Runnable action, int delayAfter) {
            this.action = action;
            this.delayAfter = delayAfter;
        }
    }

    public static final class Ticker {
        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END && current != null) {
                current.tick();
            }
        }
    }

    private DevSelfTest(boolean exit) {
        this.exit = exit;
        ChunkCoordinates spawn = world.getSpawnPoint();
        bx = (spawn.posX >> 4 << 4) + 1;
        by = 40;
        bz = (spawn.posZ >> 4 << 4) + 1;
    }

    /**
     * @return an error message, or null when the test was started
     */
    public static String start(String phaseArg, boolean exit) {
        if (current != null) {
            return "a self test is already running";
        }
        List<String> phases = phaseArg.equals("all") ? Arrays.asList(ALL) : Arrays.asList(phaseArg.split(","));
        for (String p : phases) {
            if (!Arrays.asList(PHASES).contains(p)) {
                return "unknown phase " + p;
            }
        }
        DevSelfTest test = new DevSelfTest(exit);
        test.then(0, () -> test.cleanupNetworks(phases.contains("persist-check")));
        int area = 0;
        for (String p : phases) {
            test.schedulePhase(p, area++);
        }
        current = test;
        return null;
    }

    //// DRIVER \\\\

    private void then(int delayAfter, Runnable action) {
        steps.add(new Step(action, delayAfter));
    }

    private void tick() {
        // a 1.7.10 server without players stops ticking tile entities after 1200 idle ticks
        world.resetUpdateEntityTick();
        if (wait > 0) {
            wait--;
            return;
        }
        Step step = steps.poll();
        if (step == null) {
            finish();
            return;
        }
        try {
            step.action.run();
        } catch (Throwable t) {
            FluxNetworks.logger.error("Self test step failed", t);
            check(phase + ".exception", false, t.toString());
        }
        // the next step runs delayAfter ticks after this one (0 = on the next tick)
        wait = Math.max(0, step.delayAfter - 1);
    }

    private void check(String name, boolean ok, String detail) {
        String line = "SELFTEST " + name + " " + (ok ? "PASS" : "FAIL") + " " + detail;
        report.add(line);
        FluxNetworks.logger.info(line);
        if (!ok) {
            failed = true;
        }
    }

    private void finish() {
        current = null;
        report.add("SELFTEST result " + (failed ? "FAIL" : "PASS"));
        FluxNetworks.logger.info(report.get(report.size() - 1));
        try {
            Files.write(server.getFile("flux-test-report.txt").toPath(), report, StandardCharsets.UTF_8);
        } catch (IOException e) {
            FluxNetworks.logger.error("Could not write the self test report", e);
        }
        if (exit) {
            server.initiateShutdown();
        }
    }

    //// HELPERS \\\\

    private void clearArea(int area) {
        int z0 = bz + area * 8;
        for (int x = bx - 1; x < bx + 14; x++) {
            for (int y = by - 3; y < by + 3; y++) {
                for (int z = z0 - 1; z < z0 + 7; z++) {
                    world.setBlockToAir(x, y, z);
                }
            }
        }
        // dropped items of earlier runs
        for (Object o : world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(bx - 2, by - 4, z0 - 2, bx + 15, by + 4, z0 + 8))) {
            ((EntityItem) o).setDead();
        }
    }

    private int z(int area, int dz) {
        return bz + area * 8 + dz;
    }

    private <T extends TileEntity> T place(Block block, int meta, int x, int y, int z) {
        world.setBlock(x, y, z, block, meta, 3);
        @SuppressWarnings("unchecked")
        T tile = (T) world.getTileEntity(x, y, z);
        return tile;
    }

    private TileDevRFSource source(int x, int y, int z, int rate) {
        TileDevRFSource tile = place(DevRegistry.devEnergy, 0, x, y, z);
        tile.rate = rate;
        return tile;
    }

    private TileDevRFSink sink(int x, int y, int z, int rate) {
        TileDevRFSink tile = place(DevRegistry.devEnergy, 1, x, y, z);
        tile.rate = rate;
        return tile;
    }

    private static int feedback(IMessage message) {
        return message instanceof PacketFeedback.FeedbackMessage ? ((PacketFeedback.FeedbackMessage) message).info.ordinal() : -1;
    }

    private int createNetwork(EntityPlayer player, String name, SecurityType security, String password) {
        IMessage reply = PacketGeneralHandler.handleCreateNetworkPacket(player, PacketGeneralHandler.getCreateNetworkPacket(name, 0x295e8a, security, EnergyType.RF, password));
        int id = -1;
        for (IFluxNetwork network : FluxNetworkCache.instance.getAllNetworks()) {
            if (network.getNetworkName().equals(name) && network.getNetworkID() > id) {
                id = network.getNetworkID();
            }
        }
        check(phase + ".create." + name.replace(' ', '_'), feedback(reply) == EnumFeedbackInfo.SUCCESS.ordinal() && id != -1, "id " + id);
        return id;
    }

    private void join(TileFluxCore tile, int id) {
        PacketTileHandler.handleSetNetworkPacket(tile, owner, PacketTileHandler.getSetNetworkPacket(id, ""));
    }

    private void deleteNetwork(int id) {
        PacketGeneralHandler.handleDeleteNetworkPacket(owner, PacketGeneralHandler.getDeleteNetworkPacket(id));
    }

    /** deletes networks left over by earlier runs (except the persistence network when it is to be checked) */
    private void cleanupNetworks(boolean keepPersist) {
        phase = "setup";
        List<IFluxNetwork> networks = new ArrayList<>(FluxNetworkCache.instance.getAllNetworks());
        for (IFluxNetwork network : networks) {
            UUID ownerId = network.getSetting(NetworkSettings.NETWORK_OWNER);
            if ((OWNER.getId().equals(ownerId) || STRANGER.getId().equals(ownerId))
                    && !(keepPersist && network.getNetworkName().equals("SelfTest Persist"))) {
                FluxNetworkData.get().removeNetwork(network);
            }
        }
    }

    /** records a counter now and after {@code ticks} ticks, and hands the per-tick rate to {@code result} */
    private void measure(int ticks, java.util.function.LongSupplier counter, LongConsumer result) {
        long[] start = new long[1];
        then(ticks, () -> start[0] = counter.getAsLong());
        then(0, () -> result.accept((counter.getAsLong() - start[0]) / ticks));
    }

    //// PHASES \\\\

    private void schedulePhase(String name, int area) {
        then(0, () -> {
            phase = name;
            // persist-check looks at what the persist phase built before the restart
            if (!name.equals("persist-check")) {
                clearArea(area);
            }
        });
        switch (name) {
            case "rf":
                phaseRF(area);
                break;
            case "priority":
                phasePriority(area);
                break;
            case "storage":
                phaseStorage(area);
                break;
            case "ic2":
                phaseIC2(area);
                break;
            case "gt":
                phaseGT(area);
                break;
            case "oc":
                phaseOC(area);
                break;
            case "ops":
                phaseOps(area);
                break;
            case "items":
                phaseItems(area);
                break;
            case "recipes":
                phaseRecipes(area);
                break;
            case "chunk":
                phaseChunk(area);
                break;
            case "persist":
                phasePersist(area);
                break;
            case "persist-check":
                phasePersistCheck();
                break;
        }
    }

    /** source -> plug ... point -> sink; limits; network statistics; removing the plug */
    private void phaseRF(int area) {
        TileFluxCore[] plug = new TileFluxCore[1], point = new TileFluxCore[1];
        TileDevRFSink[] sink = new TileDevRFSink[1];
        int[] id = new int[1];
        then(0, () -> {
            source(bx, by, z(area, 0), 5000);
            plug[0] = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            point[0] = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0));
            sink[0] = sink(bx + 7, by, z(area, 0), Integer.MAX_VALUE);
            id[0] = createNetwork(owner, "SelfTest RF", SecurityType.PUBLIC, "");
            join(plug[0], id[0]);
            join(point[0], id[0]);
        });
        then(40, () -> {
            check("rf.connected", plug[0].connected && point[0].connected && plug[0].getNetworkID() == id[0], "plug " + plug[0].getNetworkID() + " point " + point[0].getNetworkID());
            // the arm toward the source (west of the plug) and toward the sink (east of the point)
            check("rf.arms", plug[0].connections[4] == 1 && point[0].connections[5] == 1, "plug " + Arrays.toString(plug[0].connections) + " point " + Arrays.toString(point[0].connections));
        });
        measure(20, () -> sink[0].totalReceived, r -> check("rf.transfer", r == 5000, "sink " + r + " RF/t (expected 5000)"));
        then(0, () -> {
            check("rf.change", plug[0].getTransferChange() == 5000 && point[0].getTransferChange() == -5000,
                    "plug " + plug[0].getTransferChange() + " point " + point[0].getTransferChange());
            NetworkStatistics stats = FluxNetworkCache.instance.getNetwork(id[0]).getSetting(NetworkSettings.NETWORK_STATISTICS);
            check("rf.stats", stats.energyInput == 5000 && stats.energyOutput == 5000 && stats.fluxPlugCount == 1 && stats.fluxPointCount == 1,
                    "in " + stats.energyInput + " out " + stats.energyOutput + " plugs " + stats.fluxPlugCount + " points " + stats.fluxPointCount);
            point[0].limit = 1200;
        });
        then(5, () -> {
        });
        measure(20, () -> sink[0].totalReceived, r -> check("rf.limit", r == 1200, "sink " + r + " RF/t with point limit 1200"));
        then(0, () -> {
            point[0].disableLimit = true;
            plug[0].limit = 3000;
        });
        then(5, () -> {
        });
        measure(20, () -> sink[0].totalReceived, r -> check("rf.pluglimit", r == 3000, "sink " + r + " RF/t with plug limit 3000, point unlimited"));
        then(0, () -> world.setBlockToAir(bx + 1, by, z(area, 0)));
        then(5, () -> {
        });
        measure(10, () -> sink[0].totalReceived, r -> check("rf.removed", r == 0, "sink " + r + " RF/t after the plug was broken"));
        then(25, () -> {
            NetworkStatistics stats = FluxNetworkCache.instance.getNetwork(id[0]).getSetting(NetworkSettings.NETWORK_STATISTICS);
            check("rf.removed.count", stats.fluxPlugCount == 0, "plugs " + stats.fluxPlugCount);
            deleteNetwork(id[0]);
        });
        then(2, () -> check("rf.deleted", !point[0].connected && point[0].getNetworkID() == -1, "point network " + point[0].getNetworkID()));
    }

    /** two points with different priorities share a limited supply; then surge mode */
    private void phasePriority(int area) {
        TileFluxCore[] p = new TileFluxCore[2];
        TileDevRFSink[] s = new TileDevRFSink[2];
        int[] id = new int[1];
        then(0, () -> {
            source(bx, by, z(area, 0), 4000);
            TileFluxCore plug = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            p[0] = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0));
            s[0] = sink(bx + 7, by, z(area, 0), 3000);
            p[1] = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 3));
            s[1] = sink(bx + 7, by, z(area, 3), 3000);
            p[0].priority = 10;
            p[1].priority = 0;
            id[0] = createNetwork(owner, "SelfTest Priority", SecurityType.PUBLIC, "");
            join(plug, id[0]);
            join(p[0], id[0]);
            join(p[1], id[0]);
        });
        then(40, () -> {
        });
        long[] r0 = new long[1];
        measure(20, () -> s[0].totalReceived, r -> r0[0] = r);
        then(0, () -> {
        });
        measure(20, () -> s[1].totalReceived, r -> check("priority.order", r0[0] == 3000 && r == 1000, "high " + r0[0] + " low " + r + " (expected 3000 / 1000)"));
        then(0, () -> {
            // the GUI path: surge mode arrives as a tile byte packet that re-sorts the network
            p[1].surgeMode = true;
            p[1].sortNetworkConnections();
        });
        then(5, () -> {
        });
        long[] r1 = new long[1];
        measure(20, () -> s[1].totalReceived, r -> r1[0] = r);
        measure(20, () -> s[0].totalReceived, r -> check("priority.surge", r1[0] == 3000 && r == 1000, "surge " + r1[0] + " other " + r + " (expected 3000 / 1000)"));
        then(0, () -> deleteNetwork(id[0]));
    }

    /** surplus goes into a storage, which supplies the points when the source stops */
    private void phaseStorage(int area) {
        TileDevRFSource[] src = new TileDevRFSource[1];
        TileFluxStorage[] storage = new TileFluxStorage[1];
        TileDevRFSink[] sink = new TileDevRFSink[1];
        int[] id = new int[1];
        then(0, () -> {
            src[0] = source(bx, by, z(area, 0), 3000);
            TileFluxCore plug = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            storage[0] = place(RegistryBlocks.FLUX_STORAGE_1, 0, bx + 4, by, z(area, 3));
            TileFluxCore point = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0));
            sink[0] = sink(bx + 7, by, z(area, 0), 1000);
            id[0] = createNetwork(owner, "SelfTest Storage", SecurityType.PUBLIC, "");
            join(plug, id[0]);
            join(storage[0], id[0]);
            join(point, id[0]);
        });
        then(40, () -> {
        });
        measure(20, () -> sink[0].totalReceived, r -> check("storage.sink", r == 1000, "sink " + r + " RF/t"));
        measure(20, () -> storage[0].getTransferBuffer(), r -> check("storage.charge", r == 2000, "storage +" + r + " RF/t (expected 2000)"));
        then(0, () -> src[0].rate = 0);
        then(5, () -> {
        });
        measure(20, () -> sink[0].totalReceived, r -> check("storage.supply", r == 1000, "sink " + r + " RF/t from the storage"));
        measure(20, () -> storage[0].getTransferBuffer(), r -> check("storage.discharge", r == -1000, "storage " + r + " RF/t (expected -1000)"));
        then(0, () -> {
            NetworkStatistics stats = FluxNetworkCache.instance.getNetwork(id[0]).getSetting(NetworkSettings.NETWORK_STATISTICS);
            check("storage.stats", stats.fluxStorageCount == 1 && stats.totalEnergy > 0, "storages " + stats.fluxStorageCount + " energy " + stats.totalEnergy);
            deleteNetwork(id[0]);
        });
    }

    /** IC2 BatBox -> plug (EU into the network) and point -> BatBox (EU out of the network) */
    private void phaseIC2(int area) {
        if (!Loader.isModLoaded("IC2")) {
            then(0, () -> check("ic2.skipped", true, "IC2 not loaded"));
            return;
        }
        Block electric = GameRegistry.findBlock("IC2", "blockElectric");
        TileEntity[] boxes = new TileEntity[2];
        TileDevRFSink[] sink = new TileDevRFSink[1];
        int[] id = new int[1];
        then(0, () -> {
            boxes[0] = place(electric, 0, bx, by, z(area, 0));
            ((ic2.api.tile.IWrenchable) boxes[0]).setFacing((short) 5); // output toward east, into the plug
            ((ic2.api.tile.IEnergyStorage) boxes[0]).setStored(40000);
            TileFluxCore plug = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            TileFluxCore point = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0));
            sink[0] = sink(bx + 7, by, z(area, 0), Integer.MAX_VALUE);
            TileFluxCore point2 = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 3));
            boxes[1] = place(electric, 0, bx + 7, by, z(area, 3));
            ((ic2.api.tile.IWrenchable) boxes[1]).setFacing((short) 5); // input faces are the other five
            point2.priority = 5;
            id[0] = createNetwork(owner, "SelfTest IC2", SecurityType.PUBLIC, "");
            join(plug, id[0]);
            join(point, id[0]);
            join(point2, id[0]);
        });
        then(60, () -> {
        });
        long[] in = new long[1];
        measure(40, () -> sink[0].totalReceived + ((ic2.api.tile.IEnergyStorage) boxes[1]).getStored() * 4L, r -> in[0] = r);
        then(0, () -> {
            int stored = ((ic2.api.tile.IEnergyStorage) boxes[1]).getStored();
            check("ic2.input", in[0] == 128, "network output " + in[0] + " RF/t from a BatBox (expected 32 EU/t = 128 RF/t)");
            check("ic2.output", stored > 0, "receiving BatBox stored " + stored + " EU");
            deleteNetwork(id[0]);
        });
    }

    /**
     * GregTech 5, the parts that do not need GT tiles to tick: GT EU injected into a plug (the way GT cables and
     * generators do) arrives in the network, and only on a side with a GT tile. GT tiles tick only with a player
     * nearby in the dev environment, so points charging GT machines / cables are covered by the client scenario "gt".
     */
    private void phaseGT(int area) {
        if (!Loader.isModLoaded("gregtech")) {
            then(0, () -> check("gt.skipped", true, "GregTech not loaded"));
            return;
        }
        TileFluxCore[] injected = new TileFluxCore[1];
        TileDevRFSink[] sink = new TileDevRFSink[1];
        int[] id = new int[1];
        int[] cable = new int[1];
        then(0, () -> {
            cable[0] = DevGTSupport.findMetaTile("cable.tin.01");
            check("gt.metatiles", cable[0] > 0, "tin cable " + cable[0]);
            id[0] = createNetwork(owner, "SelfTest GT", SecurityType.PUBLIC, "");
            injected[0] = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            join(injected[0], id[0]);
            join(place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0)), id[0]);
            sink[0] = sink(bx + 7, by, z(area, 0), Integer.MAX_VALUE);
        });
        then(10, () -> {
            long none = DevGTSupport.inject(injected[0], net.minecraftforge.common.util.ForgeDirection.WEST, 32, 2);
            check("gt.inject.nosource", none == 0, "accepted " + none + " A without a GT tile on that side");
            DevGTSupport.place(world, owner, cable[0], bx, by, z(area, 0));
        });
        long[] accepted = new long[1];
        long[] start = new long[1];
        then(5, () -> start[0] = sink[0].totalReceived);
        for (int i = 0; i < 20; i++) {
            then(1, () -> accepted[0] += DevGTSupport.inject(injected[0], net.minecraftforge.common.util.ForgeDirection.WEST, 32, 2));
        }
        then(5, () -> {
            long received = sink[0].totalReceived - start[0];
            check("gt.inject", accepted[0] == 40 && received == 40 * 128, "plug accepted " + accepted[0] + " A at 32 V over 20 ticks, RF sink received "
                    + received + " RF (expected 40 A and 5120 RF)");
            deleteNetwork(id[0]);
        });
    }

    /**
     * OpenComputers: the sided driver accepts flux devices and the component answers the four methods
     * (getNetworkInfo / getCountInfo / getEnergyInfo / getFluxInfo) with the live values.
     */
    private void phaseOC(int area) {
        if (!Loader.isModLoaded("OpenComputers")) {
            then(0, () -> check("oc.skipped", true, "OpenComputers not loaded"));
            return;
        }
        int[] id = new int[1];
        TileFluxCore[] plug = new TileFluxCore[1];
        TileFluxStorage[] storage = new TileFluxStorage[1];
        then(0, () -> {
            source(bx, by, z(area, 0), 3000);
            plug[0] = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            plug[0].customName = "OC Plug";
            plug[0].priority = 4;
            storage[0] = place(RegistryBlocks.FLUX_STORAGE_1, 0, bx + 4, by, z(area, 0));
            id[0] = createNetwork(owner, "SelfTest OC", SecurityType.PUBLIC, "");
            join(plug[0], id[0]);
            join(storage[0], id[0]);
        });
        // the delay of a step comes after its action: wait first, then check
        then(60, () -> {
        });
        then(0, () -> check("oc.methods", DevOCSupport.check(world, plug[0], storage[0], "SelfTest OC", report), "see the INFO oc lines"));
        then(0, () -> deleteNetwork(id[0]));
    }




    /** GUI operations through their packet handlers */
    private void phaseOps(int area) {
        int[] id = new int[1];
        TileFluxCore[] plug = new TileFluxCore[1];
        then(0, () -> {
            IMessage bad = PacketGeneralHandler.handleCreateNetworkPacket(owner, PacketGeneralHandler.getCreateNetworkPacket("Bad", 0, SecurityType.PUBLIC, EnergyType.RF, "a b"));
            check("ops.password.illegal", feedback(bad) == EnumFeedbackInfo.ILLEGAL_PASSWORD.ordinal(), "feedback " + feedback(bad));
            id[0] = createNetwork(owner, "SelfTest Ops", SecurityType.ENCRYPTED, "secret1");
            plug[0] = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            join(plug[0], id[0]);
            IFluxNetwork network = FluxNetworkCache.instance.getNetwork(id[0]);
            check("ops.owner", network.getMemberPermission(owner) == AccessLevel.OWNER, "owner access " + network.getMemberPermission(owner));
            check("ops.stranger", network.getMemberPermission(stranger) == AccessLevel.NONE, "stranger access " + network.getMemberPermission(stranger));
            IMessage edit = PacketGeneralHandler.handleNetworkEditPacket(stranger, PacketGeneralHandler.getNetworkEditPacket(id[0], "Hacked", 0xff0000, SecurityType.PUBLIC, EnergyType.RF, ""));
            check("ops.edit.denied", feedback(edit) == EnumFeedbackInfo.NO_ADMIN.ordinal(), "feedback " + feedback(edit));
        });
        then(5, () -> {
            IMessage edit = PacketGeneralHandler.handleNetworkEditPacket(owner, PacketGeneralHandler.getNetworkEditPacket(id[0], "SelfTest Ops 2", 0x609732, SecurityType.ENCRYPTED, EnergyType.EU, "secret1"));
            IFluxNetwork network = FluxNetworkCache.instance.getNetwork(id[0]);
            check("ops.edit", feedback(edit) == EnumFeedbackInfo.SUCCESS_2.ordinal() && network.getNetworkName().equals("SelfTest Ops 2")
                    && network.getSetting(NetworkSettings.NETWORK_ENERGY) == EnergyType.EU, "name " + network.getNetworkName());
            check("ops.edit.color", plug[0].color == 0x609732, "tile colour " + Integer.toHexString(plug[0].color));
            TileFluxCore other = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0));
            IMessage noPass = PacketTileHandler.handleSetNetworkPacket(other, stranger, PacketTileHandler.getSetNetworkPacket(id[0], ""));
            IMessage wrong = PacketTileHandler.handleSetNetworkPacket(other, stranger, PacketTileHandler.getSetNetworkPacket(id[0], "nope"));
            IMessage right = PacketTileHandler.handleSetNetworkPacket(other, stranger, PacketTileHandler.getSetNetworkPacket(id[0], "secret1"));
            check("ops.join.password", feedback(noPass) == EnumFeedbackInfo.PASSWORD_REQUIRE.ordinal() && feedback(wrong) == EnumFeedbackInfo.REJECT.ordinal()
                    && feedback(right) == EnumFeedbackInfo.SUCCESS.ordinal(), "feedback " + feedback(noPass) + "/" + feedback(wrong) + "/" + feedback(right));
            // network members: a user can be promoted to admin, members do not need the password
            IFluxNetwork memberNetwork = FluxNetworkCache.instance.getNetwork(id[0]);
            List<NetworkMember> memberList = memberNetwork.getSetting(NetworkSettings.NETWORK_PLAYERS);
            UUID strangerUUID = EntityPlayer.func_146094_a(stranger.getGameProfile());
            memberList.add(NetworkMember.createNetworkMember(stranger, AccessLevel.USER));
            EnumFeedbackInfo promoted = PacketGeneralHandler.changePermission(memberNetwork, owner, strangerUUID, 1);
            check("ops.member.admin", promoted == EnumFeedbackInfo.SUCCESS
                    && memberNetwork.getMemberPermission(stranger) == AccessLevel.ADMIN, "feedback " + promoted);
            EnumFeedbackInfo repeated = PacketGeneralHandler.changePermission(memberNetwork, owner, strangerUUID, 0);
            int strangerEntries = 0;
            for (NetworkMember m : memberList) {
                if (m.getPlayerUUID().equals(strangerUUID)) {
                    strangerEntries++;
                }
            }
            check("ops.member.duplicate", repeated == EnumFeedbackInfo.SUCCESS && strangerEntries == 1
                    && memberNetwork.getMemberPermission(stranger) == AccessLevel.ADMIN, "entries " + strangerEntries);
            EnumFeedbackInfo stolen = PacketGeneralHandler.changePermission(memberNetwork, stranger,
                    EntityPlayer.func_146094_a(owner.getGameProfile()), 4);
            check("ops.member.transfer.denied", stolen == EnumFeedbackInfo.NO_OWNER
                    && memberNetwork.getMemberPermission(owner) == AccessLevel.OWNER, "feedback " + stolen);
            TileFluxCore memberPoint = place(RegistryBlocks.FLUX_POINT, 0, bx + 8, by, z(area, 0));
            IMessage memberJoin = PacketTileHandler.handleSetNetworkPacket(memberPoint, stranger, PacketTileHandler.getSetNetworkPacket(id[0], ""));
            check("ops.member.no.password", feedback(memberJoin) == EnumFeedbackInfo.SUCCESS.ordinal(), "feedback " + feedback(memberJoin));
            // duplicate UUIDs in old saves are merged and must never break the permission lookup
            NBTTagList duplicateList = new NBTTagList();
            duplicateList.appendTag(NetworkMember.createNetworkMember(stranger, AccessLevel.USER).writeNetworkNBT(new NBTTagCompound()));
            duplicateList.appendTag(NetworkMember.createNetworkMember(stranger, AccessLevel.ADMIN).writeNetworkNBT(new NBTTagCompound()));
            NBTTagCompound duplicateTag = new NBTTagCompound();
            duplicateTag.setTag(FluxNetworkData.PLAYER_LIST, duplicateList);
            FluxNetworkServer testNetwork = new FluxNetworkServer(9999, "SelfTest Duplicate", SecurityType.ENCRYPTED, 0,
                    new UUID(0, 0), EnergyType.RF, "x");
            FluxNetworkData.readPlayers(testNetwork, duplicateTag);
            check("ops.member.dedupe", testNetwork.getSetting(NetworkSettings.NETWORK_PLAYERS).size() == 1
                    && testNetwork.getMemberPermission(stranger) == AccessLevel.ADMIN,
                    "size " + testNetwork.getSetting(NetworkSettings.NETWORK_PLAYERS).size());
            testNetwork.getSetting(NetworkSettings.NETWORK_PLAYERS).add(NetworkMember.createNetworkMember(stranger, AccessLevel.USER));
            check("ops.member.duplicate.lookup", testNetwork.getMemberPermission(stranger) == AccessLevel.ADMIN,
                    "permission " + testNetwork.getMemberPermission(stranger));
            // one controller per network
            TileFluxCore c1 = place(RegistryBlocks.FLUX_CONTROLLER, 0, bx + 3, by, z(area, 3));
            join(c1, id[0]);
        });
        then(3, () -> {
            TileFluxCore c2 = place(RegistryBlocks.FLUX_CONTROLLER, 0, bx + 5, by, z(area, 3));
            IMessage second = PacketTileHandler.handleSetNetworkPacket(c2, owner, PacketTileHandler.getSetNetworkPacket(id[0], ""));
            check("ops.controller.single", feedback(second) == EnumFeedbackInfo.HAS_CONTROLLER.ordinal(), "feedback " + feedback(second));
            IMessage del = PacketGeneralHandler.handleDeleteNetworkPacket(stranger, PacketGeneralHandler.getDeleteNetworkPacket(id[0]));
            check("ops.delete.denied", feedback(del) == EnumFeedbackInfo.NO_OWNER.ordinal(), "feedback " + feedback(del));
            // network limit per player (3 by default)
            int a = createNetwork(stranger, "SelfTest Limit A", SecurityType.PUBLIC, "");
            int b = createNetwork(stranger, "SelfTest Limit B", SecurityType.PUBLIC, "");
            int c = createNetwork(stranger, "SelfTest Limit C", SecurityType.PUBLIC, "");
            IMessage fourth = PacketGeneralHandler.handleCreateNetworkPacket(stranger, PacketGeneralHandler.getCreateNetworkPacket("SelfTest Limit D", 0, SecurityType.PUBLIC, EnergyType.RF, ""));
            check("ops.limit", FluxConfig.maximumPerPlayer != 3 || feedback(fourth) == EnumFeedbackInfo.NO_SPACE.ordinal(), "feedback " + feedback(fourth));
            for (int n : new int[]{a, b, c}) {
                PacketGeneralHandler.handleDeleteNetworkPacket(stranger, PacketGeneralHandler.getDeleteNetworkPacket(n));
            }
            IMessage ok = PacketGeneralHandler.handleDeleteNetworkPacket(owner, PacketGeneralHandler.getDeleteNetworkPacket(id[0]));
            check("ops.delete", feedback(ok) == EnumFeedbackInfo.SUCCESS.ordinal() && FluxNetworkCache.instance.getNetwork(id[0]).isInvalid(), "feedback " + feedback(ok));
        });
        then(2, () -> check("ops.delete.disconnect", !plug[0].connected && plug[0].getNetworkID() == -1, "plug network " + plug[0].getNetworkID()));
    }

    /** dismantling keeps the settings on the item; the configurator copies and pastes settings */
    private void phaseItems(int area) {
        int[] id = new int[1];
        TileFluxCore[] a = new TileFluxCore[1];
        then(0, () -> {
            id[0] = createNetwork(owner, "SelfTest Items", SecurityType.PUBLIC, "");
            a[0] = place(RegistryBlocks.FLUX_POINT, 0, bx + 1, by, z(area, 0));
            a[0].priority = 7;
            a[0].limit = 1234;
            a[0].customName = "Named Point";
            join(a[0], id[0]);
        });
        then(3, () -> {
            boolean removed = RegistryBlocks.FLUX_POINT.removedByPlayer(world, owner, bx + 1, by, z(area, 0), true);
            List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(bx, by - 1, z(area, 0) - 1, bx + 3, by + 2, z(area, 0) + 2));
            ItemStack drop = items.isEmpty() ? null : ((EntityItem) items.get(0)).getEntityItem();
            NBTTagCompound tag = NBTUtils.getSubCompound(drop, FluxUtils.FLUX_DATA);
            check("items.drop", removed && tag != null && tag.getInteger(FluxNetworkData.NETWORK_ID) == id[0] && tag.getInteger(ItemFluxConnector.PRIORITY) == 7
                    && tag.getLong(ItemFluxConnector.LIMIT) == 1234 && "Named Point".equals(tag.getString(ItemFluxConnector.CUSTOM_NAME)), "tag " + tag);
            check("items.name", drop != null && "Named Point".equals(drop.getDisplayName()), "display name " + (drop == null ? null : drop.getDisplayName()));
            items.forEach(o -> ((EntityItem) o).setDead());
            // place it again elsewhere
            world.setBlock(bx + 3, by, z(area, 0), RegistryBlocks.FLUX_POINT, 0, 3);
            RegistryBlocks.FLUX_POINT.onBlockPlacedBy(world, bx + 3, by, z(area, 0), owner, drop);
            a[0] = (TileFluxCore) world.getTileEntity(bx + 3, by, z(area, 0));
        });
        // the placed point connects to its network on its first ticks; only then is the network copied
        then(5, () -> {
            // configurator: copy from the placed point, paste onto a fresh plug
            ItemStack configurator = new ItemStack(RegistryItems.FLUX_CONFIGURATOR);
            owner.setSneaking(true);
            RegistryItems.FLUX_CONFIGURATOR.onItemUse(configurator, owner, world, bx + 3, by, z(area, 0), 1, 0.5f, 0.5f, 0.5f);
            owner.setSneaking(false);
            TileFluxCore b = place(RegistryBlocks.FLUX_PLUG, 0, bx + 5, by, z(area, 0));
            RegistryItems.FLUX_CONFIGURATOR.onItemUse(configurator, owner, world, bx + 5, by, z(area, 0), 1, 0.5f, 0.5f, 0.5f);
            check("items.configurator", b.priority == 7 && b.limit == 1234, "plug priority " + b.priority + " limit " + b.limit);
        });
        then(5, () -> {
            check("items.restored", a[0].priority == 7 && a[0].limit == 1234 && "Named Point".equals(a[0].customName) && a[0].connected && a[0].getNetworkID() == id[0],
                    "priority " + a[0].priority + " limit " + a[0].limit + " name " + a[0].customName + " network " + a[0].getNetworkID());
            TileFluxCore b = (TileFluxCore) world.getTileEntity(bx + 5, by, z(area, 0));
            check("items.configurator.network", b.connected && b.getNetworkID() == id[0], "pasted plug network " + b.getNetworkID());
            deleteNetwork(id[0]);
        });
    }

    private void phaseRecipes(int area) {
        then(0, () -> {
            check("recipes.oredict", !OreDictionary.getOres("paneGlassColorless").isEmpty(), "paneGlassColorless entries " + OreDictionary.getOres("paneGlassColorless").size());
            InventoryCrafting grid = new InventoryCrafting(new Container() {
                @Override
                public boolean canInteractWith(EntityPlayer player) {
                    return true;
                }
            }, 3, 3);
            for (int i = 0; i < 9; i++) {
                if (i == 3 || i == 5) {
                    grid.setInventorySlotContents(i, new ItemStack(Blocks.glass_pane));
                } else if (i != 4) {
                    ItemStack storage = new ItemStack(RegistryBlocks.FLUX_STORAGE_1);
                    NBTTagCompound data = NBTUtils.getOrCreateSubCompound(storage, FluxUtils.FLUX_DATA);
                    data.setInteger(FluxNetworkData.NETWORK_ID, i == 0 ? 42 : 7);
                    data.setLong("energy", 1000);
                    grid.setInventorySlotContents(i, storage);
                }
            }
            ItemStack result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
            NBTTagCompound data = NBTUtils.getSubCompound(result, FluxUtils.FLUX_DATA);
            check("recipes.storage.upgrade", result != null && result.getItem() == ItemStackItem(RegistryBlocks.FLUX_STORAGE_2) && data != null
                    && data.getLong("energy") == 6000 && data.getInteger(FluxNetworkData.NETWORK_ID) == 42, "result " + result + " data " + data);

            InventoryCrafting single = new InventoryCrafting(new Container() {
                @Override
                public boolean canInteractWith(EntityPlayer player) {
                    return true;
                }
            }, 3, 3);
            ItemStack plug = new ItemStack(RegistryBlocks.FLUX_PLUG);
            NBTUtils.getOrCreateSubCompound(plug, FluxUtils.FLUX_DATA).setInteger(FluxNetworkData.NETWORK_ID, 3);
            single.setInventorySlotContents(4, plug);
            ItemStack reset = CraftingManager.getInstance().findMatchingRecipe(single, world);
            check("recipes.reset", reset != null && reset.getItem() == ItemStackItem(RegistryBlocks.FLUX_PLUG) && !reset.hasTagCompound(), "result " + reset);

            // the in-world flux recipe: redstone between obsidian (above) and bedrock (below), left click the obsidian
            int x = bx + 10, y = by, z = z(area, 2);
            world.setBlock(x, y - 2, z, Blocks.bedrock);
            world.setBlockToAir(x, y - 1, z);
            world.setBlock(x, y, z, Blocks.obsidian);
            EntityItem redstone = new EntityItem(world, x + 0.5, y - 0.9, z + 0.5, new ItemStack(Items.redstone, 10));
            redstone.motionX = redstone.motionY = redstone.motionZ = 0;
            world.spawnEntityInWorld(redstone);
            PlayerInteractEvent event = new PlayerInteractEvent(owner, PlayerInteractEvent.Action.LEFT_CLICK_BLOCK, x, y, z, 1, world);
            MinecraftForge.EVENT_BUS.post(event);
            List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(x - 1, y - 2, z - 1, x + 2, y + 2, z + 2));
            long flux = items.stream().map(o -> (EntityItem) o).filter(e -> !e.isDead && e.getEntityItem() != null && e.getEntityItem().getItem() == RegistryItems.FLUX)
                    .mapToLong(e -> e.getEntityItem().stackSize).sum();
            check("recipes.flux", event.isCanceled() && flux == 10 && world.getBlock(x, y - 1, z) == Blocks.obsidian && world.isAirBlock(x, y, z) && redstone.isDead,
                    "flux " + flux + " canceled " + event.isCanceled() + " obsidian moved " + (world.getBlock(x, y - 1, z) == Blocks.obsidian));
            items.forEach(o -> ((EntityItem) o).setDead());

            // the old recipe: redstone dropped into fire
            boolean oldRecipe = FluxConfig.enableOldRecipe;
            FluxConfig.enableOldRecipe = true;
            EntityItem dropped = new EntityItem(world, x + 0.5, y + 3, z + 0.5, new ItemStack(Items.redstone, 3));
            world.spawnEntityInWorld(dropped);
            FluxConfig.enableOldRecipe = oldRecipe;
            List<?> fire = world.getEntitiesWithinAABB(EntityFireItem.class, AxisAlignedBB.getBoundingBox(x - 1, y + 2, z - 1, x + 2, y + 5, z + 2));
            boolean converted = false;
            if (!fire.isEmpty()) {
                EntityFireItem item = (EntityFireItem) fire.get(0);
                item.attackEntityFrom(DamageSource.inFire, 1);
                converted = item.getEntityItem().getItem() == RegistryItems.FLUX && item.getEntityItem().stackSize == 3 && !item.isDead;
                item.setDead();
            }
            check("recipes.fire", dropped.isDead && fire.size() == 1 && converted, "fire items " + fire.size() + " converted " + converted);
        });
    }

    private static net.minecraft.item.Item ItemStackItem(Block block) {
        return net.minecraft.item.Item.getItemFromBlock(block);
    }

    private void phaseChunk(int area) {
        then(0, () -> {
            TileFluxCore tile = place(RegistryBlocks.FLUX_POINT, 0, bx + 1, by, z(area, 0));
            ChunkCoordIntPair chunk = new ChunkCoordIntPair(tile.xCoord >> 4, tile.zCoord >> 4);
            PacketTileHandler.handleChunkLoadPacket(tile, owner, PacketTileHandler.getChunkLoadPacket(true));
            boolean forced = ForgeChunkManager.getPersistentChunksFor(world).containsKey(chunk);
            check("chunk.force", tile.chunkLoading && forced, "tile " + tile.chunkLoading + " forced " + forced);
            PacketTileHandler.handleChunkLoadPacket(tile, owner, PacketTileHandler.getChunkLoadPacket(false));
            forced = ForgeChunkManager.getPersistentChunksFor(world).containsKey(chunk);
            check("chunk.release", !tile.chunkLoading && !forced, "tile " + tile.chunkLoading + " forced " + forced);
        });
    }

    /** sets up a network that persist-check verifies after a restart */
    private void phasePersist(int area) {
        then(0, () -> {
            source(bx, by, z(area, 0), 5000);
            TileFluxCore plug = place(RegistryBlocks.FLUX_PLUG, 0, bx + 1, by, z(area, 0));
            TileFluxCore point = place(RegistryBlocks.FLUX_POINT, 0, bx + 6, by, z(area, 0));
            sink(bx + 7, by, z(area, 0), Integer.MAX_VALUE);
            plug.priority = 3;
            plug.customName = "Persist Plug";
            int id = createNetwork(owner, "SelfTest Persist", SecurityType.ENCRYPTED, "keep1");
            join(plug, id);
            join(point, id);
            PacketTileHandler.handleChunkLoadPacket(plug, owner, PacketTileHandler.getChunkLoadPacket(true));
            check("persist.chunk.before", plug.chunkLoading, "plug forces its chunk before the restart");
            String marker = id + " " + bx + " " + by + " " + z(area, 0);
            try {
                Files.write(server.getFile(PERSIST_FILE).toPath(), marker.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        then(40, () -> {
        });
    }

    private void phasePersistCheck() {
        int[] id = {-1};
        TileEntity[] plug = new TileEntity[1];
        TileDevRFSink[] sink = new TileDevRFSink[1];
        File file = server.getFile(PERSIST_FILE);
        then(0, () -> {
            if (!file.exists()) {
                check("persist.marker", false, "run the persist phase first");
                return;
            }
            String[] parts;
            try {
                parts = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim().split(" ");
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            id[0] = Integer.parseInt(parts[0]);
            int x = Integer.parseInt(parts[1]), y = Integer.parseInt(parts[2]), z = Integer.parseInt(parts[3]);
            IFluxNetwork network = FluxNetworkCache.instance.getNetwork(id[0]);
            check("persist.network", !network.isInvalid() && network.getNetworkName().equals("SelfTest Persist")
                    && network.getSetting(NetworkSettings.NETWORK_SECURITY) == SecurityType.ENCRYPTED
                    && "keep1".equals(network.getSetting(NetworkSettings.NETWORK_PASSWORD))
                    && OWNER.getId().equals(network.getSetting(NetworkSettings.NETWORK_OWNER)), "network " + network.getNetworkName());
            plug[0] = world.getTileEntity(x + 1, y, z);
            check("persist.tile", plug[0] instanceof TileFluxCore && ((TileFluxCore) plug[0]).priority == 3 && "Persist Plug".equals(((TileFluxCore) plug[0]).customName)
                    && ((TileFluxCore) plug[0]).getNetworkID() == id[0], "plug " + plug[0]);
            sink[0] = (TileDevRFSink) world.getTileEntity(x + 7, y, z);
        });
        then(10, () -> {
        });
        measure(20, () -> sink[0] == null ? 0 : sink[0].totalReceived, r -> check("persist.transfer", r == 5000, "sink " + r + " RF/t after the restart"));
        then(0, () -> {
            check("persist.connected", plug[0] instanceof TileFluxCore && ((TileFluxCore) plug[0]).connected, "plug " + plug[0]);
            if (plug[0] instanceof TileFluxCore) {
                TileFluxCore t = (TileFluxCore) plug[0];
                ChunkCoordIntPair chunk = new ChunkCoordIntPair(t.xCoord >> 4, t.zCoord >> 4);
                boolean forced = ForgeChunkManager.getPersistentChunksFor(world).containsKey(chunk);
                check("persist.chunk", t.chunkLoading && forced, "chunk loading restored by the ticket callback: tile " + t.chunkLoading + " forced " + forced);
                PacketTileHandler.handleChunkLoadPacket(t, owner, PacketTileHandler.getChunkLoadPacket(false));
            }
            if (id[0] != -1) {
                deleteNetwork(id[0]);
            }
            file.delete();
        });
    }
}

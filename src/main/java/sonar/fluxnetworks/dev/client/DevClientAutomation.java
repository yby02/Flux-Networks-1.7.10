package sonar.fluxnetworks.dev.client;

import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.gui.EnumNavigationTabs;
import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.network.NetworkMember;
import sonar.fluxnetworks.api.network.NetworkSettings;
import sonar.fluxnetworks.api.network.SecurityType;
import sonar.fluxnetworks.api.utils.EnergyType;
import sonar.fluxnetworks.client.gui.basic.GuiFluxCore;
import sonar.fluxnetworks.client.gui.basic.GuiTabCore;
import sonar.fluxnetworks.client.gui.popups.GuiPopConnectionEdit;
import sonar.fluxnetworks.client.gui.popups.GuiPopUserEdit;
import sonar.fluxnetworks.client.gui.tab.GuiTabConnections;
import sonar.fluxnetworks.client.gui.tab.GuiTabMembers;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.common.network.PacketGeneralHandler;
import sonar.fluxnetworks.common.network.PacketTileHandler;
import sonar.fluxnetworks.common.registry.RegistryBlocks;
import sonar.fluxnetworks.common.registry.RegistryItems;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;
import sonar.fluxnetworks.dev.DevRegistry;
import sonar.fluxnetworks.dev.DevServerTasks;
import sonar.fluxnetworks.dev.TileDevRFSink;
import sonar.fluxnetworks.dev.TileDevRFSource;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Dev only client automation (-Dflux.dev.autotest=<scenario>): opens a fresh flat creative world, builds a showcase
 * of all devices on one network and screenshots the world, every GUI tab, pop-ups, item rendering, NEI and Waila.
 * Uses no operating system input: GUIs are opened the way the mod opens them (server openGui / tab switches).
 * Report: run/client/flux-autotest/<scenario>-report.txt, screenshots in run/client/screenshots.
 */
public final class DevClientAutomation {

    private static final String WORLD_FOLDER = "flux-autotest";
    private static final UUID PERMISSION_TARGET = UUID.nameUUIDFromBytes("FluxPermissionTarget".getBytes(StandardCharsets.UTF_8));

    private final String scenario;
    private final boolean exitWhenDone;
    /** written from the client and the integrated server thread */
    private final List<String> report = java.util.Collections.synchronizedList(new ArrayList<>());
    private final Deque<Step> steps = new ArrayDeque<>();
    private boolean worldLaunched;
    private int waitTicks;
    private String pendingScreenshot;
    private float viewYaw, viewPitch;
    private boolean holdView;

    /** showcase origin (block the player stands on is y - 1) */
    private int ox, oy, oz;
    private int[] plugPos;

    private static final class Step {
        final String name;
        final Runnable action;
        final Predicate<Minecraft> condition;
        final int waitAfter;
        int remainingTicks = 200;

        Step(String name, Runnable action, Predicate<Minecraft> condition, int waitAfter) {
            this.name = name;
            this.action = action;
            this.condition = condition;
            this.waitAfter = waitAfter;
        }
    }

    public static void start() {
        String scenario = System.getProperty("flux.dev.autotest");
        if (scenario != null) {
            DevClientAutomation automation = new DevClientAutomation(scenario, Boolean.getBoolean("flux.dev.autotest.exit"));
            FMLCommonHandler.instance().bus().register(automation);
        }
    }

    private DevClientAutomation(String scenario, boolean exitWhenDone) {
        this.scenario = scenario;
        this.exitWhenDone = exitWhenDone;
        buildSteps();
    }

    private void step(String name, int waitAfter, Runnable action) {
        steps.add(new Step(name, action, null, waitAfter));
    }

    private void await(String name, int waitAfter, Predicate<Minecraft> condition) {
        steps.add(new Step(name, null, condition, waitAfter));
    }

    private void shot(String name) {
        step("screenshot " + name, 5, () -> pendingScreenshot = scenario + "-" + name + ".png");
    }

    private static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    private static EntityPlayerMP serverPlayer() {
        return (EntityPlayerMP) MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0);
    }

    //// SCENARIO \\\\

    private void buildSteps() {
        if (scenario.equals("gt")) {
            buildGTSteps();
            return;
        }
        if (scenario.equals("packets")) {
            buildPacketSteps();
            return;
        }
        await("player in world", 40, mc -> mc.thePlayer != null && mc.theWorld != null && MinecraftServer.getServer() != null
                && !MinecraftServer.getServer().getConfigurationManager().playerEntityList.isEmpty());
        step("build showcase", 0, () -> DevServerTasks.submit(this::buildShowcase));
        await("network on client", 60, mc -> FluxNetworkCache.instance.getAllClientNetworks().stream().anyMatch(n -> n.getNetworkName().equals("Flux Showcase")));
        shot("world-devices");
        step("look closer", 40, () -> view(ox - 1.5, oy, oz + 1.5, -35, 25));
        shot("world-closeup");

        // the plug's GUI and every navigation tab
        step("open plug gui", 30, () -> DevServerTasks.submit(() -> serverPlayer().openGui(FluxNetworks.instance, 0, serverPlayer().worldObj, plugPos[0], plugPos[1], plugPos[2])));
        await("gui open", 10, mc -> mc.currentScreen instanceof GuiFluxCore);
        shot("gui-home");
        for (EnumNavigationTabs tab : new EnumNavigationTabs[]{EnumNavigationTabs.TAB_SELECTION, EnumNavigationTabs.TAB_WIRELESS,
                EnumNavigationTabs.TAB_CONNECTION, EnumNavigationTabs.TAB_STATISTICS, EnumNavigationTabs.TAB_MEMBER,
                EnumNavigationTabs.TAB_SETTING, EnumNavigationTabs.TAB_CREATE}) {
            step("tab " + tab, 40, () -> {
                GuiFluxCore gui = (GuiFluxCore) mc().currentScreen;
                GuiTabCore.switchTab(tab, mc().thePlayer, gui.connector);
            });
            shot("gui-" + tab.name().toLowerCase().replace("tab_", ""));
        }
        // pop-ups opened the way the tabs open them on a click
        step("tab connections again", 40, () -> GuiTabCore.switchTab(EnumNavigationTabs.TAB_CONNECTION, mc().thePlayer, ((GuiFluxCore) mc().currentScreen).connector));
        step("connection pop-up", 20, () -> {
            GuiTabConnections gui = (GuiTabConnections) mc().currentScreen;
            gui.singleConnection = gui.elements.stream().filter(c -> c.isChunkLoaded()).findFirst().orElse(null);
            gui.openPopUp(new GuiPopConnectionEdit(gui, false, mc().thePlayer, gui.connector));
        });
        shot("popup-connection");
        step("tab members again", 40, () -> GuiTabCore.switchTab(EnumNavigationTabs.TAB_MEMBER, mc().thePlayer, ((GuiFluxCore) mc().currentScreen).connector));
        step("member pop-up", 20, () -> {
            GuiTabMembers gui = (GuiTabMembers) mc().currentScreen;
            gui.selectedPlayer = gui.elements.isEmpty() ? null : gui.elements.get(0);
            gui.openPopUp(new GuiPopUserEdit(gui, mc().thePlayer, gui.connector));
        });
        shot("popup-member");
        step("tab settings again", 40, () -> GuiTabCore.switchTab(EnumNavigationTabs.TAB_SETTING, mc().thePlayer, ((GuiFluxCore) mc().currentScreen).connector));
        step("custom colour pop-up", 20, () -> {
            GuiFluxCore gui = (GuiFluxCore) mc().currentScreen;
            gui.openPopUp(new sonar.fluxnetworks.client.gui.popups.GuiPopCustomColour(gui, 0xaa3939, mc().thePlayer, gui.connector));
        });
        shot("popup-colour");
        step("tab selection again", 40, () -> GuiTabCore.switchTab(EnumNavigationTabs.TAB_SELECTION, mc().thePlayer, ((GuiFluxCore) mc().currentScreen).connector));
        step("password pop-up", 20, () -> {
            sonar.fluxnetworks.client.gui.tab.GuiTabSelection gui = (sonar.fluxnetworks.client.gui.tab.GuiTabSelection) mc().currentScreen;
            gui.selectedNetwork = gui.network;
            gui.openPopUp(new sonar.fluxnetworks.client.gui.popups.GuiPopNetworkPassword(gui, mc().thePlayer, gui.connector));
        });
        shot("popup-password");
        step("close gui", 10, () -> mc().thePlayer.closeScreen());
        step("button sound", 0, () -> report.add((mc().getSoundHandler().getSound(new net.minecraft.util.ResourceLocation(
                sonar.fluxnetworks.common.registry.RegistrySounds.BUTTON_CLICK)) != null ? "OK   " : "FAIL ") + "button sound resolves from sounds.json"));
        step("mod config gui", 20, () -> mc().displayGuiScreen(new sonar.fluxnetworks.client.gui.GuiModConfig(null)));
        shot("config");
        step("close config", 10, () -> mc().displayGuiScreen(null));

        // configurators
        step("hold configurator", 10, () -> DevServerTasks.submit(() -> hold(new ItemStack(RegistryItems.FLUX_CONFIGURATOR))));
        step("open configurator gui", 30, () -> DevServerTasks.submit(() -> serverPlayer().openGui(FluxNetworks.instance, 1, serverPlayer().worldObj, 0, 0, 0)));
        await("configurator gui", 10, mc -> mc.currentScreen instanceof GuiFluxCore);
        shot("gui-configurator");
        step("close configurator", 10, () -> mc().thePlayer.closeScreen());
        step("hold admin configurator", 10, () -> DevServerTasks.submit(() -> hold(new ItemStack(RegistryItems.ADMIN_CONFIGURATOR))));
        step("open admin gui", 30, () -> DevServerTasks.submit(() -> serverPlayer().openGui(FluxNetworks.instance, 1, serverPlayer().worldObj, 0, 0, 0)));
        await("admin gui", 10, mc -> mc.currentScreen instanceof GuiFluxCore);
        shot("gui-admin");
        step("detailed network view", 40, () -> {
            FluxNetworks.proxy.detailed_network_view = true;
            GuiTabCore.switchTab(EnumNavigationTabs.TAB_SELECTION, mc().thePlayer, ((GuiFluxCore) mc().currentScreen).connector);
        });
        await("detailed selection", 10, mc -> mc.currentScreen instanceof sonar.fluxnetworks.client.gui.tab.GuiTabDetailedSelection);
        shot("gui-admin-detailed");
        step("close admin gui", 10, () -> {
            FluxNetworks.proxy.detailed_network_view = false;
            mc().thePlayer.closeScreen();
        });

        // item rendering (block items, network colours, configurator layers)
        step("fill inventory", 20, () -> DevServerTasks.submit(() -> {
            fillInventory();
            // survival inventory, so that all slots are visible
            serverPlayer().setGameType(WorldSettings.GameType.SURVIVAL);
        }));
        step("open inventory", 20, () -> mc().displayGuiScreen(new GuiInventory(mc().thePlayer)));
        shot("inventory-items");
        step("creative again", 10, () -> DevServerTasks.submit(() -> serverPlayer().setGameType(WorldSettings.GameType.CREATIVE)));
        if (Loader.isModLoaded("NotEnoughItems")) {
            step("nei flux recipe", 30, () -> codechicken.nei.recipe.GuiCraftingRecipe.openRecipeGui(sonar.fluxnetworks.client.nei.FluxCraftingHandler.ID));
            shot("nei-flux");
        }
        step("close inventory", 10, () -> mc().displayGuiScreen(null));

        // Waila on the plug
        step("look at plug", 60, () -> view(plugPos[0] + 0.5, plugPos[1], plugPos[2] - 1.6, 0, 30));
        shot("waila-plug");
        step("look at storage", 60, () -> view(ox + 0.5, oy, oz + 3.4, 180, 30));
        shot("waila-storage");
    }

    /**
     * GregTech 5 with a player present (GT tiles do not tick on a dedicated server without players in the dev
     * environment): a point on top of an LV macerator, a point feeding another macerator through a tin cable, and
     * point -> tin cable -> plug of a second network -> point -> RF sink.
     */
    private void buildGTSteps() {
        await("player in world", 40, mc -> mc.thePlayer != null && mc.theWorld != null && MinecraftServer.getServer() != null
                && !MinecraftServer.getServer().getConfigurationManager().playerEntityList.isEmpty());
        long[] sinkStart = new long[2];
        step("build gt setup", 60, () -> DevServerTasks.submit(this::buildGT));
        // GT machines refresh their energy faces on their own ticks; connect the generator's cable once it ran
        step("connect generator cable", 140, () -> DevServerTasks.submit(() -> report.add("INFO gt cable 2 " + sonar.fluxnetworks.dev.DevGTSupport.connect(
                serverPlayer().worldObj.getTileEntity(ox + 8, oy + 1, oz), net.minecraftforge.common.util.ForgeDirection.UP, net.minecraftforge.common.util.ForgeDirection.DOWN))));
        // what a GT generator does each tick: push 32 V x 1 A into the cable; GT routes it to the flux plug
        long[] cableAmps = new long[1];
        step("gt source pushes into the cable", 20, () -> DevServerTasks.repeat(400, () -> cableAmps[0] += sonar.fluxnetworks.dev.DevGTSupport.inject(
                serverPlayer().worldObj.getTileEntity(ox + 8, oy + 1, oz), net.minecraftforge.common.util.ForgeDirection.UP, 32, 1)));
        step("measure start", 20, () -> DevServerTasks.submit(() -> {
            sinkStart[0] = gtSink().totalReceived;
            sinkStart[1] = serverPlayer().worldObj.getTotalWorldTime();
        }));
        step("check gt", 10, () -> DevServerTasks.submit(() -> {
            WorldServer world = (WorldServer) serverPlayer().worldObj;
            long a = sonar.fluxnetworks.dev.DevGTSupport.storedEU(world.getTileEntity(ox + 2, oy, oz));
            long b = sonar.fluxnetworks.dev.DevGTSupport.storedEU(world.getTileEntity(ox + 5, oy, oz));
            // per server tick (the client steps are not aligned with server ticks)
            long rate = (gtSink().totalReceived - sinkStart[0]) / Math.max(1, world.getTotalWorldTime() - sinkStart[1]);
            boolean intact = sonar.fluxnetworks.dev.DevGTSupport.isMachineBlock(world, ox + 2, oy, oz) && sonar.fluxnetworks.dev.DevGTSupport.isMachineBlock(world, ox + 5, oy, oz);
            report.add((a > 0 ? "OK   " : "FAIL ") + "gt machine under a point stored " + a + " EU; "
                    + sonar.fluxnetworks.dev.DevGTSupport.describe(world.getTileEntity(ox + 2, oy, oz), net.minecraftforge.common.util.ForgeDirection.UP));
            report.add((b > 0 ? "OK   " : "FAIL ") + "gt machine behind a tin cable stored " + b + " EU; cable: "
                    + sonar.fluxnetworks.dev.DevGTSupport.describePipe(world.getTileEntity(ox + 5, oy + 1, oz), net.minecraftforge.common.util.ForgeDirection.UP)
                    + "; machine: " + sonar.fluxnetworks.dev.DevGTSupport.describe(world.getTileEntity(ox + 5, oy, oz), net.minecraftforge.common.util.ForgeDirection.UP));
            TileFluxCore pointOnCable = (TileFluxCore) world.getTileEntity(ox + 5, oy + 2, oz);
            report.add("INFO gt point on cable arms " + java.util.Arrays.toString(pointOnCable.connections) + " change " + pointOnCable.getTransferChange() + " buffer " + pointOnCable.getTransferBuffer());
            // one tick of buffering at either end of the window is within tolerance
            report.add((Math.abs(rate - 128) <= 8 ? "OK   " : "FAIL ") + "gt 32 V x 1 A pushed into a tin cable -> plug of network B -> RF sink: " + rate
                    + " RF/t (expected 128), cable accepted " + cableAmps[0] + " A so far; cable 2: "
                    + sonar.fluxnetworks.dev.DevGTSupport.describePipe(world.getTileEntity(ox + 8, oy + 1, oz), net.minecraftforge.common.util.ForgeDirection.UP));
            TileFluxCore plugB = (TileFluxCore) world.getTileEntity(ox + 8, oy, oz);
            report.add("INFO gt plug B arms " + java.util.Arrays.toString(plugB.connections) + " change " + plugB.getTransferChange() + " network " + plugB.getNetworkID()
                    + " receive(UP, simulate)=" + plugB.getTransferHandler().receiveFromSupplier(128, net.minecraftforge.common.util.ForgeDirection.UP, true)
                    + " receive(DOWN, simulate)=" + plugB.getTransferHandler().receiveFromSupplier(128, net.minecraftforge.common.util.ForgeDirection.DOWN, true)
                    + " direct inject(UP)=" + sonar.fluxnetworks.dev.DevGTSupport.inject(plugB, net.minecraftforge.common.util.ForgeDirection.UP, 32, 1)
                    + " point B change " + ((TileFluxCore) world.getTileEntity(ox + 10, oy, oz)).getTransferChange());
            report.add((intact ? "OK   " : "FAIL ") + "gt machines intact (no over-voltage)");
        }));
        step("look at the machines", 60, () -> view(ox + 3.5, oy, oz - 3.5, 0, 25));
        shot("gt-world");
    }

    //// PACKETS: every client to server packet through the real network channel \\\\

    private int packetNetwork = -1;

    private void result(boolean ok, String what) {
        report.add((ok ? "OK   " : "FAIL ") + what);
    }

    private static void send(cpw.mods.fml.common.network.simpleimpl.IMessage message) {
        sonar.fluxnetworks.common.handler.PacketHandler.network.sendToServer(message);
    }

    private TileFluxCore serverTile(int x, int y, int z) {
        return (TileFluxCore) serverPlayer().worldObj.getTileEntity(x, y, z);
    }

    private TileFluxCore clientTile(int x, int y, int z) {
        return (TileFluxCore) mc().theWorld.getTileEntity(x, y, z);
    }

    private sonar.fluxnetworks.api.utils.Coord4D plugCoords() {
        return new sonar.fluxnetworks.api.utils.Coord4D(ox, oy, oz, 0);
    }

    private void buildPacketSteps() {
        await("player in world", 40, mc -> mc.thePlayer != null && mc.theWorld != null && MinecraftServer.getServer() != null
                && !MinecraftServer.getServer().getConfigurationManager().playerEntityList.isEmpty());
        step("place devices", 40, () -> DevServerTasks.submit(() -> {
            EntityPlayerMP player = serverPlayer();
            WorldServer world = (WorldServer) player.worldObj;
            ox = (int) Math.floor(player.posX);
            oy = (int) Math.floor(player.posY);
            oz = (int) Math.floor(player.posZ) + 4;
            place(world, DevRegistry.devEnergy, 0, ox - 1, oy, oz);
            ((TileDevRFSource) world.getTileEntity(ox - 1, oy, oz)).rate = 20000;
            place(world, RegistryBlocks.FLUX_PLUG, 0, ox, oy, oz);
            place(world, RegistryBlocks.FLUX_CONTROLLER, 0, ox + 3, oy, oz);
            view(ox + 1.5, oy, oz - 4.5, 0, 25);
        }));
        // CREATE_NETWORK (PacketGeneral), answered with PacketNetworkUpdate and PacketFeedback
        step("create network", 30, () -> send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(
                sonar.fluxnetworks.common.network.PacketGeneralType.CREATE_NETWORK,
                PacketGeneralHandler.getCreateNetworkPacket("Packet Net", 0x882d60, SecurityType.ENCRYPTED, EnergyType.RF, "pw1"))));
        step("check create", 0, () -> {
            IFluxNetwork client = FluxNetworkCache.instance.getAllClientNetworks().stream().filter(n -> n.getNetworkName().equals("Packet Net")).findFirst().orElse(null);
            packetNetwork = client == null ? -1 : client.getNetworkID();
            result(client != null && FluxNetworks.proxy.getFeedback(true) == sonar.fluxnetworks.api.gui.EnumFeedbackInfo.SUCCESS,
                    "create network: client got network " + packetNetwork + ", feedback " + FluxNetworks.proxy.getFeedback(true));
            DevServerTasks.submit(() -> {
                IFluxNetwork server = FluxNetworkCache.instance.getNetwork(packetNetwork);
                result(!server.isInvalid() && "pw1".equals(server.getSetting(sonar.fluxnetworks.api.network.NetworkSettings.NETWORK_PASSWORD)),
                        "create network: server network " + server.getNetworkName() + " is encrypted with the password");
            });
        });
        // SET_NETWORK (PacketTile)
        step("set network", 30, () -> {
            send(new sonar.fluxnetworks.common.network.PacketTile.TileMessage(sonar.fluxnetworks.common.network.PacketTileType.SET_NETWORK,
                    PacketTileHandler.getSetNetworkPacket(packetNetwork, ""), ox, oy, oz, 0));
            send(new sonar.fluxnetworks.common.network.PacketTile.TileMessage(sonar.fluxnetworks.common.network.PacketTileType.SET_NETWORK,
                    PacketTileHandler.getSetNetworkPacket(packetNetwork, ""), ox + 3, oy, oz, 0));
        });
        step("check set network", 0, () -> DevServerTasks.submit(() -> result(serverTile(ox, oy, oz).getNetworkID() == packetNetwork
                && serverTile(ox, oy, oz).connected && serverTile(ox + 3, oy, oz).connected, "set network: plug and controller joined " + packetNetwork)));
        // tile byte packets (PacketByteBuf) as the connector GUI sends them: name, priority, limit, surge, unlimited
        step("tile settings", 30, () -> {
            TileFluxCore tile = clientTile(ox, oy, oz);
            tile.customName = "Packet Plug";
            tile.priority = 42;
            tile.limit = 12345;
            tile.surgeMode = true;
            tile.disableLimit = true;
            for (int id = 1; id <= 5; id++) {
                send(new sonar.fluxnetworks.common.network.PacketByteBuf.ByteBufMessage(tile, ox, oy, oz, id));
            }
        });
        step("check tile settings", 0, () -> DevServerTasks.submit(() -> {
            TileFluxCore t = serverTile(ox, oy, oz);
            result("Packet Plug".equals(t.customName) && t.priority == 42 && t.limit == 12345 && t.surgeMode && t.disableLimit,
                    "tile byte packets: name " + t.customName + " priority " + t.priority + " limit " + t.limit + " surge " + t.surgeMode + " unlimited " + t.disableLimit);
        }));
        // CHUNK_LOADING (PacketTile)
        step("chunk loading", 20, () -> send(new sonar.fluxnetworks.common.network.PacketTile.TileMessage(sonar.fluxnetworks.common.network.PacketTileType.CHUNK_LOADING,
                PacketTileHandler.getChunkLoadPacket(true), ox, oy, oz, 0)));
        step("check chunk loading", 0, () -> DevServerTasks.submit(() -> result(serverTile(ox, oy, oz).chunkLoading
                && net.minecraftforge.common.ForgeChunkManager.getPersistentChunksFor(serverPlayer().worldObj).containsKey(new net.minecraft.world.ChunkCoordIntPair(ox >> 4, oz >> 4)),
                "chunk loading packet: chunk forced")));
        // EDIT_NETWORK and CHANGE_WIRELESS (PacketGeneral)
        step("edit network", 30, () -> {
            send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.EDIT_NETWORK,
                    PacketGeneralHandler.getNetworkEditPacket(packetNetwork, "Packet Net 2", 0x295e8a, SecurityType.ENCRYPTED, EnergyType.EU, "pw2")));
            // wireless: enabled and hot bar (bits 0 and 3)
            send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.CHANGE_WIRELESS,
                    PacketGeneralHandler.getChangeWirelessPacket(packetNetwork, 1 | 1 << 3)));
        });
        step("check edit", 0, () -> {
            IFluxNetwork client = FluxNetworkCache.instance.getClientNetwork(packetNetwork);
            Object energy = client.getSetting(sonar.fluxnetworks.api.network.NetworkSettings.NETWORK_ENERGY);
            Object wireless = client.getSetting(sonar.fluxnetworks.api.network.NetworkSettings.NETWORK_WIRELESS);
            result(client.getNetworkName().equals("Packet Net 2") && energy == EnergyType.EU && Integer.valueOf(9).equals(wireless),
                    "edit network and wireless: client sees " + client.getNetworkName() + " " + energy + " wireless " + wireless);
        });
        // wireless charging of an IC2 battery in the hot bar through the controller
        if (Loader.isModLoaded("IC2")) {
            step("battery in hot bar", 100, () -> DevServerTasks.submit(() -> {
                ItemStack battery = ic2.api.item.IC2Items.getItem("reBattery").copy();
                serverPlayer().inventory.setInventorySlotContents(1, battery);
                serverPlayer().inventoryContainer.detectAndSendChanges();
            }));
            step("check wireless charging", 0, () -> DevServerTasks.submit(() -> {
                ItemStack stack = serverPlayer().inventory.getStackInSlot(1);
                double charge = stack == null ? -1 : ic2.api.item.ElectricItem.manager.getCharge(stack);
                result(charge > 0, "wireless charging: RE battery in the hot bar holds " + charge + " EU (" + (stack == null ? null : stack.getDisplayName()) + ")");
            }));
        }
        // batch editing (PacketBatchEditing)
        step("batch edit", 30, () -> {
            net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
            tag.setString(sonar.fluxnetworks.common.item.ItemFluxConnector.CUSTOM_NAME, "Batch Plug");
            tag.setInteger(sonar.fluxnetworks.common.item.ItemFluxConnector.PRIORITY, 7);
            tag.setLong(sonar.fluxnetworks.common.item.ItemFluxConnector.LIMIT, 4321);
            tag.setBoolean(sonar.fluxnetworks.common.item.ItemFluxConnector.SURGE_MODE, false);
            tag.setBoolean(sonar.fluxnetworks.common.item.ItemFluxConnector.DISABLE_LIMIT, false);
            tag.setBoolean("chunkLoad", false);
            send(new sonar.fluxnetworks.common.network.PacketBatchEditing.BatchEditingMessage(packetNetwork,
                    java.util.Collections.singletonList(plugCoords()), tag, new boolean[]{true, true, true, true, true, true, false}));
        });
        step("check batch edit", 0, () -> DevServerTasks.submit(() -> {
            TileFluxCore t = serverTile(ox, oy, oz);
            result("Batch Plug".equals(t.customName) && t.priority == 7 && t.limit == 4321 && !t.surgeMode && !t.disableLimit && !t.chunkLoading,
                    "batch edit: name " + t.customName + " priority " + t.priority + " limit " + t.limit + " chunk loading " + t.chunkLoading);
        }));
        // the requests the GUI tabs send, answered with network, connection and colour updates
        step("requests", 40, () -> {
            send(new sonar.fluxnetworks.common.network.PacketNetworkUpdateRequest.UpdateRequestMessage(packetNetwork, sonar.fluxnetworks.api.utils.NBTType.NETWORK_CONNECTIONS));
            send(new sonar.fluxnetworks.common.network.PacketNetworkUpdateRequest.UpdateRequestMessage(packetNetwork, sonar.fluxnetworks.api.utils.NBTType.NETWORK_PLAYERS));
            send(new sonar.fluxnetworks.common.network.PacketNetworkUpdateRequest.UpdateRequestMessage(packetNetwork, sonar.fluxnetworks.api.utils.NBTType.NETWORK_STATISTICS));
            send(new sonar.fluxnetworks.common.network.PacketColorRequest.ColorRequestMessage(java.util.Collections.singletonList(packetNetwork)));
        });
        step("connection update request", 30, () -> send(new sonar.fluxnetworks.common.network.PacketConnectionUpdateRequest.ConnectionRequestMessage(packetNetwork,
                java.util.Collections.singletonList(plugCoords()))));
        step("check requests", 0, () -> {
            IFluxNetwork client = FluxNetworkCache.instance.getClientNetwork(packetNetwork);
            List<sonar.fluxnetworks.api.tiles.IFluxConnector> connectors = client.getSetting(sonar.fluxnetworks.api.network.NetworkSettings.ALL_CONNECTORS);
            sonar.fluxnetworks.api.tiles.IFluxConnector plug = connectors.stream().filter(c -> c.getCoords().equals(plugCoords())).findFirst().orElse(null);
            int players = client.getSetting(sonar.fluxnetworks.api.network.NetworkSettings.NETWORK_PLAYERS).size();
            sonar.fluxnetworks.common.connection.NetworkStatistics stats = client.getSetting(sonar.fluxnetworks.api.network.NetworkSettings.NETWORK_STATISTICS);
            result(plug != null && "Batch Plug".equals(plug.getCustomName()) && connectors.size() == 2,
                    "connections on the client: " + connectors.size() + ", plug " + (plug == null ? null : plug.getCustomName()));
            result(players >= 1, "players on the client: " + players);
            result(stats.fluxPlugCount == 1 && stats.fluxControllerCount == 1, "statistics on the client: plugs " + stats.fluxPlugCount + " controllers " + stats.fluxControllerCount);
            result(sonar.fluxnetworks.client.FluxColorHandler.nameCache.containsKey(packetNetwork), "colour cache: " + sonar.fluxnetworks.client.FluxColorHandler.nameCache.get(packetNetwork));
        });
        // CHANGE_PERMISSION (PacketGeneral): promote another member to admin and back to user
        step("permission: add target", 20, () -> DevServerTasks.submit(() -> {
            WorldServer world = (WorldServer) serverPlayer().worldObj;
            FakePlayer target = FakePlayerFactory.get(world, new GameProfile(PERMISSION_TARGET, "FluxPermissionTarget"));
            FluxNetworkCache.instance.getNetwork(packetNetwork).getSetting(NetworkSettings.NETWORK_PLAYERS)
                    .add(NetworkMember.createNetworkMember(target, AccessLevel.USER));
        }));
        step("permission: admin", 20, () -> send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.CHANGE_PERMISSION,
                PacketGeneralHandler.getChangePermissionPacket(packetNetwork, PERMISSION_TARGET, 1))));
        step("check admin", 10, () -> DevServerTasks.submit(() -> {
            List<NetworkMember> members = FluxNetworkCache.instance.getNetwork(packetNetwork).getSetting(NetworkSettings.NETWORK_PLAYERS);
            long count = 0;
            boolean admin = false;
            for (NetworkMember member : members) {
                if (member.getPlayerUUID().equals(PERMISSION_TARGET)) {
                    count++;
                    admin |= member.getAccessPermission() == AccessLevel.ADMIN;
                }
            }
            result(admin && count == 1, "change permission: entries " + count + " admin " + admin);
        }));
        step("permission: user", 20, () -> send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.CHANGE_PERMISSION,
                PacketGeneralHandler.getChangePermissionPacket(packetNetwork, PERMISSION_TARGET, 2))));
        step("check user", 10, () -> DevServerTasks.submit(() -> {
            List<NetworkMember> members = FluxNetworkCache.instance.getNetwork(packetNetwork).getSetting(NetworkSettings.NETWORK_PLAYERS);
            boolean user = members.stream().anyMatch(m -> m.getPlayerUUID().equals(PERMISSION_TARGET)
                    && m.getAccessPermission() == AccessLevel.USER);
            result(user, "set user: " + members.stream().filter(m -> m.getPlayerUUID().equals(PERMISSION_TARGET)).findFirst().orElse(null));
        }));
        step("permission: remove", 20, () -> send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.CHANGE_PERMISSION,
                PacketGeneralHandler.getChangePermissionPacket(packetNetwork, PERMISSION_TARGET, 3))));
        step("check remove", 0, () -> DevServerTasks.submit(() -> {
            List<NetworkMember> members = FluxNetworkCache.instance.getNetwork(packetNetwork).getSetting(NetworkSettings.NETWORK_PLAYERS);
            result(members.stream().noneMatch(m -> m.getPlayerUUID().equals(PERMISSION_TARGET)), "cancel membership: target removed");
        }));
        // a stale request must not demote the owner
        step("permission: owner self", 20, () -> send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.CHANGE_PERMISSION,
                PacketGeneralHandler.getChangePermissionPacket(packetNetwork, mc().thePlayer.getUniqueID(), 1))));
        step("check owner self", 0, () -> DevServerTasks.submit(() -> result(FluxNetworkCache.instance.getNetwork(packetNetwork).getMemberPermission(serverPlayer())
                == AccessLevel.OWNER, "owner self-demotion: player is " + FluxNetworkCache.instance.getNetwork(packetNetwork).getMemberPermission(serverPlayer()))));
        // the permission request needs an open GUI (PacketGUIPermission sets its access level);
        // the server must use the sender, not the UUID written into the packet
        step("open plug gui", 30, () -> DevServerTasks.submit(() -> serverPlayer().openGui(FluxNetworks.instance, 0, serverPlayer().worldObj, ox, oy, oz)));
        step("permission request", 20, () -> send(new sonar.fluxnetworks.common.network.PacketPermissionRequest.PermissionRequestMessage(packetNetwork, new UUID(0, 0))));
        step("check permission", 0, () -> {
            GuiScreen screen = mc().currentScreen;
            GuiFluxCore gui = screen instanceof GuiFluxCore ? (GuiFluxCore) screen : null;
            UUID own = mc().thePlayer.getUniqueID();
            boolean ok = gui != null && gui.accessPermission == AccessLevel.OWNER
                    && own.equals(gui.selfUUID) && own.equals(FluxNetworkCache.instance.clientPlayerUUID);
            result(ok, "permission request: GUI access " + (gui != null ? gui.accessPermission : describe(screen))
                    + " self " + (gui != null ? gui.selfUUID : null));
            mc().thePlayer.closeScreen();
        });
        // super admin toggle (PacketActivateSuperAdmin, answered with PacketSuperAdmin)
        step("super admin on", 20, () -> send(new sonar.fluxnetworks.common.network.PacketActivateSuperAdmin.ActivateSuperAdminMessage()));
        step("check super admin", 0, () -> {
            result(FluxNetworkCache.instance.superAdminClient, "super admin on the client: " + FluxNetworkCache.instance.superAdminClient);
            DevServerTasks.submit(() -> result(sonar.fluxnetworks.common.capabilities.DefaultSuperAdmin.isPlayerSuperAdmin(serverPlayer()), "super admin on the server"));
        });
        step("super admin off", 20, () -> send(new sonar.fluxnetworks.common.network.PacketActivateSuperAdmin.ActivateSuperAdminMessage()));
        // configurator packets
        step("hold configurator", 20, () -> DevServerTasks.submit(() -> hold(new ItemStack(RegistryItems.FLUX_CONFIGURATOR))));
        step("configurator network", 20, () -> send(new sonar.fluxnetworks.common.network.PacketSetConfiguratorNetwork.SetConfiguratorNetworkMessage(packetNetwork, "pw2")));
        step("configurator settings", 20, () -> {
            net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
            tag.setInteger("network", packetNetwork);
            tag.setInteger("priority", 3);
            send(new sonar.fluxnetworks.common.network.PacketConfiguratorSettings.ConfiguratorSettingsMessage("My Configurator", tag));
        });
        step("check configurator", 0, () -> DevServerTasks.submit(() -> {
            ItemStack stack = serverPlayer().getCurrentEquippedItem();
            net.minecraft.nbt.NBTTagCompound configs = sonar.fluxnetworks.api.utils.NBTUtils.getSubCompound(stack, sonar.fluxnetworks.common.core.FluxUtils.CONFIGS_TAG);
            result(stack != null && "My Configurator".equals(stack.getDisplayName()) && configs != null && configs.getInteger("network") == packetNetwork && configs.getInteger("priority") == 3,
                    "configurator packets: " + (stack == null ? null : stack.getDisplayName()) + " " + configs);
        }));
        // batch disconnect, then DELETE_NETWORK (PacketGeneral), answered with NETWORK_CLEAR
        step("batch disconnect", 20, () -> send(new sonar.fluxnetworks.common.network.PacketBatchEditing.BatchEditingMessage(packetNetwork,
                java.util.Collections.singletonList(plugCoords()), new net.minecraft.nbt.NBTTagCompound(),
                new boolean[]{false, false, false, false, false, false, true})));
        step("check disconnect", 0, () -> DevServerTasks.submit(() -> result(serverTile(ox, oy, oz).getNetworkID() == -1,
                "batch disconnect: plug network " + serverTile(ox, oy, oz).getNetworkID())));
        step("delete network", 30, () -> send(new sonar.fluxnetworks.common.network.PacketGeneral.GeneralMessage(sonar.fluxnetworks.common.network.PacketGeneralType.DELETE_NETWORK,
                PacketGeneralHandler.getDeleteNetworkPacket(packetNetwork))));
        step("check delete", 0, () -> {
            result(FluxNetworkCache.instance.getClientNetwork(packetNetwork).isInvalid(), "delete network: gone from the client cache");
            DevServerTasks.submit(() -> result(FluxNetworkCache.instance.getNetwork(packetNetwork).isInvalid() && !serverTile(ox + 3, oy, oz).connected,
                    "delete network: gone on the server, controller disconnected"));
        });
        step("settle", 10, () -> {
        });
    }

    private TileDevRFSink gtSink() {
        return (TileDevRFSink) serverPlayer().worldObj.getTileEntity(ox + 11, oy, oz);
    }

    private void buildGT() {
        EntityPlayerMP player = serverPlayer();
        WorldServer world = (WorldServer) player.worldObj;
        ox = (int) Math.floor(player.posX);
        oy = (int) Math.floor(player.posY);
        oz = (int) Math.floor(player.posZ) + 4;
        int macerator = sonar.fluxnetworks.dev.DevGTSupport.findMetaTile("basicmachine.macerator.tier.01");
        int cable = sonar.fluxnetworks.dev.DevGTSupport.findMetaTile("cable.tin.01");
        report.add("INFO gt meta tiles macerator " + macerator + " cable " + cable);
        int a = gtNetwork(player, "GT Test A");
        int b = gtNetwork(player, "GT Test B");
        place(world, DevRegistry.devEnergy, 0, ox - 2, oy, oz);
        ((TileDevRFSource) world.getTileEntity(ox - 2, oy, oz)).rate = 4000;
        join(player, place(world, RegistryBlocks.FLUX_PLUG, 0, ox - 1, oy, oz), a);
        sonar.fluxnetworks.dev.DevGTSupport.place(world, player, macerator, ox + 2, oy, oz);
        join(player, place(world, RegistryBlocks.FLUX_POINT, 0, ox + 2, oy + 1, oz), a);
        sonar.fluxnetworks.dev.DevGTSupport.place(world, player, macerator, ox + 5, oy, oz);
        TileEntity c1 = sonar.fluxnetworks.dev.DevGTSupport.place(world, player, cable, ox + 5, oy + 1, oz);
        report.add("INFO gt cable 1 " + sonar.fluxnetworks.dev.DevGTSupport.connect(c1, net.minecraftforge.common.util.ForgeDirection.UP, net.minecraftforge.common.util.ForgeDirection.DOWN));
        join(player, place(world, RegistryBlocks.FLUX_POINT, 0, ox + 5, oy + 2, oz), a);
        // a GT source: TecTech debug generator (32 V, 1 A) facing down -> tin cable -> plug of network B
        join(player, place(world, RegistryBlocks.FLUX_PLUG, 0, ox + 8, oy, oz), b);
        int diesel = sonar.fluxnetworks.dev.DevGTSupport.findMetaTile("basicgenerator.diesel.tier.01");
        TileEntity generator = sonar.fluxnetworks.dev.DevGTSupport.place(world, player, diesel, ox + 8, oy + 2, oz);
        report.add("INFO gt generator " + diesel + " " + sonar.fluxnetworks.dev.DevGTSupport.fuelGenerator(generator, net.minecraftforge.common.util.ForgeDirection.DOWN));
        sonar.fluxnetworks.dev.DevGTSupport.place(world, player, cable, ox + 8, oy + 1, oz);
        join(player, place(world, RegistryBlocks.FLUX_POINT, 0, ox + 10, oy, oz), b);
        place(world, DevRegistry.devEnergy, 1, ox + 11, oy, oz);
        view(ox + 3.5, oy, oz - 3.5, 0, 25);
    }

    private static int gtNetwork(EntityPlayerMP player, String name) {
        PacketGeneralHandler.handleCreateNetworkPacket(player, PacketGeneralHandler.getCreateNetworkPacket(name, 0x609732, SecurityType.PUBLIC, EnergyType.RF, ""));
        int id = -1;
        for (IFluxNetwork network : FluxNetworkCache.instance.getAllNetworks()) {
            if (network.getNetworkName().equals(name)) {
                id = Math.max(id, network.getNetworkID());
            }
        }
        return id;
    }

    private static void join(EntityPlayerMP player, TileFluxCore tile, int id) {
        PacketTileHandler.handleSetNetworkPacket(tile, player, PacketTileHandler.getSetNetworkPacket(id, ""));
    }

    /** builds the showcase in front of the player and joins everything to one network */
    private void buildShowcase() {
        EntityPlayerMP player = serverPlayer();
        WorldServer world = (WorldServer) player.worldObj;
        ox = (int) Math.floor(player.posX);
        oy = (int) Math.floor(player.posY);
        oz = (int) Math.floor(player.posZ) + 4;
        for (int x = ox - 6; x <= ox + 6; x++) {
            for (int y = oy; y <= oy + 3; y++) {
                for (int z = oz - 1; z <= oz + 5; z++) {
                    world.setBlockToAir(x, y, z);
                }
            }
        }
        PacketGeneralHandler.handleCreateNetworkPacket(player, PacketGeneralHandler.getCreateNetworkPacket("Flux Showcase", 0xaa3939, SecurityType.PUBLIC, EnergyType.RF, ""));
        int id = -1;
        for (IFluxNetwork network : FluxNetworkCache.instance.getAllNetworks()) {
            if (network.getNetworkName().equals("Flux Showcase")) {
                id = Math.max(id, network.getNetworkID());
            }
        }
        report.add("INFO showcase network id " + id);
        List<TileFluxCore> devices = new ArrayList<>();
        // row 1: source + plug, point feeding sinks on three sides, controller
        place(world, DevRegistry.devEnergy, 0, ox - 4, oy, oz);
        devices.add(place(world, RegistryBlocks.FLUX_PLUG, 0, ox - 3, oy, oz));
        plugPos = new int[]{ox - 3, oy, oz};
        devices.add(place(world, RegistryBlocks.FLUX_POINT, 0, ox, oy, oz));
        place(world, DevRegistry.devEnergy, 1, ox + 1, oy, oz);
        place(world, DevRegistry.devEnergy, 1, ox, oy + 1, oz);
        place(world, DevRegistry.devEnergy, 1, ox, oy, oz + 1);
        devices.add(place(world, RegistryBlocks.FLUX_CONTROLLER, 0, ox + 3, oy, oz));
        // row 2: the three storages (connected) and one storage and one plug without network
        devices.add(place(world, RegistryBlocks.FLUX_STORAGE_1, 0, ox - 2, oy, oz + 3));
        devices.add(place(world, RegistryBlocks.FLUX_STORAGE_2, 0, ox, oy, oz + 3));
        devices.add(place(world, RegistryBlocks.FLUX_STORAGE_3, 0, ox + 2, oy, oz + 3));
        place(world, RegistryBlocks.FLUX_STORAGE_1, 0, ox + 4, oy, oz + 3);
        place(world, RegistryBlocks.FLUX_PLUG, 0, ox - 5, oy, oz + 3);
        place(world, RegistryBlocks.FLUX_BLOCK, 0, ox - 4, oy, oz + 3);
        TileDevRFSource source = (TileDevRFSource) world.getTileEntity(ox - 4, oy, oz);
        source.rate = 50000;
        for (int[] pos : new int[][]{{ox + 1, oy, oz}, {ox, oy + 1, oz}, {ox, oy, oz + 1}}) {
            ((TileDevRFSink) world.getTileEntity(pos[0], pos[1], pos[2])).rate = 2000;
        }
        // half-filled storages show their energy level
        ((TileFluxStorage) devices.get(3)).getTransferHandler().addToBuffer(500000);
        ((TileFluxStorage) devices.get(4)).getTransferHandler().addToBuffer(2000000);
        ((TileFluxStorage) devices.get(5)).getTransferHandler().addToBuffer(100000000);
        devices.get(0).customName = "Showcase Plug";
        for (TileFluxCore device : devices) {
            PacketTileHandler.handleSetNetworkPacket(device, player, PacketTileHandler.getSetNetworkPacket(id, ""));
        }
        // stand back and look at the rows
        view(ox + 0.5, oy, oz - 4.5, 0, 25);
    }

    private static TileFluxCore place(WorldServer world, Block block, int meta, int x, int y, int z) {
        world.setBlock(x, y, z, block, meta, 3);
        return world.getTileEntity(x, y, z) instanceof TileFluxCore ? (TileFluxCore) world.getTileEntity(x, y, z) : null;
    }

    private void hold(ItemStack stack) {
        EntityPlayerMP player = serverPlayer();
        player.inventory.currentItem = 0;
        player.inventory.setInventorySlotContents(0, stack);
        player.inventoryContainer.detectAndSendChanges();
    }

    private void fillInventory() {
        EntityPlayerMP player = serverPlayer();
        Object[] items = {RegistryItems.FLUX, RegistryItems.FLUX_CORE, RegistryItems.FLUX_CONFIGURATOR, RegistryItems.ADMIN_CONFIGURATOR,
                RegistryBlocks.FLUX_BLOCK, RegistryBlocks.FLUX_PLUG, RegistryBlocks.FLUX_POINT, RegistryBlocks.FLUX_CONTROLLER,
                RegistryBlocks.FLUX_STORAGE_1, RegistryBlocks.FLUX_STORAGE_2, RegistryBlocks.FLUX_STORAGE_3};
        for (int i = 0; i < items.length; i++) {
            ItemStack stack = items[i] instanceof Block ? new ItemStack((Block) items[i]) : new ItemStack((net.minecraft.item.Item) items[i]);
            player.inventory.setInventorySlotContents(9 + i, stack);
        }
        // a dismantled plug and a storage carry their network (tinted) and energy (storage level)
        TileFluxCore plug = (TileFluxCore) player.worldObj.getTileEntity(plugPos[0], plugPos[1], plugPos[2]);
        ItemStack plugItem = new ItemStack(RegistryBlocks.FLUX_PLUG);
        sonar.fluxnetworks.api.utils.NBTUtils.getOrCreateSubCompound(plugItem, sonar.fluxnetworks.common.core.FluxUtils.FLUX_DATA)
                .setInteger(sonar.fluxnetworks.common.data.FluxNetworkData.NETWORK_ID, plug.getNetworkID());
        player.inventory.setInventorySlotContents(1, plugItem);
        ItemStack storageItem = new ItemStack(RegistryBlocks.FLUX_STORAGE_2);
        net.minecraft.nbt.NBTTagCompound data = sonar.fluxnetworks.api.utils.NBTUtils.getOrCreateSubCompound(storageItem, sonar.fluxnetworks.common.core.FluxUtils.FLUX_DATA);
        data.setInteger(sonar.fluxnetworks.common.data.FluxNetworkData.NETWORK_ID, plug.getNetworkID());
        data.setLong("energy", 5000000);
        player.inventory.setInventorySlotContents(2, storageItem);
        player.inventoryContainer.detectAndSendChanges();
    }

    /** teleports the player (server side) and keeps the camera on yaw / pitch */
    private void view(double x, double y, double z, float yaw, float pitch) {
        viewYaw = yaw;
        viewPitch = pitch;
        holdView = true;
        DevServerTasks.submit(() -> serverPlayer().playerNetServerHandler.setPlayerLocation(x, y, z, yaw, pitch));
    }

    //// DRIVER \\\\

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = mc();
        if (!worldLaunched) {
            if (mc.currentScreen instanceof GuiMainMenu) {
                launchFreshWorld(mc);
            }
            return;
        }
        if (mc.thePlayer == null || mc.theWorld == null || pendingScreenshot != null) {
            return;
        }
        // the integrated server pauses when the window loses focus
        if (mc.currentScreen instanceof GuiIngameMenu) {
            mc.displayGuiScreen(null);
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        Step step = steps.poll();
        if (step == null) {
            finish(mc);
            return;
        }
        try {
            if (step.condition != null) {
                if (!step.condition.test(mc)) {
                    step.remainingTicks -= 5;
                    if (step.remainingTicks > 0) {
                        steps.addFirst(step);
                        waitTicks = 5;
                        return;
                    }
                    report.add("FAIL " + step.name + ": timed out (screen " + describe(mc.currentScreen) + ")");
                    waitTicks = step.waitAfter;
                    return;
                }
            } else {
                step.action.run();
            }
            report.add("OK   " + step.name);
        } catch (Throwable t) {
            report.add("FAIL " + step.name + ": " + t);
            FluxNetworks.logger.error("[AutoTest] step failed: " + step.name, t);
        }
        waitTicks = step.waitAfter;
    }

    private static String describe(GuiScreen screen) {
        return screen == null ? "none" : screen.getClass().getSimpleName();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        Minecraft mc = mc();
        if (event.phase == TickEvent.Phase.START) {
            if (holdView && mc.thePlayer != null) {
                mc.thePlayer.rotationYaw = mc.thePlayer.prevRotationYaw = viewYaw;
                mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = viewPitch;
            }
            return;
        }
        if (pendingScreenshot != null) {
            ScreenShotHelper.saveScreenshot(mc.mcDataDir, pendingScreenshot, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            report.add("SHOT screenshots/" + pendingScreenshot);
            pendingScreenshot = null;
        }
    }

    private void launchFreshWorld(Minecraft mc) {
        worldLaunched = true;
        mc.gameSettings.pauseOnLostFocus = false;
        mc.getSaveLoader().flushCache();
        mc.getSaveLoader().deleteWorldDirectory(WORLD_FOLDER);
        WorldSettings settings = new WorldSettings(20261020L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT);
        settings.enableCommands();
        mc.launchIntegratedServer(WORLD_FOLDER, "Flux AutoTest", settings);
        waitTicks = 60;
        report.add("OK   launch world " + WORLD_FOLDER);
    }

    private void finish(Minecraft mc) {
        FMLCommonHandler.instance().bus().unregister(this);
        File dir = new File(mc.mcDataDir, "flux-autotest");
        dir.mkdirs();
        long failed = report.stream().filter(s -> s.startsWith("FAIL")).count();
        report.add("result " + (failed == 0 ? "PASS" : "FAIL (" + failed + " failed steps)"));
        try {
            Files.write(new File(dir, scenario + "-report.txt").toPath(), report, StandardCharsets.UTF_8);
        } catch (IOException e) {
            FluxNetworks.logger.error("[AutoTest] could not write the report", e);
        }
        if (exitWhenDone) {
            mc.shutdown();
        }
    }
}

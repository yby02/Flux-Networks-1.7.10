package sonar.fluxnetworks.common;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLInterModComms;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import sonar.fluxnetworks.dev.DevMode;
import sonar.fluxnetworks.dev.DevRegistry;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.registry.EntityRegistry;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.apache.commons.lang3.tuple.Pair;
import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.gui.EnumFeedbackInfo;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.utils.NBTType;
import sonar.fluxnetworks.common.capabilities.DefaultSuperAdmin;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.common.connection.FluxNetworkInvalid;
import sonar.fluxnetworks.common.core.EntityFireItem;
import sonar.fluxnetworks.common.data.FluxChunkManager;
import sonar.fluxnetworks.common.event.FluxConnectionEvent;
import sonar.fluxnetworks.common.handler.CapabilityHandler;
import sonar.fluxnetworks.common.handler.GuiHandler;
import sonar.fluxnetworks.common.handler.PacketHandler;
import sonar.fluxnetworks.common.handler.TileEntityHandler;
import sonar.fluxnetworks.common.integration.MekanismIntegration;
import sonar.fluxnetworks.common.integration.oc.OCIntegration;
import sonar.fluxnetworks.common.network.PacketNetworkUpdate;
import sonar.fluxnetworks.common.network.PacketSuperAdmin;
import sonar.fluxnetworks.common.registry.RegistryBlocks;
import sonar.fluxnetworks.common.registry.RegistryItems;
import sonar.fluxnetworks.common.registry.RegistryRecipes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CommonProxy {

    public boolean baublesLoaded;
    public boolean ocLoaded;
    public boolean ic2Loaded;

    public int admin_viewing_network_id = -1;
    public boolean detailed_network_view;
    public IFluxNetwork admin_viewing_network = FluxNetworkInvalid.instance;

    public void preInit(FMLPreInitializationEvent event) {
        // 1.7.10 has two event buses: game events (interaction, entities) on Forge's, tick / player login on FML's
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
        PacketHandler.registerMessages();
        this.ic2Loaded = Loader.isModLoaded("IC2");
        this.ocLoaded = Loader.isModLoaded("OpenComputers");
        this.baublesLoaded = Loader.isModLoaded("Baubles") || Loader.isModLoaded("Baubles|Expanded");
        TileEntityHandler.registerEnergyHandler();
        FluxConfig.init(event.getModConfigurationDirectory());
        RegistryBlocks.register();
        RegistryItems.register();
        TileEntityHandler.registerTileEntity();
        EntityRegistry.registerModEntity(EntityFireItem.class, "Flux", 0, FluxNetworks.instance, 64, 10, true);
        if (Loader.isModLoaded("Mekanism")) {
            MekanismIntegration.preInit();
        }
        if (DevMode.isEnabled()) {
            DevRegistry.preInit();
        }
    }

    public void serverStarting(FMLServerStartingEvent event) {
        if (DevMode.isEnabled()) {
            DevRegistry.serverStarting(event);
        }
    }

    public void init(FMLInitializationEvent event) {
        NetworkRegistry.INSTANCE.registerGuiHandler(FluxNetworks.instance, new GuiHandler());
        RegistryRecipes.registerRecipes();
        MinecraftForge.EVENT_BUS.register(new CapabilityHandler());
        // 1.12.2 registers The One Probe here; in 1.7.10 the same information is shown through Waila
        // by name: referencing the class would load the Waila API interfaces
        FMLInterModComms.sendMessage("Waila", "register", "sonar.fluxnetworks.common.integration.WailaIntegration.callbackRegister");
        if (ocLoaded) {
            OCIntegration.init();
        }
    }

    public void postInit(FMLPostInitializationEvent event) {
        ForgeChunkManager.setForcedChunkLoadingCallback(FluxNetworks.instance, FluxChunkManager::callback);
    }

    public void onServerStarted() {

    }

    public void onServerStopped() {
        FluxNetworkCache.instance.clearNetworks();
        FluxChunkManager.clear();
    }

    public static CreativeTabs creativeTabs = new CreativeTabs(FluxNetworks.MODID) {

        @Override
        public Item getTabIconItem() {
            return Item.getItemFromBlock(RegistryBlocks.FLUX_PLUG);
        }
    };

    /**
     * The Flux recipe: drop redstone on obsidian placed one block above bedrock and left click the obsidian.
     */
    @SubscribeEvent(receiveCanceled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.LEFT_CLICK_BLOCK) {
            return;
        }
        World world = event.world;
        if (world.isRemote || !FluxConfig.enableFluxRecipe) {
            return;
        }
        int x = event.x, y = event.y, z = event.z;
        if (world.getBlock(x, y, z) == Blocks.obsidian && world.getBlock(x, y - 2, z) == Blocks.bedrock) {
            @SuppressWarnings("unchecked")
            List<EntityItem> entities = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(x, y - 1, z, x + 1, y, z + 1));
            if (entities.isEmpty())
                return;
            List<EntityItem> s = new ArrayList<>();
            int count = 0;
            for (EntityItem e : entities) {
                ItemStack item = e.getEntityItem();
                if (item != null && item.getItem() == Items.redstone) {
                    s.add(e);
                    count += item.stackSize;
                }
            }
            if (s.isEmpty())
                return;
            ItemStack stack = new ItemStack(RegistryItems.FLUX, count);
            s.forEach(Entity::setDead);
            world.setBlockToAir(x, y, z);
            world.spawnEntityInWorld(new EntityItem(world, x + 0.5, y, z + 0.5, stack));
            world.setBlock(x, y - 1, z, Blocks.obsidian);
            world.playSoundEffect(x + 0.5, y + 0.5, z + 0.5, "random.explode", 1.0f, 1.0f);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityAdded(EntityJoinWorldEvent event) {
        if (!FluxConfig.enableFluxRecipe || !FluxConfig.enableOldRecipe || event.world.isRemote) {
            return;
        }
        final Entity entity = event.entity;
        if (entity instanceof EntityItem && !(entity instanceof EntityFireItem)) {
            EntityItem entityItem = (EntityItem) entity;
            ItemStack stack = entityItem.getEntityItem();
            if (stack != null && stack.getItem() == Items.redstone) {
                EntityFireItem newEntity = new EntityFireItem(entityItem);
                entityItem.setDead();
                // spawnEntityInWorld fires this event again, which EntityFireItem passes through
                event.world.spawnEntityInWorld(newEntity);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            for (IFluxNetwork network : FluxNetworkCache.instance.getAllNetworks()) {
                network.onEndServerTick();
            }
        }
    }

    @SubscribeEvent
    public void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        EntityPlayer player = event.player;
        if (!player.worldObj.isRemote) {
            PacketHandler.network.sendTo(new PacketNetworkUpdate.NetworkUpdateMessage(new ArrayList<>(FluxNetworkCache.instance.getAllNetworks()), NBTType.NETWORK_GENERAL), (EntityPlayerMP) player);
            PacketHandler.network.sendTo(new PacketSuperAdmin.SuperAdminMessage(DefaultSuperAdmin.isPlayerSuperAdmin(player)), (EntityPlayerMP) player);
        }
    }

    @SubscribeEvent
    public void onFluxConnected(FluxConnectionEvent.Connected event) {
        if (!event.flux.getFluxWorld().isRemote) {
            event.flux.connect(event.network);
        }
    }

    @SubscribeEvent
    public void onFluxDisconnect(FluxConnectionEvent.Disconnected event) {
        if (!event.flux.getFluxWorld().isRemote) {
            event.flux.disconnect(event.network);
        }
    }

    public EnumFeedbackInfo getFeedback(boolean operation) {
        return null;
    }

    public void setFeedback(EnumFeedbackInfo info, boolean operation) {}

    public void receiveColorCache(Map<Integer, Pair<Integer, String>> cache) {}

    public EntityPlayer getPlayer(MessageContext ctx) {
        return ctx.getServerHandler().playerEntity;
    }
}

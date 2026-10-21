package sonar.fluxnetworks.client;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.TextureStitchEvent;
import org.apache.commons.lang3.tuple.Pair;
import sonar.fluxnetworks.api.gui.EnumFeedbackInfo;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.client.render.FluxBlockRenderer;
import sonar.fluxnetworks.client.render.FluxDeviceModels;
import sonar.fluxnetworks.client.render.FluxItemRenderer;
import sonar.fluxnetworks.client.render.TileFluxStorageRenderer;
import sonar.fluxnetworks.common.CommonProxy;
import sonar.fluxnetworks.common.block.BlockFluxCore;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.common.handler.LocalizationHandler;
import sonar.fluxnetworks.common.registry.RegistryBlocks;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;
import sonar.fluxnetworks.dev.DevMode;
import sonar.fluxnetworks.dev.client.DevClientAutomation;

import java.util.Map;

public class ClientProxy extends CommonProxy {

    private LocalizationHandler localizationHandler = new LocalizationHandler();
    private EnumFeedbackInfo feedbackInfo = EnumFeedbackInfo.NONE; // Text message.
    private EnumFeedbackInfo feedbackInfoSuccess = EnumFeedbackInfo.NONE; // Special operation.
    private int feedbackTimer = 0;

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        // the block renderer id must be known before the first chunk is drawn
        BlockFluxCore.renderType = RenderingRegistry.getNextAvailableRenderId();
        RenderingRegistry.registerBlockHandler(new FluxBlockRenderer(BlockFluxCore.renderType));
        IResourceManager manager = Minecraft.getMinecraft().getResourceManager();
        if (manager instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) manager).registerReloadListener(localizationHandler);
        }
        // texture stitching is a Forge bus event (the proxy itself is registered on both buses by CommonProxy)
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        localizationHandler.add(FluxTranslate.INSTANCE);
        ClientRegistry.bindTileEntitySpecialRenderer(TileFluxStorage.class, new TileFluxStorageRenderer());
        FluxItemRenderer itemRenderer = new FluxItemRenderer();
        for (Block block : RegistryBlocks.BLOCKS) {
            if (block instanceof BlockFluxCore) {
                MinecraftForgeClient.registerItemRenderer(Item.getItemFromBlock(block), itemRenderer);
            }
        }
        if (DevMode.isEnabled()) {
            DevClientAutomation.start();
        }
    }

    @SubscribeEvent
    public void onTextureStitch(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() == 0) {
            FluxDeviceModels.registerIcons(event.map);
        }
    }

    @Override
    public void onServerStopped() {
        super.onServerStopped();
        FluxColorHandler.reset();
        FluxNetworkCache.instance.clearClientCache();
    }

    @SubscribeEvent
    public void clientFlux(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        onServerStopped(); //FMLServerStoppedEvent is not fired on the client side when disconnecting from a server
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        FluxColorHandler.sendRequests();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            if (feedbackInfo.hasFeedback()) {
                feedbackTimer++;
                if (feedbackTimer >= 60) {
                    feedbackTimer = 0;
                    setFeedback(EnumFeedbackInfo.NONE, false);
                }
            }
        }
    }

    @Override
    public EnumFeedbackInfo getFeedback(boolean operation) {
        return operation ? feedbackInfoSuccess : feedbackInfo;
    }

    @Override
    public void setFeedback(EnumFeedbackInfo info, boolean operation) {
        if (operation) {
            this.feedbackInfoSuccess = info;
        } else {
            this.feedbackInfo = info;
        }
        feedbackTimer = 0;
    }

    @Override
    public void receiveColorCache(Map<Integer, Pair<Integer, String>> cache) {
        FluxColorHandler.receiveCache(cache);
    }

    @Override
    public EntityPlayer getPlayer(MessageContext ctx) {
        return ctx.side.isServer() ? super.getPlayer(ctx) : Minecraft.getMinecraft().thePlayer;
    }
}

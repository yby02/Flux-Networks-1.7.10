package sonar.fluxnetworks.common.item;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.network.INetworkConnector;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.utils.FluxConfigurationType;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.client.FluxColorHandler;
import sonar.fluxnetworks.common.block.BlockFluxCore;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;

import java.util.List;

public class ItemConfigurator extends ItemCore {

    /** layer1 is tinted with the network colour (1.12.2's tintindex 1) */
    @SideOnly(Side.CLIENT)
    private IIcon overlay;

    public ItemConfigurator() {
        super("FluxConfigurator", "flux_configurator_layer0");
    }

    public ItemConfigurator(String name, String texture) {
        super(name, texture);
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World worldIn, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        if (worldIn.isRemote) {
            return true;
        }
        TileEntity tile = worldIn.getTileEntity(x, y, z);
        if (tile instanceof TileFluxCore) {
            TileFluxCore fluxCore = (TileFluxCore) tile;
            if (!fluxCore.canAccess(player)) {
                BlockFluxCore.sendDeniedMessage(player, FluxTranslate.ACCESS_DENIED_KEY);
                return false;
            }
            if (player.isSneaking()) {
                stack.setTagInfo(FluxUtils.CONFIGS_TAG, fluxCore.copyConfiguration(new NBTTagCompound()));
                player.addChatComponentMessage(new ChatComponentText("Copied Configuration"));
            } else {
                NBTTagCompound configs = NBTUtils.getOrCreateSubCompound(stack, FluxUtils.CONFIGS_TAG);
                if (!configs.hasNoTags()) {
                    fluxCore.pasteConfiguration(configs);
                    player.addChatComponentMessage(new ChatComponentText("Pasted Configuration"));
                }
            }
            return true;
        }
        player.openGui(FluxNetworks.instance, 1, worldIn, 0, 0, 0);
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World worldIn, EntityPlayer playerIn) {
        if (!worldIn.isRemote) {
            playerIn.openGui(FluxNetworks.instance, 1, worldIn, 0, 0, 0);
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.CONFIGS_TAG);
        if (tag != null) {
            tooltip.add(FluxTranslate.NETWORK_FULL_NAME.t() + ": " + EnumChatFormatting.WHITE + FluxColorHandler.getOrRequestNetworkName(tag.getInteger(FluxConfigurationType.NETWORK.getNBTName())));
        }
        super.addInformation(stack, player, tooltip, advanced);
    }

    //// RENDERING (1.12.2: item model with two layers + IItemColor) \\\\

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        super.registerIcons(register);
        overlay = register.registerIcon(FluxNetworks.MODID + ":flux_configurator_layer1");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean requiresMultipleRenderPasses() {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamageForRenderPass(int damage, int pass) {
        return pass == 1 ? overlay : itemIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int pass) {
        return pass == 1 ? FluxColorHandler.colorMultiplierForConfigurator(stack) : 0xffffff;
    }

    public static class NetworkConnector implements INetworkConnector {

        public ItemStack stack;
        public int networkID;
        public IFluxNetwork network;

        public NetworkConnector(ItemStack stack, int networkID, IFluxNetwork network) {
            this.stack = stack;
            this.networkID = networkID;
            this.network = network;
        }

        @Override
        public int getNetworkID() {
            return networkID;
        }

        @Override
        public IFluxNetwork getNetwork() {
            return network;
        }

        @Override
        public void open(EntityPlayer player) {

        }

        @Override
        public void close(EntityPlayer player) {

        }
    }

    public static NetworkConnector getNetworkConnector(ItemStack stack, World world) {
        NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.CONFIGS_TAG);
        int networkID = tag != null ? tag.getInteger(FluxConfigurationType.NETWORK.getNBTName()) : -1;
        IFluxNetwork network = world.isRemote ? FluxNetworkCache.instance.getClientNetwork(networkID) : FluxNetworkCache.instance.getNetwork(networkID);
        return new NetworkConnector(stack, networkID, network);
    }
}

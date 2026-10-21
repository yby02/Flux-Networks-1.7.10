package sonar.fluxnetworks.common.integration;

import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.IWailaRegistrar;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.api.network.ConnectionType;
import sonar.fluxnetworks.api.tiles.IFluxConnector;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.utils.EnergyType;
import sonar.fluxnetworks.common.block.BlockFluxCore;
import sonar.fluxnetworks.common.core.FluxUtils;

import java.text.NumberFormat;
import java.util.List;

/**
 * Waila tooltip of flux devices; replaces 1.12.2's The One Probe provider and shows the same lines
 * (the "One Probe" options in the config apply to it). Live values come from the server through getNBTData.
 * Registered through IMC by name, so the class is only loaded when Waila is present.
 */
public class WailaIntegration implements IWailaDataProvider {

    private static final String TAG = "fluxWaila";

    public static void callbackRegister(IWailaRegistrar registrar) {
        WailaIntegration provider = new WailaIntegration();
        registrar.registerStackProvider(provider, BlockFluxCore.class);
        registrar.registerBodyProvider(provider, BlockFluxCore.class);
        registrar.registerNBTProvider(provider, BlockFluxCore.class);
    }

    @Override
    public NBTTagCompound getNBTData(EntityPlayerMP player, TileEntity te, NBTTagCompound tag, World world, int x, int y, int z) {
        if (te instanceof IFluxConnector) {
            IFluxConnector flux = (IFluxConnector) te;
            NBTTagCompound data = new NBTTagCompound();
            data.setString("network", flux.getNetwork().isInvalid() ? "" : flux.getNetwork().getNetworkName());
            data.setInteger("type", flux.getConnectionType().ordinal());
            data.setLong("change", flux.getTransferChange());
            data.setLong("buffer", flux.getTransferBuffer());
            data.setLong("limit", flux.getRawLimit());
            data.setBoolean("dLimit", flux.getDisableLimit());
            data.setInteger("priority", flux.getRawPriority());
            data.setBoolean("surge", flux.getSurgeMode());
            data.setBoolean("forced", flux.isForcedLoading());
            data.setString("name", flux.getCustomName());
            tag.setTag(TAG, data);
        }
        return tag;
    }

    /** the device item with its custom name (1.12.2 IBlockDisplayOverride) */
    @Override
    public ItemStack getWailaStack(IWailaDataAccessor accessor, IWailaConfigHandler config) {
        TileEntity tile = accessor.getTileEntity();
        if (tile instanceof IFluxConnector) {
            IFluxConnector flux = (IFluxConnector) tile;
            ItemStack display = flux.getDisplayStack();
            if (display != null) {
                ItemStack stack = display.copy();
                NBTTagCompound data = accessor.getNBTData() == null ? null : accessor.getNBTData().getCompoundTag(TAG);
                String name = data != null && data.hasKey("name") ? data.getString("name") : flux.getCustomName();
                if (name != null && !name.isEmpty()) {
                    stack.setStackDisplayName(name);
                }
                return stack;
            }
        }
        return null;
    }

    @Override
    public List<String> getWailaHead(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        return currenttip;
    }

    @Override
    public List<String> getWailaBody(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        if (!(FluxConfig.enableOneProbeBasicInfo || FluxConfig.enableOneProbeAdvancedInfo)) {
            return currenttip;
        }
        TileEntity tile = accessor.getTileEntity();
        if (!(tile instanceof IFluxConnector)) {
            return currenttip;
        }
        IFluxConnector flux = (IFluxConnector) tile;
        NBTTagCompound nbt = accessor.getNBTData();
        NBTTagCompound data = nbt != null && nbt.hasKey(TAG) ? nbt.getCompoundTag(TAG) : null;

        // without Waila on the server the client tile values are used (they may lag behind)
        String network = data != null ? data.getString("network") : (flux.getNetworkID() == -1 ? "" : null);
        ConnectionType type = data != null ? ConnectionType.values()[data.getInteger("type")] : flux.getConnectionType();
        long change = data != null ? data.getLong("change") : flux.getTransferChange();
        long buffer = data != null ? data.getLong("buffer") : flux.getTransferBuffer();
        long limit = data != null ? data.getLong("limit") : flux.getRawLimit();
        boolean disableLimit = data != null ? data.getBoolean("dLimit") : flux.getDisableLimit();
        int priority = data != null ? data.getInteger("priority") : flux.getRawPriority();
        boolean surge = data != null ? data.getBoolean("surge") : flux.getSurgeMode();
        boolean forced = data != null ? data.getBoolean("forced") : flux.isForcedLoading();
        boolean sneaking = accessor.getPlayer().isSneaking();

        if (FluxConfig.enableOneProbeBasicInfo) {
            if (network == null) {
                network = sonar.fluxnetworks.common.connection.FluxNetworkCache.instance.getClientNetwork(flux.getNetworkID()).getNetworkName();
            }
            currenttip.add(EnumChatFormatting.AQUA + (network.isEmpty() ? FluxTranslate.ERROR_NO_SELECTED.t() : network));
            currenttip.add(FluxUtils.getTransferInfo(type, EnergyType.RF, change));
            String label = type.isStorage() ? FluxTranslate.ENERGY_STORED.t() : FluxTranslate.INTERNAL_BUFFER.t();
            if (sneaking) {
                currenttip.add(label + ": " + EnumChatFormatting.GREEN + NumberFormat.getInstance().format(buffer) + "RF");
            } else {
                currenttip.add(label + ": " + EnumChatFormatting.GREEN + FluxUtils.format(buffer, FluxUtils.TypeNumberFormat.COMPACT, "RF"));
            }
        }
        if (FluxConfig.enableOneProbeAdvancedInfo && (!FluxConfig.enableOneProbeSneaking || sneaking)) {
            currenttip.add(FluxTranslate.TRANSFER_LIMIT.t() + ": " + EnumChatFormatting.GREEN + (disableLimit ? FluxTranslate.UNLIMITED.t() : limit));
            currenttip.add(FluxTranslate.PRIORITY.t() + ": " + EnumChatFormatting.GREEN + (surge ? FluxTranslate.SURGE.t() : priority));
            if (forced) {
                currenttip.add(EnumChatFormatting.GOLD + FluxTranslate.FORCED_LOADING.t());
            }
        }
        return currenttip;
    }

    @Override
    public List<String> getWailaTail(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        return currenttip;
    }
}

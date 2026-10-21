package sonar.fluxnetworks.common.item;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.utils.EnergyType;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.client.FluxColorHandler;
import sonar.fluxnetworks.common.block.BlockCore;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.data.FluxNetworkData;

import java.text.NumberFormat;
import java.util.List;

public class ItemFluxConnector extends ItemBlock {

    public static String CUSTOM_NAME = "customName";
    public static String PRIORITY = "priority";
    public static String SURGE_MODE = "surgeMode";
    public static String LIMIT = "limit";
    public static String DISABLE_LIMIT = "disableLimit";

    public ItemFluxConnector(Block block) {
        super(block);
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.FLUX_DATA);
        if (tag != null && tag.hasKey(CUSTOM_NAME)) {
            return tag.getString(CUSTOM_NAME);
        }
        return super.getItemStackDisplayName(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.FLUX_DATA);
        if (tag != null) {
            tooltip.add(FluxTranslate.NETWORK_FULL_NAME.t() + ": " + EnumChatFormatting.WHITE + FluxColorHandler.getOrRequestNetworkName(tag.getInteger(FluxNetworkData.NETWORK_ID)));
            tooltip.add(FluxTranslate.TRANSFER_LIMIT.t() + ": " + EnumChatFormatting.WHITE + FluxUtils.format(tag.getLong(LIMIT), FluxUtils.TypeNumberFormat.COMMAS, EnergyType.RF.getStorageSuffix()));
            tooltip.add(FluxTranslate.PRIORITY.t() + ": " + EnumChatFormatting.WHITE + tag.getInteger(PRIORITY));
            if (tag.hasKey("energy")) {
                tooltip.add(FluxTranslate.ENERGY_STORED.t() + ": " + EnumChatFormatting.WHITE + NumberFormat.getInstance().format(tag.getLong("energy")) + "RF");
            } else {
                tooltip.add(FluxTranslate.INTERNAL_BUFFER.t() + ": " + EnumChatFormatting.WHITE + FluxUtils.format(tag.getLong("buffer"), FluxUtils.TypeNumberFormat.COMMAS, "RF"));
            }
        }
        // 1.12.2 Block#addInformation (the device description) comes after the item's own lines
        Block block = Block.getBlockFromItem(this);
        if (block instanceof BlockCore) {
            ((BlockCore) block).addInformation(stack, tooltip);
        }
        super.addInformation(stack, player, tooltip, advanced);
    }
}

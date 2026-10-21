package sonar.fluxnetworks.common.handler;

import cpw.mods.fml.common.network.IGuiHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import sonar.fluxnetworks.client.gui.GuiFluxAdminHome;
import sonar.fluxnetworks.client.gui.GuiFluxConfiguratorHome;
import sonar.fluxnetworks.client.gui.GuiFluxConnectorHome;
import sonar.fluxnetworks.common.core.ContainerCore;
import sonar.fluxnetworks.common.item.ItemAdminConfigurator;
import sonar.fluxnetworks.common.item.ItemConfigurator;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;

public class GuiHandler implements IGuiHandler {

    @Override
    public Object getServerGuiElement(int ID, EntityPlayer player, World world, int x, int y, int z) {
        if (ID == 0) { // TILE
            TileEntity tile = world.getTileEntity(x, y, z);
            if (tile instanceof TileFluxCore) {
                return new ContainerCore(player, (TileFluxCore) tile);
            }
        }
        if (ID == 1) { //ITEM
            ItemStack stack = player.getCurrentEquippedItem();
            if (stack != null && stack.getItem() instanceof ItemAdminConfigurator) {
                return new ContainerCore(player, ItemAdminConfigurator.getAdminConnector());
            }
            if (stack != null && stack.getItem() instanceof ItemConfigurator) {
                return new ContainerCore(player, ItemConfigurator.getNetworkConnector(stack, world));
            }
        }
        return null;
    }

    @Override
    public Object getClientGuiElement(int ID, EntityPlayer player, World world, int x, int y, int z) {
        if (ID == 0) {
            TileEntity tile = world.getTileEntity(x, y, z);
            if (tile instanceof TileFluxCore) {
                return new GuiFluxConnectorHome(player, (TileFluxCore) tile);
            }
        }
        if (ID == 1) {
            ItemStack stack = player.getCurrentEquippedItem();
            if (stack != null && stack.getItem() instanceof ItemAdminConfigurator) {
                return new GuiFluxAdminHome(player, ItemAdminConfigurator.getAdminConnector());
            }
            if (stack != null && stack.getItem() instanceof ItemConfigurator) {
                return new GuiFluxConfiguratorHome(player, ItemConfigurator.getNetworkConnector(stack, world));
            }
        }
        return null;
    }
}

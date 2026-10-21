package sonar.fluxnetworks.common.connection.transfer;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.api.energy.ITileEnergyHandler;

import javax.annotation.Nonnull;

public class ConnectionTransfer {

    private final ITileEnergyHandler energyHandler;
    private final TileEntity tile;
    private final ForgeDirection side;
    private final ItemStack displayStack;

    public long outbound;
    public long inbound;

    public ConnectionTransfer(ITileEnergyHandler energyHandler, @Nonnull TileEntity tile, @Nonnull ForgeDirection dir) {
        this.energyHandler = energyHandler;
        this.tile = tile;
        this.side = dir.getOpposite(); // the tile is on our north side, we charge it from its south side
        this.displayStack = createDisplayStack(tile);
    }

    /** 1.7.10: blocks without an item form would produce an ItemStack with a null item */
    private static ItemStack createDisplayStack(TileEntity tile) {
        Block block = tile.getBlockType();
        if (block == null || Item.getItemFromBlock(block) == null) {
            return null;
        }
        return new ItemStack(block, 1, block.damageDropped(tile.getBlockMetadata()));
    }

    public long sendToTile(long amount, boolean simulate) {
        if (energyHandler.canAddEnergy(tile, side)) {
            long added = energyHandler.addEnergy(amount, tile, side, simulate);
            if (!simulate) {
                inbound += added;
            }
            return added;
        }
        return 0;
    }

    public void onEnergyReceived(long amount) {
        outbound += amount;
    }

    public void onCycleStart() {
        outbound = 0;
        inbound = 0;
    }

    public TileEntity getTile() {
        return tile;
    }

    public ItemStack getDisplayStack() {
        return displayStack;
    }
}

package sonar.fluxnetworks.api.energy;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import javax.annotation.Nonnull;

public interface ITileEnergyHandler {

    boolean hasCapability(@Nonnull TileEntity tile, ForgeDirection side);

    boolean canAddEnergy(@Nonnull TileEntity tile, ForgeDirection side);

    boolean canRemoveEnergy(@Nonnull TileEntity tile, ForgeDirection side);

    long addEnergy(long amount, @Nonnull TileEntity tile, ForgeDirection side, boolean simulate);

    long removeEnergy(long amount, @Nonnull TileEntity tile, ForgeDirection side);
}

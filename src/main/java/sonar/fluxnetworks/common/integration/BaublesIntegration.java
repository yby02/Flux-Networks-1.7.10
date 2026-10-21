package sonar.fluxnetworks.common.integration;

import baubles.api.BaublesApi;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;

import javax.annotation.Nullable;

/**
 * Only loaded when Baubles (or Baubles-Expanded) is installed.
 */
public final class BaublesIntegration {

    private BaublesIntegration() {}

    @Nullable
    public static IInventory getBaubles(EntityPlayer player) {
        return BaublesApi.getBaubles(player);
    }
}

package sonar.fluxnetworks.common.handler;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import sonar.fluxnetworks.api.network.ISuperAdmin;
import sonar.fluxnetworks.common.capabilities.DefaultSuperAdmin;

/**
 * Replaces 1.12.2's AttachCapabilitiesEvent: attaches the super admin property to every player.
 * Registered on the Forge event bus.
 */
public class CapabilityHandler {

    @SubscribeEvent
    public void onEntityConstructing(EntityEvent.EntityConstructing event) {
        if (event.entity instanceof EntityPlayer && event.entity.getExtendedProperties(DefaultSuperAdmin.ID) == null) {
            event.entity.registerExtendedProperties(DefaultSuperAdmin.ID, new DefaultSuperAdmin());
        }
    }

    /**
     * The player entity is recreated on respawn and when returning from the End; keep the flag so that
     * the server state stays in sync with the client, which only learns about it on login.
     */
    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        ISuperAdmin oldSA = DefaultSuperAdmin.get(event.original);
        ISuperAdmin newSA = DefaultSuperAdmin.get(event.entityPlayer);
        if (oldSA != null && newSA != null) {
            newSA.readFromNBT(oldSA.writeToNBT(new NBTTagCompound()));
        }
    }
}

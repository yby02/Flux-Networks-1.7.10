package sonar.fluxnetworks.common.capabilities;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.IExtendedEntityProperties;
import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.api.network.ISuperAdmin;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;

import javax.annotation.Nullable;

/**
 * Super admin flag of a player. 1.7.10 has no capabilities, so this is an IExtendedEntityProperties
 * attached to every player (see CapabilityHandler); the NBT layout ("SA" inside the property tag) matches 1.12.2.
 */
public class DefaultSuperAdmin implements ISuperAdmin, IExtendedEntityProperties {

    public static final String ID = "fluxnetworks:SuperAdmin";

    /** any name that EntityPlayerMP#canCommandSenderUseCommand treats as an ordinary op command */
    private static final String PERMISSION_NODE = "fluxnetworks";

    private boolean SA = false;

    @Override
    public void changePermission() {
        SA = !SA;
    }

    @Override
    public boolean getPermission() {
        return SA;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setBoolean("SA", SA);
        return nbt;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        SA = nbt.getBoolean("SA");
    }

    @Override
    public void saveNBTData(NBTTagCompound compound) {
        compound.setTag(ID, writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void loadNBTData(NBTTagCompound compound) {
        readFromNBT(compound.getCompoundTag(ID));
    }

    @Override
    public void init(Entity entity, World world) {

    }

    @Nullable
    public static ISuperAdmin get(EntityPlayer player) {
        return (ISuperAdmin) player.getExtendedProperties(ID);
    }

    //// UTIL METHODS \\\\

    public static boolean canActivateSuperAdmin(EntityPlayer player) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server.isSinglePlayer()) {
            return true;
        }
        int required = FluxConfig.superAdminRequiredPermission;
        if (required <= 0) {
            return true;
        }
        // same as 1.12.2's "ops.json permission level >= required": only ops pass, compared by their op level
        return player instanceof EntityPlayerMP && server.getConfigurationManager().func_152596_g(player.getGameProfile())
                && player.canCommandSenderUseCommand(required, PERMISSION_NODE);
    }

    public static boolean isPlayerSuperAdmin(EntityPlayer player) {
        if (!player.worldObj.isRemote) {
            ISuperAdmin iSuperAdmin = get(player);
            return iSuperAdmin != null && iSuperAdmin.getPermission();
        }
        return FluxNetworkCache.instance.superAdminClient;
    }
}

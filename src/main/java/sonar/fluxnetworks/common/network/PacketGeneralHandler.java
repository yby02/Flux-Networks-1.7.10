package sonar.fluxnetworks.common.network;

import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.common.core.FluxUtils;
import com.google.common.collect.Lists;
import sonar.fluxnetworks.api.utils.EnergyType;
import sonar.fluxnetworks.api.gui.EnumFeedbackInfo;
import sonar.fluxnetworks.api.network.FluxLogicType;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.tiles.IFluxConnector;
import sonar.fluxnetworks.api.network.AccessLevel;
import sonar.fluxnetworks.api.network.SecurityType;
import sonar.fluxnetworks.common.connection.FluxNetworkCache;
import sonar.fluxnetworks.api.utils.NBTType;
import sonar.fluxnetworks.common.data.FluxNetworkData;
import sonar.fluxnetworks.api.network.NetworkMember;
import sonar.fluxnetworks.api.network.NetworkSettings;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.handler.PacketHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import org.apache.commons.lang3.tuple.Pair;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.simpleimpl.IMessage;

import java.util.*;

public class PacketGeneralHandler {

    public static NBTTagCompound getCreateNetworkPacket(String name, int color, SecurityType security, EnergyType energy, String password) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(FluxNetworkData.NETWORK_NAME, name);
        tag.setInteger(FluxNetworkData.NETWORK_COLOR, color);
        tag.setInteger(FluxNetworkData.SECURITY_TYPE, security.ordinal());
        tag.setInteger(FluxNetworkData.ENERGY_TYPE, energy.ordinal());
        tag.setString(FluxNetworkData.NETWORK_PASSWORD, password);
        return tag;
    }

    public static IMessage handleCreateNetworkPacket(EntityPlayer player, NBTTagCompound nbtTag) {
        String name = nbtTag.getString(FluxNetworkData.NETWORK_NAME);
        int color = nbtTag.getInteger(FluxNetworkData.NETWORK_COLOR);
        SecurityType security = SecurityType.values()[nbtTag.getInteger(FluxNetworkData.SECURITY_TYPE)];
        EnergyType energy = EnergyType.values()[nbtTag.getInteger(FluxNetworkData.ENERGY_TYPE)];
        String password = nbtTag.getString(FluxNetworkData.NETWORK_PASSWORD);
        if(!FluxUtils.checkPassword(password)) {
            return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.ILLEGAL_PASSWORD);
        }
        if(FluxNetworkCache.instance.hasSpaceLeft(player)) {
            FluxNetworkCache.instance.createdNetwork(player, name, color, security, energy, password);
            return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.SUCCESS);
        }
        return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.NO_SPACE);
    }

    public static NBTTagCompound getNetworkEditPacket(int networkID, String networkName, int color, SecurityType security, EnergyType energy, String password) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
        tag.setString(FluxNetworkData.NETWORK_NAME, networkName);
        tag.setInteger(FluxNetworkData.NETWORK_COLOR, color);
        tag.setInteger(FluxNetworkData.SECURITY_TYPE, security.ordinal());
        tag.setInteger(FluxNetworkData.ENERGY_TYPE, energy.ordinal());
        tag.setString(FluxNetworkData.NETWORK_PASSWORD, password);
        return tag;
    }

    public static IMessage handleNetworkEditPacket(EntityPlayer player, NBTTagCompound tag) {
        int networkID = tag.getInteger(FluxNetworkData.NETWORK_ID);
        String newName = tag.getString(FluxNetworkData.NETWORK_NAME);
        int color = tag.getInteger(FluxNetworkData.NETWORK_COLOR);
        SecurityType security = SecurityType.values()[tag.getInteger(FluxNetworkData.SECURITY_TYPE)];
        EnergyType energy = EnergyType.values()[tag.getInteger(FluxNetworkData.ENERGY_TYPE)];
        String password = tag.getString(FluxNetworkData.NETWORK_PASSWORD);
        if(!FluxUtils.checkPassword(password)) {
            return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.ILLEGAL_PASSWORD);
        }
        IFluxNetwork network = FluxNetworkCache.instance.getNetwork(networkID);
        if (!network.isInvalid()) {
            if (network.getMemberPermission(player).canEdit()) {
                boolean needPacket = false;
                if(!network.getSetting(NetworkSettings.NETWORK_NAME).equals(newName)) {
                    network.setSetting(NetworkSettings.NETWORK_NAME, newName);
                    needPacket = true;
                }
                if(network.getSetting(NetworkSettings.NETWORK_COLOR) != color) {
                    network.setSetting(NetworkSettings.NETWORK_COLOR, color);
                    needPacket = true;
                    @SuppressWarnings("unchecked")
                    List<IFluxConnector> list = network.getConnections(FluxLogicType.ANY);
                    list.forEach(fluxConnector -> fluxConnector.connect(network)); // update color data
                }
                if(needPacket) {
                    @SuppressWarnings("unchecked") HashMap<Integer, Pair<Integer, String>> cache = new HashMap();
                    cache.put(networkID, Pair.of(network.getSetting(NetworkSettings.NETWORK_COLOR) | 0xff000000, network.getSetting(NetworkSettings.NETWORK_NAME)));
                    PacketHandler.network.sendToAll(new PacketColorCache.ColorCacheMessage(cache));
                }
                network.setSetting(NetworkSettings.NETWORK_SECURITY, security);
                network.setSetting(NetworkSettings.NETWORK_ENERGY, energy);
                network.setSetting(NetworkSettings.NETWORK_PASSWORD, password);
                PacketHandler.network.sendToAll(new PacketNetworkUpdate.NetworkUpdateMessage(Lists.newArrayList(network), NBTType.NETWORK_GENERAL));
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.SUCCESS_2);
            } else {
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.NO_ADMIN);
            }
        }
        return null;
    }

    public static NBTTagCompound getDeleteNetworkPacket(int networkID) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
        return tag;
    }

    public static IMessage handleDeleteNetworkPacket(EntityPlayer player, NBTTagCompound nbtTag) {
        int id = nbtTag.getInteger(FluxNetworkData.NETWORK_ID);
        IFluxNetwork toDelete = FluxNetworkCache.instance.getNetwork(id);
        if(!toDelete.isInvalid()) {
            if(toDelete.getMemberPermission(player).canDelete()) {
                FluxNetworkData.get().removeNetwork(toDelete);
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.SUCCESS);
            } else {
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.NO_OWNER);
            }
        }
        return null;
    }

    @Deprecated
    public static NBTTagCompound getAddMemberPacket(int networkID, String playerName) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
        tag.setString("playerName", playerName);
        return tag;
    }

    @Deprecated
    public static IMessage handleAddMemberPacket(EntityPlayer player, NBTTagCompound packetTag) {
        int networkID = packetTag.getInteger(FluxNetworkData.NETWORK_ID);
        String playerName = packetTag.getString("playerName");

        IFluxNetwork network = FluxNetworkCache.instance.getNetwork(networkID);
        if (!network.isInvalid()) {
            if (network.getMemberPermission(player).canEdit()) {
                network.addNewMember(playerName);
                return new PacketNetworkUpdate.NetworkUpdateMessage(Lists.newArrayList(network), NBTType.NETWORK_PLAYERS);
            } else {
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.NO_ADMIN);
            }
        }
        return null;
    }

    @Deprecated
    public static NBTTagCompound getRemoveMemberPacket(int networkID, UUID playerRemoved) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
        NBTUtils.setUniqueId(tag, "playerRemoved", playerRemoved);
        return tag;
    }

    @Deprecated
    public static IMessage handleRemoveMemberPacket(EntityPlayer player, NBTTagCompound packetTag) {
        int networkID = packetTag.getInteger(FluxNetworkData.NETWORK_ID);
        UUID playerRemoved = NBTUtils.getUniqueId(packetTag, "playerRemoved");

        IFluxNetwork network = FluxNetworkCache.instance.getNetwork(networkID);
        if (!network.isInvalid()) {
            if (network.getMemberPermission(player).canEdit()) {
                network.removeMember(playerRemoved);
                return new PacketNetworkUpdate.NetworkUpdateMessage(Lists.newArrayList(network), NBTType.NETWORK_PLAYERS);
            } else {
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.NO_ADMIN);
            }
        }
        return null;
    }

    public static NBTTagCompound getChangePermissionPacket(int networkID, UUID playerChanged, int type) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
        NBTUtils.setUniqueId(tag, "playerChanged", playerChanged);
        tag.setInteger("t", type);
        return tag;
    }

    public static IMessage handleChangePermissionPacket(EntityPlayer player, NBTTagCompound packetTag) {
        int networkID = packetTag.getInteger(FluxNetworkData.NETWORK_ID);
        UUID playerChanged = NBTUtils.getUniqueId(packetTag, "playerChanged");
        int type = packetTag.getInteger("t");
        if (playerChanged != null) {
            /*if (EntityPlayer.getUUID(player.getGameProfile()).equals(playerChanged)) {
                //don't allow editing of their own permissions...
                return null;
            }*/

            IFluxNetwork network = FluxNetworkCache.instance.getNetwork(networkID);
            if (!network.isInvalid()) {
                EnumFeedbackInfo feedbackInfo = changePermission(network, player, playerChanged, type);
                if (feedbackInfo == EnumFeedbackInfo.SUCCESS) {
                    PacketHandler.network.sendTo(new PacketFeedback.FeedbackMessage(feedbackInfo), (EntityPlayerMP) player);
                    return new PacketNetworkUpdate.NetworkUpdateMessage(Lists.newArrayList(network), NBTType.NETWORK_PLAYERS);
                } else {
                    return new PacketFeedback.FeedbackMessage(feedbackInfo);
                }
            }
        }
        return null;
    }

    /**
     * Applies a membership change and returns the feedback for the acting player. Kept separate from
     * the packet code so it can also be covered by the dev self test.
     */
    public static EnumFeedbackInfo changePermission(IFluxNetwork network, EntityPlayer player, UUID playerChanged, int type) {
        AccessLevel senderAccess = network.getMemberPermission(player);
        if (!senderAccess.canEdit()) {
            return EnumFeedbackInfo.NO_ADMIN;
        }
        if (type < 0 || type > 4) {
            return EnumFeedbackInfo.INVALID_USER;
        }

        List<NetworkMember> members = network.getSetting(NetworkSettings.NETWORK_PLAYERS);
        Optional<NetworkMember> existing = network.getValidMember(playerChanged);

        if (type == 0) {
            // Add a new user. A duplicated/outdated request (for example from a double click) must
            // never add the same player a second time: that broke the permission lookup.
            if (existing.isPresent()) {
                return EnumFeedbackInfo.SUCCESS;
            }
            EntityPlayer target = FluxUtils.getPlayerByUUID(playerChanged);
            if (target == null) {
                return EnumFeedbackInfo.INVALID_USER;
            }
            members.add(NetworkMember.createNetworkMember(target, AccessLevel.USER));
            return EnumFeedbackInfo.SUCCESS;
        }

        if (type == 4) {
            // Only the owner may transfer ownership.
            if (!senderAccess.canDelete()) {
                return EnumFeedbackInfo.NO_OWNER;
            }
            if (existing.isPresent()) {
                if (existing.get().getAccessPermission() == AccessLevel.OWNER) {
                    return EnumFeedbackInfo.INVALID_USER;
                }
            }
            NetworkMember newOwner;
            if (existing.isPresent()) {
                newOwner = existing.get();
                newOwner.setAccessPermission(AccessLevel.OWNER);
            } else {
                EntityPlayer onlineTarget = FluxUtils.getPlayerByUUID(playerChanged);
                if (onlineTarget == null) {
                    return EnumFeedbackInfo.INVALID_USER;
                }
                newOwner = NetworkMember.createNetworkMember(onlineTarget, AccessLevel.OWNER);
            }
            // Remove the old owner(s) and duplicate entries of the new owner, leaving exactly one entry.
            NetworkMember owner = newOwner;
            members.removeIf(m -> m != owner && (m.getAccessPermission().canDelete() || playerChanged.equals(m.getPlayerUUID())));
            if (!members.contains(owner)) {
                members.add(owner);
            }
            network.setSetting(NetworkSettings.NETWORK_OWNER, playerChanged);
            return EnumFeedbackInfo.SUCCESS;
        }

        if (!existing.isPresent()) {
            return EnumFeedbackInfo.INVALID_USER;
        }
        NetworkMember member = existing.get();
        AccessLevel targetAccess = member.getAccessPermission();
        // The owner cannot be demoted or removed; ownership has to be transferred instead.
        if (targetAccess == AccessLevel.OWNER) {
            return EnumFeedbackInfo.INVALID_USER;
        }
        switch (type) {
            case 1: // admin
                if (!senderAccess.canDelete()) {
                    return EnumFeedbackInfo.NO_OWNER;
                }
                member.setAccessPermission(AccessLevel.ADMIN);
                return EnumFeedbackInfo.SUCCESS;
            case 2: // user
                if (targetAccess == AccessLevel.ADMIN && !senderAccess.canDelete()) {
                    return EnumFeedbackInfo.NO_OWNER;
                }
                member.setAccessPermission(AccessLevel.USER);
                return EnumFeedbackInfo.SUCCESS;
            case 3: // cancel membership
                if (targetAccess == AccessLevel.ADMIN && !senderAccess.canDelete()) {
                    return EnumFeedbackInfo.NO_OWNER;
                }
                members.removeIf(m -> playerChanged.equals(m.getPlayerUUID()));
                return EnumFeedbackInfo.SUCCESS;
            default:
                return EnumFeedbackInfo.INVALID_USER;
        }
    }

    public static NBTTagCompound getChangeWirelessPacket(int networkID, int wirelessMode) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
        tag.setInteger(FluxNetworkData.WIRELESS_MODE, wirelessMode);
        return tag;
    }

    public static IMessage handleChangeWirelessPacket(EntityPlayer player, NBTTagCompound packetTag) {
        int networkID = packetTag.getInteger(FluxNetworkData.NETWORK_ID);
        int wireless = packetTag.getInteger(FluxNetworkData.WIRELESS_MODE);
        IFluxNetwork network = FluxNetworkCache.instance.getNetwork(networkID);
        if (!network.isInvalid()) {
            if(network.getMemberPermission(player).canEdit()) {
                network.setSetting(NetworkSettings.NETWORK_WIRELESS, wireless);
                PacketHandler.network.sendTo(new PacketNetworkUpdate.NetworkUpdateMessage(Lists.newArrayList(network), NBTType.NETWORK_GENERAL), (EntityPlayerMP) player);
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.SUCCESS);
            } else {
                return new PacketFeedback.FeedbackMessage(EnumFeedbackInfo.NO_ADMIN);
            }
        }
        return null;
    }
}

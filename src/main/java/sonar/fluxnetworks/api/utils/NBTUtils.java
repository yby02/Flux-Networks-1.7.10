package sonar.fluxnetworks.api.utils;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.UUID;

/**
 * NBT helpers that 1.12.2 has built in but 1.7.10 lacks.
 * The UUID layout (key + "Most" / key + "Least") is the same as 1.12.2's NBTTagCompound#setUniqueId.
 */
public final class NBTUtils {

    private NBTUtils() {}

    public static void setUniqueId(NBTTagCompound tag, String key, UUID uuid) {
        tag.setLong(key + "Most", uuid.getMostSignificantBits());
        tag.setLong(key + "Least", uuid.getLeastSignificantBits());
    }

    public static UUID getUniqueId(NBTTagCompound tag, String key) {
        return new UUID(tag.getLong(key + "Most"), tag.getLong(key + "Least"));
    }

    @SuppressWarnings("unchecked")
    public static Set<String> getKeySet(NBTTagCompound tag) {
        return tag.func_150296_c();
    }

    @Nullable
    public static NBTTagCompound getSubCompound(@Nullable ItemStack stack, String key) {
        if (stack == null || stack.getTagCompound() == null || !stack.getTagCompound().hasKey(key, 10)) {
            return null;
        }
        return stack.getTagCompound().getCompoundTag(key);
    }

    public static NBTTagCompound getOrCreateSubCompound(ItemStack stack, String key) {
        NBTTagCompound root = stack.getTagCompound();
        if (root == null) {
            root = new NBTTagCompound();
            stack.setTagCompound(root);
        }
        if (!root.hasKey(key, 10)) {
            root.setTag(key, new NBTTagCompound());
        }
        return root.getCompoundTag(key);
    }

    public static boolean isEmpty(NBTTagCompound tag) {
        return tag.hasNoTags();
    }
}

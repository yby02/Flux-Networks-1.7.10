package sonar.fluxnetworks.common.core;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import sonar.fluxnetworks.common.registry.RegistryItems;

public class EntityFireItem extends EntityItem {

    public boolean changed;

    public EntityFireItem(World world) {
        super(world);
        isImmuneToFire = true;
    }

    public EntityFireItem(EntityItem toConvert) {
        this(toConvert.worldObj);
        NBTTagCompound copyTag = new NBTTagCompound();
        toConvert.writeToNBT(copyTag);
        readFromNBT(copyTag);
    }

    /**
     * 1.7.10 has no isEntityInvulnerable(DamageSource); EntityItem#dealFireDamage calls this directly
     * (it ignores isImmuneToFire), so the conversion happens here.
     */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source == DamageSource.inFire) {
            if (!changed && !worldObj.isRemote) {
                ItemStack stack = getEntityItem();
                if (stack != null && stack.getItem() == Items.redstone) {
                    setEntityItemStack(new ItemStack(RegistryItems.FLUX, stack.stackSize, 0));
                    changed = true;
                }
            }
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public boolean isBurning() {
        return false;
    }
}

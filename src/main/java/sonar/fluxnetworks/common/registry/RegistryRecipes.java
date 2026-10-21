package sonar.fluxnetworks.common.registry;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.RecipeSorter;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.data.FluxNetworkData;

/**
 * Same recipes as 1.12.2 (which registered them through RegistryEvent with recipe groups); 1.7.10 adds them directly.
 */
public class RegistryRecipes {

    public static void registerRecipes() {
        RecipeSorter.register(FluxNetworks.MODID + ":storage", FluxStorageRecipe.class, RecipeSorter.Category.SHAPED, "after:forge:shapedore");

        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(RegistryItems.FLUX_CORE, 4), "GCG", "CAC", "GCG", 'C', Blocks.obsidian, 'G', RegistryItems.FLUX, 'A', Items.ender_eye));
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(RegistryItems.FLUX_CONFIGURATOR, 1), " CP", " OC", "O  ", 'C', RegistryItems.FLUX, 'P', Items.ender_pearl, 'O', Blocks.obsidian));
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(RegistryBlocks.FLUX_BLOCK, 1), "ACA", "CAC", "ACA", 'A', RegistryItems.FLUX, 'C', RegistryItems.FLUX_CORE));
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(RegistryBlocks.FLUX_CONTROLLER, 1), "BCB", "R R", "BBB", 'C', RegistryItems.FLUX_CORE, 'B', RegistryBlocks.FLUX_BLOCK, 'R', RegistryItems.FLUX));
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(RegistryBlocks.FLUX_POINT, 1), " C ", "CBC", " C ", 'C', RegistryItems.FLUX_CORE, 'B', Blocks.redstone_block));
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(RegistryBlocks.FLUX_PLUG, 1), " C ", "CBC", " C ", 'C', RegistryItems.FLUX_CORE, 'B', RegistryBlocks.FLUX_BLOCK));
        GameRegistry.addRecipe(new FluxStorageRecipe(new ItemStack(RegistryBlocks.FLUX_STORAGE_1, 1), "BBB", "G G", "BBB", 'B', RegistryBlocks.FLUX_BLOCK, 'G', "paneGlassColorless"));
        GameRegistry.addRecipe(new FluxStorageRecipe(new ItemStack(RegistryBlocks.FLUX_STORAGE_2, 1), "BBB", "G G", "BBB", 'B', RegistryBlocks.FLUX_STORAGE_1, 'G', "paneGlassColorless"));
        GameRegistry.addRecipe(new FluxStorageRecipe(new ItemStack(RegistryBlocks.FLUX_STORAGE_3, 1), "BBB", "G G", "BBB", 'B', RegistryBlocks.FLUX_STORAGE_2, 'G', "paneGlassColorless"));
        // crafting a single device clears its stored settings
        GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(RegistryBlocks.FLUX_CONTROLLER, 1), RegistryBlocks.FLUX_CONTROLLER));
        GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(RegistryBlocks.FLUX_POINT, 1), RegistryBlocks.FLUX_POINT));
        GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(RegistryBlocks.FLUX_PLUG, 1), RegistryBlocks.FLUX_PLUG));
        GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(RegistryBlocks.FLUX_STORAGE_1, 1), RegistryBlocks.FLUX_STORAGE_1));
        GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(RegistryBlocks.FLUX_STORAGE_2, 1), RegistryBlocks.FLUX_STORAGE_2));
        GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(RegistryBlocks.FLUX_STORAGE_3, 1), RegistryBlocks.FLUX_STORAGE_3));
    }

    /**
     * Upgrading storages keeps the network of the first storage and adds up the stored energy.
     */
    public static class FluxStorageRecipe extends ShapedOreRecipe {

        public FluxStorageRecipe(ItemStack result, Object... recipe) {
            super(result, recipe);
        }

        @Override
        public ItemStack getCraftingResult(InventoryCrafting crafting) {
            long energyTotal = 0;
            int networkID = 0;
            boolean firstFound = false;
            for (int i = 0; i < crafting.getSizeInventory(); i++) {
                ItemStack stack = crafting.getStackInSlot(i);
                NBTTagCompound subTag = NBTUtils.getSubCompound(stack, FluxUtils.FLUX_DATA);
                if (subTag != null) {
                    if (!firstFound) {
                        networkID = subTag.getInteger(FluxNetworkData.NETWORK_ID);
                        firstFound = true;
                    }
                    energyTotal += subTag.getLong("energy");
                }
            }
            if (firstFound) {
                ItemStack stack = getRecipeOutput().copy();
                NBTTagCompound subTag = NBTUtils.getOrCreateSubCompound(stack, FluxUtils.FLUX_DATA);
                subTag.setInteger(FluxNetworkData.NETWORK_ID, networkID);
                subTag.setLong("energy", energyTotal);
                return stack;
            }
            return super.getCraftingResult(crafting);
        }
    }
}

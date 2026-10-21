package sonar.fluxnetworks.common.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.common.CommonProxy;
import sonar.fluxnetworks.common.item.ItemFluxConnector;
import sonar.fluxnetworks.common.registry.RegistryBlocks;

import java.util.List;
import java.util.Locale;

/**
 * 1.7.10: the registry name and the ItemBlock class are kept here and registered by RegistryBlocks in preInit
 * (instead of 1.12.2's setRegistryName + RegistryEvent).
 */
public class BlockCore extends Block {

    public final String registryName;
    public final Class<? extends ItemBlock> itemBlockClass;

    public BlockCore(String name, Material materialIn) {
        this(name, materialIn, ItemBlock.class);
    }

    public BlockCore(String name, Material materialIn, boolean special) {
        this(name, materialIn, ItemFluxConnector.class);
    }

    private BlockCore(String name, Material materialIn, Class<? extends ItemBlock> itemBlockClass) {
        super(materialIn);
        this.registryName = name.toLowerCase(Locale.ROOT);
        this.itemBlockClass = itemBlockClass;
        setBlockName(FluxNetworks.MODID + "." + registryName);
        setBlockTextureName(FluxNetworks.MODID + ":" + registryName);
        setCreativeTab(CommonProxy.creativeTabs);
        RegistryBlocks.BLOCKS.add(this);
    }

    /**
     * Called by the item form (1.7.10 blocks have no addInformation).
     */
    public void addInformation(ItemStack stack, List<String> tooltip) {

    }
}

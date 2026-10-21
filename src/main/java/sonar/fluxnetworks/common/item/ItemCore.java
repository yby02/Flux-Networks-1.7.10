package sonar.fluxnetworks.common.item;

import net.minecraft.item.Item;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.common.CommonProxy;
import sonar.fluxnetworks.common.registry.RegistryItems;

import java.util.Locale;

public class ItemCore extends Item {

    public final String registryName;

    public ItemCore(String name) {
        this(name, name.toLowerCase(Locale.ROOT));
    }

    /**
     * @param texture item texture name under textures/items (1.12.2 used item model JSONs for this)
     */
    public ItemCore(String name, String texture) {
        registryName = name.toLowerCase(Locale.ROOT);
        setUnlocalizedName(FluxNetworks.MODID + "." + registryName);
        setTextureName(FluxNetworks.MODID + ":" + texture);
        setCreativeTab(CommonProxy.creativeTabs);
        RegistryItems.ITEMS.add(this);
    }
}

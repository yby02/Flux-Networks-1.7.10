package sonar.fluxnetworks.common.registry;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.item.Item;
import sonar.fluxnetworks.common.item.ItemAdminConfigurator;
import sonar.fluxnetworks.common.item.ItemConfigurator;
import sonar.fluxnetworks.common.item.ItemCore;
import sonar.fluxnetworks.common.item.ItemFlux;

import java.util.ArrayList;
import java.util.List;

public class RegistryItems {

    public static final List<Item> ITEMS = new ArrayList<Item>();

    public static final Item FLUX = new ItemFlux();
    public static final Item FLUX_CORE = new ItemCore("FluxCore");
    public static final Item FLUX_CONFIGURATOR = new ItemConfigurator();
    public static final Item ADMIN_CONFIGURATOR = new ItemAdminConfigurator();

    /**
     * Called in preInit, after the blocks.
     */
    public static void register() {
        for (Item item : ITEMS) {
            GameRegistry.registerItem(item, ((ItemCore) item).registryName);
        }
    }
}

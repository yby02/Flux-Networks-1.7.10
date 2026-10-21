package sonar.fluxnetworks.client.nei;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;
import sonar.fluxnetworks.FluxNetworks;

/**
 * Found by NEI through its class name (NEI*Config); never loaded without NEI.
 */
public class NEIFluxNetworksConfig implements IConfigureNEI {

    @Override
    public void loadConfig() {
        FluxCraftingHandler handler = new FluxCraftingHandler();
        API.registerRecipeHandler(handler);
        API.registerUsageHandler(handler);
    }

    @Override
    public String getName() {
        return FluxNetworks.NAME;
    }

    @Override
    public String getVersion() {
        return FluxNetworks.VERSION;
    }
}

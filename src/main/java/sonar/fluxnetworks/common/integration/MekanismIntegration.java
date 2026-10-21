package sonar.fluxnetworks.common.integration;

import net.minecraft.block.Block;
import net.minecraftforge.oredict.OreDictionary;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.common.block.BlockFluxCore;
import sonar.fluxnetworks.common.registry.RegistryBlocks;

import java.lang.reflect.Method;

/**
 * Keeps Mekanism's cardboard box from picking up flux devices (it would move the tile without
 * disconnecting it from its network). Mekanism 1.7.10 only has the per-block blacklist, called
 * reflectively so that no Mekanism API is needed at compile time.
 */
public class MekanismIntegration {

    public static void preInit() {
        try {
            Method addBoxBlacklist = Class.forName("mekanism.api.MekanismAPI").getMethod("addBoxBlacklist", Block.class, int.class);
            for (Block block : RegistryBlocks.BLOCKS) {
                if (block instanceof BlockFluxCore) {
                    addBoxBlacklist.invoke(null, block, OreDictionary.WILDCARD_VALUE);
                }
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            FluxNetworks.logger.warn("Could not blacklist flux devices from the Mekanism cardboard box", e);
        }
    }
}

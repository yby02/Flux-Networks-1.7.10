package sonar.fluxnetworks.dev;

import li.cil.oc.api.network.ManagedEnvironment;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import sonar.fluxnetworks.common.integration.oc.OCDriver;
import sonar.fluxnetworks.common.integration.oc.OCEnvironment;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;

import java.util.List;
import java.util.Map;

/**
 * Dev only OpenComputers checks for the self test; only loaded when OpenComputers is installed.
 */
final class DevOCSupport {

    private DevOCSupport() {
    }

    static boolean check(World world, TileFluxCore plug, TileFluxStorage storage, String networkName, List<String> report) {
        OCDriver driver = new OCDriver();
        boolean works = driver.worksWith(world, plug.xCoord, plug.yCoord, plug.zCoord, ForgeDirection.UP);
        ManagedEnvironment env = driver.createEnvironment(world, plug.xCoord, plug.yCoord, plug.zCoord, ForgeDirection.UP);
        if (!(env instanceof OCEnvironment)) {
            report.add("INFO oc driver works " + works + ", environment " + env);
            return false;
        }
        OCEnvironment oc = (OCEnvironment) env;
        Map<?, ?> network = (Map<?, ?>) oc.invoke("getNetworkInfo", null, null)[0];
        Map<?, ?> count = (Map<?, ?>) oc.invoke("getCountInfo", null, null)[0];
        Map<?, ?> energy = (Map<?, ?>) oc.invoke("getEnergyInfo", null, null)[0];
        Map<?, ?> flux = (Map<?, ?>) oc.invoke("getFluxInfo", null, null)[0];
        Map<?, ?> storageInfo = (Map<?, ?>) new OCEnvironment(storage).invoke("getFluxInfo", null, null)[0];
        report.add("INFO oc component " + oc.preferredName() + " methods " + String.join(",", oc.methods()));
        report.add("INFO oc getNetworkInfo " + network);
        report.add("INFO oc getCountInfo " + count);
        report.add("INFO oc getEnergyInfo " + energy);
        report.add("INFO oc getFluxInfo " + flux);
        report.add("INFO oc storage getFluxInfo " + storageInfo);
        return works && "flux_plug".equals(oc.preferredName())
                && networkName.equals(network.get("name"))
                && Integer.valueOf(1).equals(count.get("plugCount")) && Integer.valueOf(1).equals(count.get("storageCount"))
                && "OC Plug".equals(flux.get("customName")) && Integer.valueOf(4).equals(flux.get("priority"))
                && ((Long) storageInfo.get("energyStored")) > 0 && ((Long) energy.get("energyInput")) > 0;
    }
}

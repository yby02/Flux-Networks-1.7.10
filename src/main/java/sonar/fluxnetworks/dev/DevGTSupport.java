package sonar.fluxnetworks.dev;

import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IBasicEnergyContainer;
import gregtech.api.interfaces.tileentity.IEnergyConnected;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Dev only GregTech 5 helpers for the self test; only loaded when GregTech is installed.
 */
public final class DevGTSupport {

    private DevGTSupport() {
    }

    public static int findMetaTile(String metaName) {
        IMetaTileEntity[] all = GregTechAPI.METATILEENTITIES;
        for (int i = 0; i < all.length; i++) {
            if (all[i] != null && metaName.equals(all[i].getMetaName())) {
                return i;
            }
        }
        return -1;
    }

    /** meta tile ids whose name contains one of the words (to find test sources in a GT version) */
    public static String listMetaTiles(String... words) {
        StringBuilder sb = new StringBuilder();
        IMetaTileEntity[] all = GregTechAPI.METATILEENTITIES;
        for (int i = 0; i < all.length; i++) {
            if (all[i] == null) {
                continue;
            }
            String name = all[i].getMetaName();
            for (String w : words) {
                if (name.toLowerCase().contains(w)) {
                    sb.append(i).append('=').append(name).append(' ');
                    break;
                }
            }
        }
        return sb.toString();
    }

    /** places a GT machine / pipe the way its item does */
    public static TileEntity place(World world, EntityPlayer player, int id, int x, int y, int z) {
        ItemStack stack = GregTechAPI.METATILEENTITIES[id].getStackForm(1);
        ((ItemBlock) stack.getItem()).placeBlockAt(stack, player, world, x, y, z, 1, 0.5f, 0.5f, 0.5f, stack.getItem().getMetadata(stack.getItemDamage()));
        return world.getTileEntity(x, y, z);
    }

    /**
     * Configures a TecTech debug power generator: voltage, amperage, producing, output (front) facing.
     */
    public static String configureGenerator(TileEntity tile, int voltage, int amperage, ForgeDirection front) {
        StringBuilder sb = new StringBuilder();
        try {
            IMetaTileEntity mte = ((gregtech.api.interfaces.tileentity.IGregTechTileEntity) tile).getMetaTileEntity();
            for (String[] f : new String[][]{{"isUsingTiers", "false"}, {"voltage", String.valueOf(voltage)}, {"amperage", String.valueOf(amperage)}, {"isProducing", "true"}}) {
                java.lang.reflect.Field field = mte.getClass().getDeclaredField(f[0]);
                field.setAccessible(true);
                if (field.getType() == boolean.class) {
                    field.setBoolean(mte, Boolean.parseBoolean(f[1]));
                } else {
                    field.setInt(mte, Integer.parseInt(f[1]));
                }
                sb.append(f[0]).append('=').append(field.get(mte)).append(' ');
            }
            ((gregtech.api.interfaces.tileentity.ITurnable) tile).setFrontFacing(front);
            sb.append("front=").append(((gregtech.api.interfaces.tileentity.ITurnable) tile).getFrontFacing());
        } catch (ReflectiveOperationException e) {
            sb.append(e);
        }
        return sb.toString();
    }

    /** fills a GT generator with the first fuel it accepts, and turns its output (front) face */
    public static String fuelGenerator(TileEntity tile, ForgeDirection front) {
        StringBuilder sb = new StringBuilder();
        ((gregtech.api.interfaces.tileentity.ITurnable) tile).setFrontFacing(front);
        sb.append("front=").append(((gregtech.api.interfaces.tileentity.ITurnable) tile).getFrontFacing());
        for (String name : new String[]{"fuel", "nitrofuel", "biodiesel", "oil", "creosote"}) {
            net.minecraftforge.fluids.Fluid fluid = net.minecraftforge.fluids.FluidRegistry.getFluid(name);
            if (fluid == null) {
                continue;
            }
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                int filled = ((net.minecraftforge.fluids.IFluidHandler) tile).fill(side, new net.minecraftforge.fluids.FluidStack(fluid, 16000), true);
                if (filled > 0) {
                    return sb.append(" filled ").append(filled).append(" mB ").append(name).append(" from ").append(side).toString();
                }
            }
        }
        return sb.append(" no fuel accepted").toString();
    }

    public static long storedEU(TileEntity tile) {
        return tile instanceof IBasicEnergyContainer ? ((IBasicEnergyContainer) tile).getStoredEU() : -1;
    }

    public static boolean isMachineBlock(World world, int x, int y, int z) {
        return world.getBlock(x, y, z) == GregTechAPI.sBlockMachines;
    }

    public static String describe(TileEntity tile, ForgeDirection side) {
        if (!(tile instanceof IBasicEnergyContainer)) {
            return "not a GT energy container: " + tile;
        }
        IBasicEnergyContainer c = (IBasicEnergyContainer) tile;
        StringBuilder extra = new StringBuilder();
        try {
            Object mte = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            extra.append(" mte=").append(mte == null ? null : mte.getClass().getSimpleName());
            extra.append(" canAccessData=").append(tile.getClass().getMethod("canAccessData").invoke(tile));
            java.lang.reflect.Field release = tile.getClass().getDeclaredField("mReleaseEnergy");
            release.setAccessible(true);
            extra.append(" release=").append(release.get(tile));
            extra.append(" front=").append(tile.getClass().getMethod("getFrontFacing").invoke(tile));
            extra.append(" timer=").append(tile.getClass().getMethod("getTimer").invoke(tile));
            Class<?> k = tile.getClass();
            while (k != null && k != Object.class) {
                for (java.lang.reflect.Field f : k.getDeclaredFields()) {
                    if (f.getName().equals("mTickTimer") || f.getName().equals("mActiveEUInputs") || f.getName().equals("mTickDisabled")) {
                        f.setAccessible(true);
                        Object v = f.get(tile);
                        extra.append(' ').append(k.getSimpleName()).append('.').append(f.getName()).append('=')
                                .append(v instanceof boolean[] ? java.util.Arrays.toString((boolean[]) v) : v);
                    }
                }
                k = k.getSuperclass();
            }
            extra.append(" ticking=").append(tile.getWorldObj().loadedTileEntityList.contains(tile));
            if (mte != null) {
                java.lang.reflect.Field main = mte.getClass().getField("mMainFacing");
                extra.append(" main=").append(main.get(mte));
                StringBuilder sides = new StringBuilder();
                for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
                    sides.append(d.name().charAt(0)).append(c.inputEnergyFrom(d) ? '+' : '-');
                }
                extra.append(" inputs=").append(sides);
            }
        } catch (ReflectiveOperationException e) {
            extra.append(" reflect ").append(e);
        }
        return extra + " inputFrom(" + side + ")=" + c.inputEnergyFrom(side) + " V=" + c.getInputVoltage() + " A=" + c.getInputAmperage()
                + " stored=" + c.getStoredEU() + "/" + c.getEUCapacity()
                + " simulate=" + sonar.fluxnetworks.common.integration.energy.GTEnergyHandler.INSTANCE.addEnergy(1000, tile, side, true)
                + " canAdd=" + sonar.fluxnetworks.common.integration.energy.GTEnergyHandler.INSTANCE.canAddEnergy(tile, side);
    }

    /** sets GT's cached "active EU input" flag of one side (normally refreshed by the machine's own tick) */
    public static String activateInput(TileEntity tile, ForgeDirection side) {
        try {
            Class<?> k = tile.getClass();
            while (k != null) {
                try {
                    java.lang.reflect.Field f = k.getDeclaredField("mActiveEUInputs");
                    f.setAccessible(true);
                    ((boolean[]) f.get(tile))[side.ordinal()] = true;
                    return "active input " + side + " set";
                } catch (NoSuchFieldException e) {
                    k = k.getSuperclass();
                }
            }
        } catch (ReflectiveOperationException e) {
            return e.toString();
        }
        return "mActiveEUInputs not found";
    }

    public static String tickProbe(TileEntity tile) {
        try {
            java.lang.reflect.Method timer = tile.getClass().getMethod("getTimer");
            Object before = timer.invoke(tile);
            Throwable error = null;
            for (int i = 0; i < 30; i++) {
                try {
                    tile.updateEntity();
                } catch (Throwable t) {
                    error = t;
                }
            }
            return "timer " + before + " -> " + timer.invoke(tile) + " after 30 updateEntity calls; isServerSide=" + tile.getClass().getMethod("isServerSide").invoke(tile)
                    + " inList=" + tile.getWorldObj().loadedTileEntityList.contains(tile) + (error == null ? "" : " error " + error);
        } catch (ReflectiveOperationException e) {
            return e.toString();
        }
    }

    /** GTNH pipes connect only to the face they were placed against; connect the others like a wrench does */
    public static String connect(TileEntity pipe, ForgeDirection... sides) {
        StringBuilder sb = new StringBuilder();
        try {
            Object mte = pipe.getClass().getMethod("getMetaTileEntity").invoke(pipe);
            for (ForgeDirection side : sides) {
                Object r = mte.getClass().getMethod("connect", ForgeDirection.class).invoke(mte, side);
                sb.append(side).append('=').append(r).append(' ');
            }
        } catch (ReflectiveOperationException e) {
            sb.append(e);
        }
        return sb.toString().trim();
    }

    /** what a flux point sees on a GT pipe below it, and what a direct injection does */
    public static String describePipe(TileEntity pipe, ForgeDirection side) {
        StringBuilder sb = new StringBuilder();
        IEnergyConnected c = (IEnergyConnected) pipe;
        sb.append("inputFrom(").append(side).append(")=").append(c.inputEnergyFrom(side))
                .append(" inputFrom(no wait)=").append(c.inputEnergyFrom(side, false))
                .append(" handler simulate=").append(sonar.fluxnetworks.common.integration.energy.GTEnergyHandler.INSTANCE.addEnergy(1000, pipe, side, true))
                .append(" canAdd=").append(sonar.fluxnetworks.common.integration.energy.GTEnergyHandler.INSTANCE.canAddEnergy(pipe, side));
        try {
            Object mte = pipe.getClass().getMethod("getMetaTileEntity").invoke(pipe);
            sb.append(" mte=").append(mte.getClass().getSimpleName());
            java.lang.reflect.Field conn = pipe.getClass().getField("mConnections");
            sb.append(" connections=").append(Integer.toBinaryString((Byte) conn.get(pipe) & 0xff));
        } catch (ReflectiveOperationException e) {
            sb.append(' ').append(e);
        }
        sb.append(" direct inject 32V 1A -> ").append(c.injectEnergyUnits(side, 32, 1)).append(" A");
        try {
            Object node = pipe.getClass().getMethod("getNode").invoke(pipe);
            if (node == null) {
                sb.append(" node=null");
            } else {
                java.util.List<?> consumers = (java.util.List<?>) node.getClass().getField("mConsumers").get(node);
                sb.append(" consumers=[");
                for (Object consumer : consumers) {
                    Object te = consumer.getClass().getField("mTileEntity").get(consumer);
                    Object cs = consumer.getClass().getField("mSide").get(consumer);
                    sb.append(consumer.getClass().getSimpleName()).append(':').append(te.getClass().getSimpleName()).append('@').append(cs).append(' ');
                }
                sb.append(']');
            }
        } catch (ReflectiveOperationException e) {
            sb.append(" node? ").append(e);
        }
        return sb.toString();
    }

    public static long inject(TileEntity target, ForgeDirection side, long voltage, long amperage) {
        return ((IEnergyConnected) target).injectEnergyUnits(side, voltage, amperage);
    }
}

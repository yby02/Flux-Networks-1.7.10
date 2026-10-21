package sonar.fluxnetworks.common.block;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.common.tileentity.TileFluxStorage;

import java.util.List;

public class BlockFluxStorage extends BlockFluxCore {

    public BlockFluxStorage(String name) {
        super(name);
    }

    public BlockFluxStorage() {
        super("FluxStorage");
    }

    public int getMaxStorage() {
        return FluxConfig.basicCapacity;
    }

    /**
     * 1 = basic, 2 = herculean, 3 = gargantuan; selects the tierN textures of the shared model.
     */
    public int getTier() {
        return 1;
    }

    @Override
    public TileEntity createTileEntity(World world, int metadata) {
        return new TileFluxStorage();
    }

    public static class Herculean extends BlockFluxStorage {

        public Herculean() {
            super("HerculeanFluxStorage");
        }

        @Override
        public TileEntity createTileEntity(World world, int metadata) {
            return new TileFluxStorage.Herculean();
        }

        @Override
        public int getMaxStorage() {
            return FluxConfig.herculeanCapacity;
        }

        @Override
        public int getTier() {
            return 2;
        }
    }

    public static class Gargantuan extends BlockFluxStorage {

        public Gargantuan() {
            super("GargantuanFluxStorage");
        }

        @Override
        public TileEntity createTileEntity(World world, int metadata) {
            return new TileFluxStorage.Gargantuan();
        }

        @Override
        public int getMaxStorage() {
            return FluxConfig.gargantuanCapacity;
        }

        @Override
        public int getTier() {
            return 3;
        }
    }

    @Override
    public void addInformation(ItemStack stack, List<String> tooltip) {
        tooltip.add(FluxTranslate.FLUX_STORAGE_TOOLTIP.t());
    }
}

package sonar.fluxnetworks.dev;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlockWithMetadata;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import java.util.List;

/**
 * Dev only: meta 0 = RF source (pushes into adjacent RF receivers), meta 1 = RF sink (counts what it receives).
 */
public class BlockDevEnergy extends Block {

    @SideOnly(Side.CLIENT)
    private IIcon source, sink;

    public BlockDevEnergy() {
        super(Material.iron);
        setBlockName("fluxnetworks.dev_energy");
        setHardness(0.5F);
        setCreativeTab(CreativeTabs.tabRedstone);
    }

    public static class ItemDevEnergy extends ItemBlockWithMetadata {
        public ItemDevEnergy(Block block) {
            super(block, block);
        }

        @Override
        public String getItemStackDisplayName(ItemStack stack) {
            return stack.getItemDamage() == 0 ? "[Dev] RF Source" : "[Dev] RF Sink";
        }
    }

    @Override
    public boolean hasTileEntity(int metadata) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, int metadata) {
        return metadata == 0 ? new TileDevRFSource() : new TileDevRFSink();
    }

    @Override
    public int damageDropped(int meta) {
        return meta;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {
        list.add(new ItemStack(item, 1, 0));
        list.add(new ItemStack(item, 1, 1));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        source = register.registerIcon("redstone_block");
        sink = register.registerIcon("lapis_block");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return meta == 0 ? source : sink;
    }
}

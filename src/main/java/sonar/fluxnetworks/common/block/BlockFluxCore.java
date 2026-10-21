package sonar.fluxnetworks.common.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.utils.NBTType;
import sonar.fluxnetworks.api.utils.NBTUtils;
import sonar.fluxnetworks.client.render.FluxDeviceModels;
import sonar.fluxnetworks.common.core.FluxUtils;
import sonar.fluxnetworks.common.item.ItemConfigurator;
import sonar.fluxnetworks.common.tileentity.TileFluxCore;

import java.util.Random;

public abstract class BlockFluxCore extends BlockCore {

    /**
     * Render type id of the flux device ISBRH, assigned by the client proxy (stays -1 on a dedicated server).
     */
    public static int renderType = -1;

    public BlockFluxCore(String name) {
        super(name, FluxUtils.MACHINE, true);
        setHardness(0.3f);
        setResistance(1000000.0f);
    }

    @Override
    public boolean onBlockActivated(World worldIn, int x, int y, int z, EntityPlayer playerIn, int side, float hitX, float hitY, float hitZ) {

        if (worldIn.isRemote) {
            return true;
        }

        ItemStack held = playerIn.getCurrentEquippedItem();
        if (held != null && held.getItem() instanceof ItemConfigurator) {
            return false;
        }

        TileEntity tileEntity = worldIn.getTileEntity(x, y, z);

        if (tileEntity instanceof TileFluxCore) {
            TileFluxCore fluxCore = (TileFluxCore) tileEntity;
            if (fluxCore.playerUsing.size() > 0) {
                sendDeniedMessage(playerIn, FluxTranslate.ACCESS_OCCUPY_KEY);
                return true;
            } else if (fluxCore.canAccess(playerIn)) {
                playerIn.openGui(FluxNetworks.instance, 0, worldIn, x, y, z);
                return true;
            }
        }

        sendDeniedMessage(playerIn, FluxTranslate.ACCESS_DENIED_KEY);
        return true;
    }

    /**
     * 1.12.2 shows these on the action bar; 1.7.10 has none, so they go to the chat.
     */
    public static void sendDeniedMessage(EntityPlayer player, String key) {
        ChatComponentTranslation textComponents = new ChatComponentTranslation(key);
        textComponents.getChatStyle().setBold(true);
        textComponents.getChatStyle().setColor(EnumChatFormatting.DARK_RED);
        player.addChatComponentMessage(textComponents);
    }

    @Override
    public Item getItemDropped(int meta, Random rand, int fortune) {
        return null;
    }

    @Override
    public void onBlockPlacedBy(World worldIn, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (!worldIn.isRemote) {
            readDataFromStack(stack, x, y, z, worldIn);
            TileEntity tileEntity = worldIn.getTileEntity(x, y, z);
            if (tileEntity instanceof TileFluxCore) {
                TileFluxCore fluxCore = (TileFluxCore) tileEntity;
                if (placer instanceof EntityPlayer) {
                    fluxCore.playerUUID = EntityPlayer.func_146094_a(((EntityPlayer) placer).getGameProfile());
                }
            }
        }
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
        if (world.isRemote) {
            return false;
        }

        TileEntity tile = world.getTileEntity(x, y, z);

        if (tile instanceof TileFluxCore) {
            TileFluxCore tileFluxCore = (TileFluxCore) tile;
            if (tileFluxCore.canAccess(player)) {
                ItemStack stack = new ItemStack(this, 1, damageDropped(world.getBlockMetadata(x, y, z)));
                writeDataToStack(stack, x, y, z, world);

                float motion = 0.7F;
                double motionX = (world.rand.nextFloat() * motion) + (1.0F - motion) * 0.5D;
                double motionY = (world.rand.nextFloat() * motion) + (1.0F - motion) * 0.5D;
                double motionZ = (world.rand.nextFloat() * motion) + (1.0F - motion) * 0.5D;

                EntityItem entityItem = new EntityItem(world, x + motionX, y + motionY, z + motionZ, stack);

                world.setBlockToAir(x, y, z);
                world.spawnEntityInWorld(entityItem);
                return true;
            }
        }

        sendDeniedMessage(player, FluxTranslate.REMOVAL_DENIED_KEY);
        return false;
    }

    @Override
    public void breakBlock(World worldIn, int x, int y, int z, Block block, int meta) {
        worldIn.removeTileEntity(x, y, z);
    }

    protected void writeDataToStack(ItemStack stack, int x, int y, int z, World world) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileFluxCore) {
            TileFluxCore t = (TileFluxCore) tile;
            NBTTagCompound tag = NBTUtils.getOrCreateSubCompound(stack, FluxUtils.FLUX_DATA);
            t.writeCustomNBT(tag, NBTType.TILE_DROP);
        }
    }

    protected void readDataFromStack(ItemStack stack, int x, int y, int z, World world) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileFluxCore && stack.hasTagCompound()) {
            TileFluxCore t = (TileFluxCore) tile;
            NBTTagCompound tag = NBTUtils.getSubCompound(stack, FluxUtils.FLUX_DATA);
            if (tag != null) {
                t.readCustomNBT(tag, NBTType.TILE_DROP);
            }
        }
    }

    @Override
    public boolean hasTileEntity(int metadata) {
        return true;
    }

    @Override
    public abstract TileEntity createTileEntity(World world, int metadata);

    /**
     * Only the particle texture; the model textures are registered by FluxDeviceModels on stitching.
     */
    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon(FluxDeviceModels.getParticleTexture(this));
    }

    @Override
    public int getRenderType() {
        return renderType;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public boolean isNormalCube() {
        return false;
    }
}

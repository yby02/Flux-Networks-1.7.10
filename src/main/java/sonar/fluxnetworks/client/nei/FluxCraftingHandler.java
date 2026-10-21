package sonar.fluxnetworks.client.nei;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import sonar.fluxnetworks.FluxConfig;
import sonar.fluxnetworks.FluxNetworks;
import sonar.fluxnetworks.common.registry.RegistryItems;

import java.util.List;

/**
 * NEI page for the in-world Flux recipe (1.12.2 JEI category "Creating Flux"): redstone dropped on
 * obsidian one block above bedrock, then the obsidian is left clicked.
 */
public class FluxCraftingHandler extends TemplateRecipeHandler {

    public static final String ID = FluxNetworks.MODID + ".flux";
    /** where the 128 px wide background texture is drawn in the 166 px wide recipe area */
    private static final int TEX_X = 19, TEX_Y = 18;
    /** x of the obsidian / redstone / bedrock tower, between the two arrows */
    private static final int TOWER_X = TEX_X + 55;
    private static final RenderItem ITEM_RENDER = new RenderItem();

    public class CachedFluxRecipe extends CachedRecipe {

        // the slots of the background texture are 26 px squares at x 4 and 98, y 0 (drawn at TEX_X, TEX_Y)
        private final PositionedStack input = new PositionedStack(new ItemStack(Items.redstone), TEX_X + 9, TEX_Y + 5);
        private final PositionedStack output = new PositionedStack(new ItemStack(RegistryItems.FLUX), TEX_X + 103, TEX_Y + 5);

        @Override
        public PositionedStack getIngredient() {
            return input;
        }

        @Override
        public PositionedStack getResult() {
            return output;
        }
    }

    private boolean enabled() {
        return FluxConfig.enableFluxRecipe;
    }

    @Override
    public void loadCraftingRecipes(String outputId, Object... results) {
        if (outputId.equals(ID) && enabled()) {
            arecipes.add(new CachedFluxRecipe());
        } else {
            super.loadCraftingRecipes(outputId, results);
        }
    }

    @Override
    public void loadCraftingRecipes(ItemStack result) {
        if (enabled() && result.getItem() == RegistryItems.FLUX) {
            arecipes.add(new CachedFluxRecipe());
        }
    }

    @Override
    public void loadUsageRecipes(ItemStack ingredient) {
        if (enabled() && (ingredient.getItem() == Items.redstone
                || ingredient.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.obsidian)
                || ingredient.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.bedrock))) {
            arecipes.add(new CachedFluxRecipe());
        }
    }

    @Override
    public String getGuiTexture() {
        return FluxNetworks.MODID + ":textures/gui/gui_creating_flux_recipe.png";
    }

    @Override
    public String getRecipeName() {
        return I18n.format("info.fluxnetworks.jei.creatingfluxrecipe");
    }

    @Override
    public String getOverlayIdentifier() {
        return ID;
    }

    @Override
    public void drawBackground(int recipe) {
        GL11.glColor4f(1, 1, 1, 1);
        codechicken.lib.gui.GuiDraw.changeTexture(getGuiTexture());
        codechicken.lib.gui.GuiDraw.drawTexturedModalRect(TEX_X, TEX_Y, 0, 0, 128, 26);
    }

    @Override
    public void drawExtras(int recipe) {
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc.fontRenderer;
        // a small tower: obsidian (bobbing like the 1.12.2 animation), the redstone, bedrock
        int tick = (int) (mc.theWorld != null ? mc.theWorld.getTotalWorldTime() % 64 : 0);
        int bob = tick < 32 ? tick / 8 : (63 - tick) / 8;
        int x = TOWER_X;
        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        RenderHelper.enableGUIStandardItemLighting();
        ITEM_RENDER.renderItemAndEffectIntoGUI(font, mc.getTextureManager(), new ItemStack(Blocks.obsidian), x, bob);
        ITEM_RENDER.renderItemAndEffectIntoGUI(font, mc.getTextureManager(), new ItemStack(Items.redstone), x, TEX_Y + 5);
        ITEM_RENDER.renderItemAndEffectIntoGUI(font, mc.getTextureManager(), new ItemStack(Blocks.bedrock), x, TEX_Y + 26);
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glPopMatrix();

        String help = I18n.format("info.fluxnetworks.jei.leftclickhelp", Blocks.obsidian.getLocalizedName());
        font.drawString(help, 83 - font.getStringWidth(help) / 2, TEX_Y + 46, 0xff404040);
    }

    @Override
    public List<String> handleTooltip(GuiRecipe<?> gui, List<String> currenttip, int recipe) {
        currenttip = super.handleTooltip(gui, currenttip, recipe);
        java.awt.Point mouse = codechicken.lib.gui.GuiDraw.getMousePosition();
        java.awt.Point offset = gui.getRecipePosition(recipe);
        int relX = mouse.x - (gui.width - 176) / 2 - offset.x;
        int relY = mouse.y - (gui.height - 166) / 2 - offset.y;
        if (relX >= TOWER_X && relX < TOWER_X + 16 && relY >= 0 && relY < TEX_Y + 42) {
            currenttip.add("Y+2 = " + Blocks.obsidian.getLocalizedName());
            currenttip.add("Y+1 = " + new ItemStack(Items.redstone).getDisplayName());
            currenttip.add("Y+0 = " + Blocks.bedrock.getLocalizedName());
        }
        return currenttip;
    }

    @Override
    public int recipiesPerPage() {
        return 1;
    }
}

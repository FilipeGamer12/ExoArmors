package dev.exoarmors.compat;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.Arrays;
import mezz.jei.api.*;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

@JeiPlugin
public class JeiCompat implements IModPlugin {
    static final RecipeType<AssemblyRecipe> TYPE = RecipeType.create(ExoArmors.ID, "assembly", AssemblyRecipe.class);
    @Override public ResourceLocation getPluginUid() { return ExoArmors.id("jei"); }
    @Override public void registerCategories(IRecipeCategoryRegistration r) { r.addRecipeCategories(new Category(r.getJeiHelpers().getGuiHelper())); }
    @Override public void registerRecipes(IRecipeRegistration r) { r.addRecipes(TYPE, AssemblyRecipe.all(Minecraft.getInstance().level).stream().map(RecipeHolder::value).toList());
        ItemPages.each((i, l) -> r.addIngredientInfo(i, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, l.toArray(Component[]::new)));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration r) { r.addRecipeCatalyst(new ItemStack(Reg.BENCH.get()), TYPE); }

    static final class Category implements IRecipeCategory<AssemblyRecipe> {
        private final IDrawable icon, slot, arrow;
        Category(IGuiHelper h) { icon = h.createDrawableIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, new ItemStack(Reg.BENCH.get())); slot = h.getSlotDrawable(); arrow = h.getRecipeArrow(); }
        @Override public RecipeType<AssemblyRecipe> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return Component.translatable("screen.exoarmors.assembly"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 150; }
        @Override public int getHeight() { return 78; }
        @Override public void setRecipe(IRecipeLayoutBuilder b, AssemblyRecipe r, IFocusGroup f) {
            for (int i = 0; i < r.ingredients().size(); i++) b.addSlot(RecipeIngredientRole.INPUT, 4 + i % 3 * 19, 4 + i / 3 * 19).setBackground(slot, -1, -1).addItemStacks(Arrays.asList(r.ingredients().get(i).getItems()));
            b.addSlot(RecipeIngredientRole.OUTPUT, 116, 22).setBackground(slot, -1, -1).addItemStack(r.result());
        }
        @Override public void draw(AssemblyRecipe r, IRecipeSlotsView v, GuiGraphics g, double mx, double my) {
            arrow.draw(g, 76, 22);
            var font = Minecraft.getInstance().font;
            g.drawString(font, String.format("%,d FE  %ds", r.energy(), r.time() / 20), 4, 66, 0xFF606060, false);
        }
    }
}

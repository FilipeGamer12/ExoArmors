package dev.exoarmors.data;

import dev.exoarmors.Reg;
import dev.exoarmors.block.FacadeBlock;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Fachadas com um bloco: copiam a textura dele, que volta inteiro para a grade. So fachadas ja pintadas: ficam em branco. */
public class FacadeRecipe extends CustomRecipe {
    public FacadeRecipe(CraftingBookCategory c) { super(c); }
    private static ItemStack make(CraftingInput in) {
        int n = 0; boolean painted = false; ItemStack block = ItemStack.EMPTY;
        for (ItemStack s : in.items()) { if (s.isEmpty()) continue; if (s.is(Reg.FACADE.get().asItem())) { n++; painted |= s.has(Reg.COVER.get()); } else if (block.isEmpty() && FacadeBlock.fits(s)) block = s; else return ItemStack.EMPTY; }
        if (n == 0 || block.isEmpty() && !painted) return ItemStack.EMPTY; ItemStack o = new ItemStack(Reg.FACADE.get(), n); if (!block.isEmpty()) o.set(Reg.COVER.get(), ((BlockItem) block.getItem()).getBlock().defaultBlockState()); return o;
    }
    @Override public boolean matches(CraftingInput in, Level l) { return !make(in).isEmpty(); }
    @Override public ItemStack assemble(CraftingInput in, HolderLookup.Provider r) { return make(in); }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput in) { NonNullList<ItemStack> l = NonNullList.withSize(in.size(), ItemStack.EMPTY); for (int i = 0; i < in.size(); i++) if (!in.getItem(i).isEmpty() && !in.getItem(i).is(Reg.FACADE.get().asItem())) l.set(i, in.getItem(i).copyWithCount(1)); return l; }
    @Override public boolean canCraftInDimensions(int w, int h) { return w * h >= 1; }
    @Override public RecipeSerializer<?> getSerializer() { return Reg.FACADE_RECIPE.get(); }
}

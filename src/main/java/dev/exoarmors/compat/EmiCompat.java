package dev.exoarmors.compat;

import dev.emi.emi.api.*;
import dev.emi.emi.api.neoforge.NeoForgeEmiIngredient;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.exoarmors.*;
import dev.exoarmors.data.AssemblyRecipe;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/** As mesmas montagens e paginas do JEI, para packs que so usam o EMI. */
@EmiEntrypoint
public class EmiCompat implements EmiPlugin {
    static final EmiRecipeCategory ASSEMBLY = new EmiRecipeCategory(ExoArmors.id("assembly"), EmiStack.of(Reg.BENCH.get())) { @Override public Component getName() { return Component.translatable("screen.exoarmors.assembly"); } };

    @Override public void register(EmiRegistry r) {
        r.addCategory(ASSEMBLY); r.addWorkstation(ASSEMBLY, EmiStack.of(Reg.BENCH.get())); AssemblyRecipe.all(Minecraft.getInstance().level).forEach(h -> r.addRecipe(new Assembly(h)));
        ItemPages.each((s, l) -> r.addRecipe(new EmiInfoRecipe(List.of(EmiStack.of(s)), l, BuiltInRegistries.ITEM.getKey(s.getItem()).withPrefix("/info/"))));
    }

    static final class Assembly extends BasicEmiRecipe {
        private final AssemblyRecipe recipe;
        Assembly(RecipeHolder<AssemblyRecipe> h) { super(ASSEMBLY, h.id(), 150, 78); recipe = h.value(); recipe.ingredients().forEach(i -> inputs.add(NeoForgeEmiIngredient.of(i))); outputs.add(EmiStack.of(recipe.result())); }
        @Override public void addWidgets(WidgetHolder w) {
            for (int i = 0; i < inputs.size(); i++) w.addSlot(inputs.get(i), 3 + i % 3 * 19, 3 + i / 3 * 19); w.addFillingArrow(76, 22, Math.max(1000, recipe.time() * 50)); w.addSlot(outputs.get(0), 115, 21).recipeContext(this);
            w.addText(Component.literal(String.format("%,d FE  %ds", recipe.energy(), recipe.time() / 20)), 4, 66, 0x606060, false);
        }
    }
}

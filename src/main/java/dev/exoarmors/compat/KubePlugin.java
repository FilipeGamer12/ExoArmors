package dev.exoarmors.compat;

import dev.exoarmors.ExoArmors;
import dev.exoarmors.data.AssemblyRecipe;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.recipe.component.*;
import java.util.List;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * KubeJS: ensina a lista de ingredientes da bancada, em que uma entrada pode trazer alternativas por mod ("choose"). Quem carrega esta classe e o proprio KubeJS,
 * por kubejs.plugins.txt; o resto da receita esta descrito em data/exoarmors/kubejs/recipe_schema/assembly.json.
 */
public final class KubePlugin implements KubeJSPlugin {
    @Override public void registerRecipeComponents(RecipeComponentTypeRegistry r) {
        ListRecipeComponent<SizedIngredient> l = ListRecipeComponent.create(SizedIngredientComponent.FLAT.instance(), false, false);
        RecipeComponent<List<SizedIngredient>> mine = new ListRecipeComponent<>(l.component(), l.canWriteSelf(), l.listTypeInfo(), AssemblyRecipe.Serializer.ADAPTIVE, l.conditional(), l.bounds(), l.spread(), l.spreadWrap());
        r.register(RecipeComponentType.unit(ExoArmors.id("ingredients"), mine));
    }
}

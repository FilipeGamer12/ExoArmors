package dev.exoarmors.data;

import dev.exoarmors.Reg;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** As receitas de um mesmo item. As que outros mods e pacotes acrescentam na bancada de trabalho tambem saem na Bancada Exo, sem pesquisa nem energia, como la. */
public final class Variants {
    private record Extra(Object mark, List<RecipeHolder<AssemblyRecipe>> list) {}
    /** Um por gerente de receitas: cliente e servidor tem cada um o seu. */
    private static final Map<RecipeManager, Extra> KNOWN = Collections.synchronizedMap(new WeakHashMap<>());

    /** Receitas comuns de itens que a bancada monta. Recarregar os dados troca todas elas, e a primeira serve de marca. */
    private static List<RecipeHolder<AssemblyRecipe>> extra(Level l) {
        RecipeManager m = l.getRecipeManager(); var own = m.getAllRecipesFor(Reg.ASSEMBLY.get()); if (own.isEmpty()) return List.of(); Object mark = own.get(0); Extra e = KNOWN.get(m); if (e != null && e.mark == mark) return e.list;
        Map<Item, AssemblyRecipe> base = new HashMap<>(); own.forEach(h -> base.putIfAbsent(h.value().result().getItem(), h.value())); List<RecipeHolder<AssemblyRecipe>> out = new ArrayList<>();
        for (RecipeHolder<?> h : m.getRecipes()) if (h.value() instanceof CraftingRecipe c && !c.isSpecial()) { ItemStack r = c.getResultItem(l.registryAccess()); AssemblyRecipe b = r == null ? null : base.get(r.getItem()); AssemblyRecipe n = b == null ? null : turn(c, r, b); if (n != null) out.add(new RecipeHolder<>(h.id(), n)); }
        out.sort(Comparator.comparing(h -> h.id().toString())); KNOWN.put(m, new Extra(mark, List.copyOf(out))); return out;
    }
    /** Junta os espacos iguais da grade num ingrediente so; nulo se a receita nao serve na bancada. */
    private static AssemblyRecipe turn(CraftingRecipe c, ItemStack out, AssemblyRecipe base) {
        Map<List<Item>, SizedIngredient> in = new LinkedHashMap<>();
        for (Ingredient i : c.getIngredients()) {
            if (i.isEmpty()) continue; ItemStack[] s = i.getItems(); if (s.length == 0) return null; for (ItemStack q : s) if (q.is(Items.BARRIER) || q.hasCraftingRemainingItem()) return null; // baldes e afins ficam na bancada de trabalho
            in.merge(Arrays.stream(s).map(ItemStack::getItem).toList(), new SizedIngredient(i, 1), (a, b) -> new SizedIngredient(a.ingredient(), a.count() + 1));
        }
        return in.isEmpty() ? null : new AssemblyRecipe(List.copyOf(in.values()), out.copy(), 0, Math.min(40, base.time()), base.order(), Optional.empty(), -1);
    }
    private static boolean same(AssemblyRecipe a, AssemblyRecipe b) { return ItemStack.isSameItemSameComponents(a.result(), b.result()); }

    /** Um grupo por item, na ordem da tela; a primeira receita de cada um e a padrao. */
    public static List<List<RecipeHolder<AssemblyRecipe>>> groups(Level l) {
        List<List<RecipeHolder<AssemblyRecipe>>> g = new ArrayList<>(); Map<Item, List<List<RecipeHolder<AssemblyRecipe>>>> at = new HashMap<>();
        var own = AssemblyRecipe.all(l); for (var list : List.of(own, extra(l))) for (var h : list) {
            var mine = at.computeIfAbsent(h.value().result().getItem(), k -> new ArrayList<>()); var in = mine.stream().filter(q -> same(q.get(0).value(), h.value())).findFirst().orElse(null);
            if (in == null) { if (list != own) continue; in = new ArrayList<>(); mine.add(in); g.add(in); } in.add(h);
        }
        return g;
    }
    public static RecipeHolder<AssemblyRecipe> find(Level l, ResourceLocation id) { for (var list : List.of(AssemblyRecipe.all(l), extra(l))) for (var h : list) if (h.id().equals(id)) return h; return null; }
    public static ResourceLocation key(AssemblyRecipe r) { return BuiltInRegistries.ITEM.getKey(r.result().getItem()); }
    /** A que o jogador escolheu neste grupo, ou a padrao. */
    public static RecipeHolder<AssemblyRecipe> chosen(List<RecipeHolder<AssemblyRecipe>> group, PlayerData d) { ResourceLocation p = d.picks.get(key(group.get(0).value())); if (p != null) for (var h : group) if (h.id().equals(p)) return h; return group.get(0); }
    /** O que a bancada usa ao fabricar pecas sozinha: a escolhida de cada item; sem escolha, as montagens dele, na ordem. */
    public static List<AssemblyRecipe> plans(Level l, PlayerData d) {
        List<AssemblyRecipe> out = new ArrayList<>(); for (var g : groups(l)) { var c = chosen(g, d); if (c != g.get(0)) out.add(c.value()); else for (var h : g) if (l.getRecipeManager().byKey(h.id()).map(RecipeHolder::value).orElse(null) instanceof AssemblyRecipe) out.add(h.value()); } return out;
    }
    /** Guarda a escolha; escolher a padrao apaga a anterior. */
    public static void pick(Level l, PlayerData d, ResourceLocation id) { for (var g : groups(l)) for (var h : g) if (h.id().equals(id)) { if (h == g.get(0) || h.id().equals(g.get(0).id())) d.picks.remove(key(h.value())); else d.picks.put(key(h.value()), id); return; } }
    /** Todos os ingredientes que essas receitas podem pedir. */
    public static void ingredients(Level l, java.util.function.Consumer<Ingredient> to) { for (var h : extra(l)) h.value().ingredients().forEach(i -> to.accept(i.ingredient())); }
    private Variants() {}
}

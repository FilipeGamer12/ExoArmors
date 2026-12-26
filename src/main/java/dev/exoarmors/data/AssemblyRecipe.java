package dev.exoarmors.data;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.Reg;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Montagem na bancada: ingredientes + energia + tempo, liberada por uma pesquisa. */
public record AssemblyRecipe(List<SizedIngredient> ingredients, ItemStack result, int energy, int time, int order,
                             Optional<ResourceLocation> research, int station) implements Recipe<RecipeInput> {
    /** Estacao que a montagem exige quando o json nao diz: 0 nenhuma, 1 qualquer uma, 2 so a MK2. */
    private static int usual(ItemStack s) { return s.is(dev.exoarmors.Reg.SUITCASE.get()) ? 1 : !(s.getItem() instanceof dev.exoarmors.item.ExoArmorItem a) || a.suit.tier < 2 ? 0 : a.suit.tier < 4 ? 1 : 2; }
    public AssemblyRecipe { if (station < 0) station = usual(result); }
    /** Montagens que valem neste mundo, na ordem da tela: as das armaduras desligadas ficam de fora. */
    public static List<RecipeHolder<AssemblyRecipe>> all(Level l) { return l.getRecipeManager().getAllRecipesFor(Reg.ASSEMBLY.get()).stream().filter(h -> h.value().allowed()).sorted(Comparator.<RecipeHolder<AssemblyRecipe>>comparingInt(h -> h.value().order()).thenComparing(h -> h.id().toString())).toList(); }
    private boolean allowed() { dev.exoarmors.SuitType t = dev.exoarmors.SuitType.of(result); return t == null || t.enabled(); }
    @Override public boolean matches(RecipeInput in, Level l) { return false; }
    @Override public ItemStack assemble(RecipeInput in, HolderLookup.Provider r) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider r) { return result; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return Reg.ASSEMBLY_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return Reg.ASSEMBLY.get(); }
    @Override public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> l = NonNullList.create();
        ingredients.forEach(s -> l.add(s.ingredient()));
        return l;
    }

    public static final class Serializer implements RecipeSerializer<AssemblyRecipe> {
        /** Um ingrediente comum, ou {"choose": [{"mod": "create", "items": [...]}, ..., {"items": [...]}]}: vale a primeira opcao cujo mod esta presente. */
        private static final Codec<List<SizedIngredient>> ENTRY = new Codec<>() {
            @Override public <T> DataResult<com.mojang.datafixers.util.Pair<List<SizedIngredient>, T>> decode(DynamicOps<T> o, T in) {
                T pick = o.get(in, "choose").result().orElse(null);
                if (pick == null) return SizedIngredient.FLAT_CODEC.decode(o, in).map(q -> q.mapFirst(List::of));
                for (T c : o.getStream(pick).result().orElse(java.util.stream.Stream.empty()).toList()) {
                    String mod = o.get(c, "mod").flatMap(o::getStringValue).result().orElse(null);
                    if (mod != null && !ModList.get().isLoaded(mod)) continue;
                    var got = o.get(c, "items").flatMap(i -> SizedIngredient.FLAT_CODEC.listOf().decode(o, i));
                    if (mod == null || got.result().isPresent()) return got.map(q -> com.mojang.datafixers.util.Pair.of(q.getFirst(), in));
                    dev.exoarmors.ExoArmors.LOG.warn("Ingredientes de {} ignorados: {}", mod, got.error().map(DataResult.Error::message).orElse("")); // outra versao do mod
                }
                return DataResult.error(() -> "choose sem opcao valida");
            }
            @Override public <T> DataResult<T> encode(List<SizedIngredient> l, DynamicOps<T> o, T p) { return l.size() == 1 ? SizedIngredient.FLAT_CODEC.encode(l.get(0), o, p) : DataResult.error(() -> "lista"); }
        };
        public static final Codec<List<SizedIngredient>> ADAPTIVE = ENTRY.listOf(1, 9).comapFlatMap(l -> { List<SizedIngredient> r = l.stream().flatMap(List::stream).toList(); return r.isEmpty() || r.size() > 9 ? DataResult.error(() -> "de 1 a 9 ingredientes") : DataResult.success(r); }, l -> l.stream().map(List::of).toList());
        static final MapCodec<AssemblyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ADAPTIVE.fieldOf("ingredients").forGetter(AssemblyRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(AssemblyRecipe::result),
                Codec.INT.optionalFieldOf("energy", 0).forGetter(AssemblyRecipe::energy),
                Codec.INT.optionalFieldOf("time", 100).forGetter(AssemblyRecipe::time),
                Codec.INT.optionalFieldOf("order", 1000).forGetter(AssemblyRecipe::order),
                ResourceLocation.CODEC.optionalFieldOf("research").forGetter(AssemblyRecipe::research),
                Codec.INT.optionalFieldOf("station", -1).forGetter(AssemblyRecipe::station)
        ).apply(i, AssemblyRecipe::new));
        static final StreamCodec<RegistryFriendlyByteBuf, AssemblyRecipe> STREAM = StreamCodec.of((b, r) -> { Serializer.BASE.encode(b, r); b.writeVarInt(r.station); }, b -> { AssemblyRecipe r = Serializer.BASE.decode(b); return new AssemblyRecipe(r.ingredients, r.result, r.energy, r.time, r.order, r.research, b.readVarInt()); });
        private static final StreamCodec<RegistryFriendlyByteBuf, AssemblyRecipe> BASE = StreamCodec.composite(
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), AssemblyRecipe::ingredients,
                ItemStack.STREAM_CODEC, AssemblyRecipe::result,
                ByteBufCodecs.VAR_INT, AssemblyRecipe::energy,
                ByteBufCodecs.VAR_INT, AssemblyRecipe::time,
                ByteBufCodecs.VAR_INT, AssemblyRecipe::order,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), AssemblyRecipe::research,
                (a, b, c, d, e, f) -> new AssemblyRecipe(a, b, c, d, e, f, 0));
        @Override public MapCodec<AssemblyRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, AssemblyRecipe> streamCodec() { return STREAM; }
    }
}

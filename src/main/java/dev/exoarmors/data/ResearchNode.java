package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.ExoArmors;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** No da arvore de pesquisa. Vem de datapack: data/&lt;ns&gt;/exoarmors/research/*.json */
public record ResearchNode(Item icon, int x, int y, List<ResourceLocation> parents, List<Cost> cost,
                           List<SizedIngredient> items, int energy, List<String> features, boolean server) {
    public record Cost(int tier, int amount) {
        public static final Codec<Cost> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 3).fieldOf("tier").forGetter(Cost::tier),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("amount").forGetter(Cost::amount)).apply(i, Cost::new));
    }

    ResearchNode with(List<ResourceLocation> up, List<Cost> price) { return new ResearchNode(icon, x, y, up, price, items, energy, features, server); }
    public static final ResourceKey<Registry<ResearchNode>> KEY = ResourceKey.createRegistryKey(ExoArmors.id("research"));
    public static final Codec<ResearchNode> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(ResearchNode::icon),
            Codec.INT.fieldOf("x").forGetter(ResearchNode::x),
            Codec.INT.fieldOf("y").forGetter(ResearchNode::y),
            ResourceLocation.CODEC.listOf().optionalFieldOf("parents", List.of()).forGetter(ResearchNode::parents),
            Cost.CODEC.listOf().optionalFieldOf("cost", List.of()).forGetter(ResearchNode::cost),
            SizedIngredient.FLAT_CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(ResearchNode::items),
            Codec.INT.optionalFieldOf("energy", 0).forGetter(ResearchNode::energy),
            Codec.STRING.listOf().optionalFieldOf("features", List.of()).forGetter(ResearchNode::features),
            Codec.BOOL.optionalFieldOf("server", false).forGetter(ResearchNode::server)
    ).apply(i, ResearchNode::new));

    public static Component title(ResourceLocation id) { return Component.translatable("research." + id.toLanguageKey()); }
    public static Component desc(ResourceLocation id) { return Component.translatable("research." + id.toLanguageKey() + ".desc"); }
}

package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;

/** Progresso de pesquisa e docas vinculadas de um jogador. */
public final class PlayerData {
    public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.listOf().fieldOf("data").forGetter(d -> Arrays.stream(d.data).boxed().toList()),
            ResourceLocation.CODEC.listOf().fieldOf("unlocked").forGetter(d -> List.copyOf(d.unlocked)),
            ResourceLocation.CODEC.listOf().fieldOf("scanned").forGetter(d -> List.copyOf(d.scanned)),
            GlobalPos.CODEC.optionalFieldOf("dock").forGetter(d -> Optional.empty()), // formato da versao 0.1.0, so leitura
            GlobalPos.CODEC.listOf().optionalFieldOf("docks", List.of()).forGetter(d -> List.copyOf(d.docks)),
            Jervis.CODEC.optionalFieldOf("jervis").forGetter(d -> Optional.of(d.jervis)),
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).optionalFieldOf("picks", Map.of()).forGetter(d -> Map.copyOf(d.picks))
    ).apply(i, PlayerData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerData> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), d -> Arrays.stream(d.data).boxed().toList(),
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), d -> List.copyOf(d.unlocked),
            GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list()), d -> List.copyOf(d.docks), Jervis.STREAM, d -> d.jervis,
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ResourceLocation.STREAM_CODEC), d -> d.picks,
            (a, u, k, j, m) -> new PlayerData(a, u, List.of(), Optional.empty(), k, Optional.of(j), m));

    /** Indice 0 = dados de campo; 1..3 = telemetria coletada com a MK correspondente. */
    public final int[] data = new int[4];
    /** Fracoes de ponto que ainda nao fecharam um inteiro. */
    final double[] rest = new double[4];
    public final Set<ResourceLocation> unlocked = new LinkedHashSet<>();
    public final Set<ResourceLocation> scanned = new HashSet<>();
    /** A primeira e a usada mais recentemente. */
    public final List<GlobalPos> docks = new ArrayList<>();
    public Jervis jervis = new Jervis();
    /** Receita escolhida na bancada para cada item que tem mais de uma; sem entrada, vale a padrao. */
    public final HashMap<ResourceLocation, ResourceLocation> picks = new HashMap<>();

    public PlayerData() {}
    private PlayerData(List<Integer> d, List<ResourceLocation> u, List<ResourceLocation> s, Optional<GlobalPos> old, List<GlobalPos> docks, Optional<Jervis> j, Map<ResourceLocation, ResourceLocation> m) {
        picks.putAll(m);
        j.ifPresent(q -> jervis = q);
        for (int i = 0; i < Math.min(4, d.size()); i++) data[i] = d.get(i);
        u.forEach(k -> unlocked.add(dev.exoarmors.Legacy.id(k))); s.forEach(k -> scanned.add(dev.exoarmors.Legacy.id(k))); this.docks.addAll(docks);
        old.filter(o -> !this.docks.contains(o)).ifPresent(this.docks::add);
    }
}

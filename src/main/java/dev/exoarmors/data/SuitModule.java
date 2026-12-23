package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import dev.exoarmors.*;
import io.netty.buffer.ByteBuf;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;

/** Unidades instalaveis, do mod ou de addons (dev.exoarmors.api.ExoAddon). Custo e potencia sao os padroes da configuracao. */
public final class SuitModule implements Comparable<SuitModule> {
    /** Chamado a cada tick, no servidor, com o modulo ligado e a armadura energizada. Use module.pay(player) para cobrar a energia. */
    @FunctionalInterface public interface Ticker { void tick(ServerPlayer player, SuitModule module, int level); }
    /** Atributo do jogador somado enquanto o modulo estiver ativo: potencia x nivel x scale. */
    public record Bonus(Holder<Attribute> attribute, AttributeModifier.Operation operation, double scale) {}
    public static final int HELMET = 1, CHESTPLATE = 2, LEGGINGS = 4, BOOTS = 8;

    private static volatile List<SuitModule> all = List.of(); private static int own;
    public static final SuitModule BATTERY = mk("battery", 15, 1, 4, 0, .5, 0xFFC23C), SOLAR = mk("solar", 1, 1, 3, 0, 40, 0xFFC23C), LIFE_SUPPORT = mk("life_support", 1, 1, 1, 20, 0, 0x7FD8FF), NUTRITION = mk("nutrition", 1, 2, 1, 1500, 18, 0x7CE0A0),
        FILTER = mk("filter", 1, 2, 1, 500, 0, 0x7CE0A0), REGENERATION = mk("regeneration", 2, 2, 2, 2000, 1, 0x7CE0A0), THERMAL = mk("thermal", 2, 2, 1, 100, 0, 0x7FD8FF), REACTIVE = mk("reactive", 2, 1, 3, 800, 3, 0xFF7A5C), AMPLIFIER = mk("amplifier", 2, 2, 3, 0, .15, 0xFF7A5C),
        SHIELD_CORE = mk("shield_core", 2, 3, 2, 0, 10, 0xB862FF), SPRINT = mk("sprint", 4, 1, 3, 5, .12, 0x46D6C4), GYRO = mk("gyro", 4, 2, 1, 0, .5, 0x46D6C4), HYDRO = mk("hydro", 4, 2, 2, 5, .5, 0x46D6C4), JUMP = mk("jump", 8, 1, 3, 60, .1, 0x46D6C4), MAGNET = mk("magnet", 8, 2, 3, 20, 4, 0x46D6C4),
        GRAVITY = mk("gravity", 8, 2, 1, 10, 0, 0x7FD8FF),
        // Jervis: a partir da MK3. Os outros so entram na MK4.
        JERVIS = mk("jervis", 1, 3, 1, 5, 0, 0xFFD27A), FISSION = mk("fission", 2, 4, 1, 0, 20_000, 0x9BE84A), FUSION = mk("fusion", 2, 4, 1, 0, 100_000, 0x5AC8FF), TANK = mk("tank", 6, 4, 4, 0, 1, 0x4AA8E8), WATER_ABSORB = mk("water_absorb", 8, 4, 1, 0, 40, 0x4AA8E8),
        NETHER_KING = mk("nether_king", 1, 4, 1, 20, 0, 0xFF6A3A), SPACE_SHIFT = mk("space_shift", 2, 4, 1, 500_000, 0, 0xC08CFF), GODUS = mk("godus", 2, 4, 1, 0, 500, 0xFFF2B0),
        WIRELESS = mk("wireless", 4, 3, 4, 0, 5_000, 0xFFC23C), HEAT_VISION = mk("heat_vision", 1, 2, 1, 400, 0, 0xFF7A3A), MUFFLER = add(new SuitModule(ExoArmors.id("muffler"), b -> b.slots(15).free().power(0).color(0x9AA8B6)));
    /** So um reator cabe no peitoral. */
    public boolean reactor() { return this == FISSION || this == FUSION; }
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> INFINITY = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ExoArmors.id("infinity_blocks"));
    static { own = all.size(); }
    private static SuitModule mk(String id, int slots, int tier, int max, int cost, double power, int color) { return add(new SuitModule(ExoArmors.id(id), b -> b.slots(slots).tier(tier).max(max).cost(cost).power(power).color(color))); }

    public final ResourceLocation key; public final String id;
    /** Combinacao de pecas, MK minima, nivel maximo, custo em FE, potencia por nivel e cor. */
    public final int slots, tier, max, cost, color; public final double power;
    /** Nao conta nas vagas da peca. */
    public final boolean free;
    public final List<Bonus> attributes; public final Ticker ticker; private final BooleanSupplier when;

    public static final class Builder {
        private int slots = 15, tier = 1, max = 1, cost, color = 0x46D6C4; private double power = 1; private final List<Bonus> attributes = new ArrayList<>(); private Ticker ticker; private BooleanSupplier when = () -> true; private boolean free;
        /** Nao ocupa vaga na peca. */
        public Builder free() { free = true; return this; }
        /** Pecas que o aceitam: HELMET | CHESTPLATE | LEGGINGS | BOOTS. */
        public Builder slots(int s) { slots = s; return this; }
        /** MK minima, de 1 a 4. */
        public Builder tier(int t) { tier = t; return this; }
        /** Nivel maximo por peca. */
        public Builder max(int m) { max = m; return this; }
        /** FE gastos por pay(). */
        public Builder cost(int fe) { cost = fe; return this; }
        /** Potencia por nivel, lida com force(level). */
        public Builder power(double p) { power = p; return this; }
        public Builder color(int rgb) { color = rgb; return this; }
        public Builder attribute(Holder<Attribute> a, AttributeModifier.Operation op) { return attribute(a, op, 1); }
        public Builder attribute(Holder<Attribute> a, AttributeModifier.Operation op, double scale) { attributes.add(new Bonus(a, op, scale)); return this; }
        public Builder tick(Ticker t) { ticker = t; return this; }
        /** Some do jogo quando for falso, por exemplo sem outro mod instalado. */
        public Builder when(BooleanSupplier b) { when = b; return this; }
    }
    private SuitModule(ResourceLocation key, Consumer<Builder> how) {
        Builder b = new Builder(); how.accept(b); this.key = key; id = key.getPath(); slots = b.slots; tier = b.tier; max = b.max; cost = b.cost; color = b.color; power = b.power; attributes = List.copyOf(b.attributes); ticker = b.ticker; when = b.when; free = b.free;
    }
    private static synchronized SuitModule add(SuitModule m) {
        if (of(m.key.toString()) != null) throw new IllegalStateException("Modulo repetido: " + m.key);
        List<SuitModule> l = new ArrayList<>(all); l.add(m); if (own > 0) l.subList(own, l.size()).sort(Comparator.comparing(q -> q.key)); all = List.copyOf(l); return m;
    }
    public static SuitModule create(ResourceLocation key, Consumer<Builder> how) { return add(new SuitModule(key, how)); }

    public static List<SuitModule> values() { return all; }
    public static List<SuitModule> own() { return all.subList(0, own); }
    public static SuitModule of(String s) { ResourceLocation k = s.indexOf(':') < 0 ? ExoArmors.id(s) : ResourceLocation.tryParse(s); for (SuitModule m : all) if (m.key.equals(k)) return m; return null; }
    /** Como fica salvo: os do mod so com o nome curto, como sempre foi. */
    public String saved() { return addon() ? key.toString() : id; }
    public static final StreamCodec<ByteBuf, SuitModule> STREAM = net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8.map(SuitModule::of, m -> m.key.toString());

    public boolean addon() { return !key.getNamespace().equals(ExoArmors.ID); }
    public boolean fits(int slot) { return (slots & 1 << slot) != 0; }
    /** O estabilizador so tem o que fazer com o Ad Astra instalado. */
    public boolean available() { return this == GRAVITY ? net.neoforged.fml.ModList.get().isLoaded("ad_astra") : this == GODUS ? net.neoforged.fml.ModList.get().isLoaded("avaritia") || net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(INFINITY).filter(t -> t.size() > 0).isPresent() : when.getAsBoolean(); }
    public ExoConfig.Mod config() { return ExoConfig.MODULES.get(this); }
    public double force(int level) { return level * ExoConfig.get(config().power); }
    /** Cobra o custo configurado; falso se faltar energia. */
    public boolean pay(net.minecraft.world.entity.player.Player p) { return Suit.use(p, ExoConfig.get(config().cost)); }
    public MutableComponent title() { return Component.translatable("item." + key.getNamespace() + ".module_" + id); }
    public MutableComponent info() { return Component.translatable("module." + key.getNamespace() + "." + id); }
    @Override public int compareTo(SuitModule o) { return Integer.compare(all.indexOf(this), all.indexOf(o)); }
    @Override public String toString() { return key.toString(); }
}

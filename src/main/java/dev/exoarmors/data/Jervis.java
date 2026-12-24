package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.item.*;

/** Preferencias do Jervis de cada jogador. */
public final class Jervis {
    /** O que esta ligado. SPARE: o mordomo so mexe em itens que empilham. ONLY: a lista diz o que ele pode guardar, e nao o que deve deixar. */
    public static final int GUARD = 1, THREATS = 2, EMERGENCY = 4, AUTO = 8, SPARE = 16, ONLY = 32, REFILL = 64, VOICE = 128, START = THREATS | EMERGENCY | SPARE | REFILL | VOICE;
    /** De fabrica ele mexe na mochila, mas nao na barra. */
    public static final long PACK = 0xFFFFFFFFFL & ~0x1FFL;
    public static final int MARKS = 48, ITEMS = 54, ICONS = 12;
    /** icon: 0 a ICONS - 1, na ordem de textures/gui/nano.png. */
    public record Mark(String name, GlobalPos pos, int icon, int color) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("name").forGetter(Mark::name), GlobalPos.CODEC.fieldOf("pos").forGetter(Mark::pos), Codec.INT.optionalFieldOf("icon", 0).forGetter(Mark::icon), Codec.INT.optionalFieldOf("color", 0xFFD27A).forGetter(Mark::color)).apply(i, Mark::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mark> STREAM = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Mark::name, GlobalPos.STREAM_CODEC, Mark::pos, ByteBufCodecs.VAR_INT, Mark::icon, ByteBufCodecs.INT, Mark::color, Mark::new);
    }
    public int flags = START; public long slots = PACK; /** Avisos ligados: dev.exoarmors.JervisAlerts. */ public int alerts = dev.exoarmors.JervisAlerts.ALL;
    /** Funcoes que o servidor oferece agora (JervisFn). Nao e salvo: o servidor confere a cada segundo. */ public int link;
    public final LinkedHashSet<Item> items = new LinkedHashSet<>(); public final List<Mark> marks = new ArrayList<>();
    public Jervis() {}
    private Jervis(int f, long s, List<Item> i, List<Mark> m, int a) { alerts = a; flags = f; slots = s; items.addAll(i); marks.addAll(m); }
    public static final Codec<Jervis> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("flags").forGetter(j -> j.flags), Codec.LONG.fieldOf("slots").forGetter(j -> j.slots),
            BuiltInRegistries.ITEM.byNameCodec().listOf().fieldOf("items").forGetter(j -> List.copyOf(j.items)), Mark.CODEC.listOf().fieldOf("marks").forGetter(j -> List.copyOf(j.marks)), Codec.INT.optionalFieldOf("alerts", dev.exoarmors.JervisAlerts.ALL).forGetter(j -> j.alerts)).apply(i, Jervis::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Jervis> STREAM = StreamCodec.of((b, j) -> { Jervis.PREFS.encode(b, j); b.writeVarInt(j.link); }, b -> { Jervis j = Jervis.PREFS.decode(b); j.link = b.readVarInt(); return j; });
    private static final StreamCodec<RegistryFriendlyByteBuf, Jervis> PREFS = StreamCodec.composite(ByteBufCodecs.VAR_INT, j -> j.flags, ByteBufCodecs.VAR_LONG, j -> j.slots, ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list()), j -> List.copyOf(j.items), Mark.STREAM.apply(ByteBufCodecs.list()), j -> List.copyOf(j.marks), ByteBufCodecs.VAR_INT, j -> j.alerts, Jervis::new);
    public boolean has(int f) { return (flags & f) != 0; }
    public void flip(int f) { flags ^= f; }
    public boolean slot(int i) { return i >= 0 && i < 36 && (slots >> i & 1) != 0; }
    /** O mordomo pode guardar este item? */
    public boolean may(ItemStack s) { return !s.isEmpty() && (!has(SPARE) || s.getMaxStackSize() > 1) && items.contains(s.getItem()) == has(ONLY); }
}

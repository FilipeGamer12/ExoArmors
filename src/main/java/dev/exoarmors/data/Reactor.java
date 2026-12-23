package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.*;
import net.minecraft.world.item.ItemStack;

/** O reator no peitoral da MK4. out: FE/t agora; coolant e water: mB no tanque; heat: 0 a HOT; lock: ticks ate religar depois de um desligamento de emergencia; flags: AUTO e OFF. */
public record Reactor(int out, int coolant, int water, int heat, int lock, int flags) {
    /** AUTO: repoe varetas e agua com o que ha na mochila. OFF: desligado a mao. */
    public static final int AUTO = 1, OFF = 2;
    /** SURTO: liga a cada FE gasto. Sem ele, o reator so parte abaixo de 98% e segue ate encher. */
    public static final int SURGE = 4;
    public static final Reactor EMPTY = new Reactor(0, 0, 0, 0, 0, AUTO);
    public static final int HOT = 10_000;
    /** Sem Tanque; cada nivel soma mais uma vez. */
    public static final int COOLANT = 4_000, WATER = 1_000;
    public static final Codec<Reactor> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.optionalFieldOf("out", 0).forGetter(Reactor::out), Codec.INT.fieldOf("coolant").forGetter(Reactor::coolant), Codec.INT.fieldOf("water").forGetter(Reactor::water), Codec.INT.fieldOf("heat").forGetter(Reactor::heat), Codec.INT.fieldOf("lock").forGetter(Reactor::lock), Codec.INT.optionalFieldOf("flags", AUTO).forGetter(Reactor::flags)).apply(i, Reactor::new));
    public static final StreamCodec<ByteBuf, Reactor> STREAM = StreamCodec.composite(ByteBufCodecs.VAR_INT, Reactor::out, ByteBufCodecs.VAR_INT, Reactor::coolant, ByteBufCodecs.VAR_INT, Reactor::water, ByteBufCodecs.VAR_INT, Reactor::heat, ByteBufCodecs.VAR_INT, Reactor::lock, ByteBufCodecs.VAR_INT, Reactor::flags, Reactor::new);
    public static Reactor of(ItemStack chest) { return chest.getOrDefault(dev.exoarmors.Reg.REACTOR.get(), EMPTY); }
    public boolean has(int f) { return (flags & f) != 0; }
    public Reactor flip(int f) { return new Reactor(out, coolant, water, heat, lock, flags ^ f); }
    public Reactor out(int v) { return new Reactor(v, coolant, water, heat, lock, flags); }
    public Reactor coolant(int v) { return new Reactor(out, v, water, heat, lock, flags); }
    public Reactor water(int v) { return new Reactor(out, coolant, v, heat, lock, flags); }
    public Reactor heat(int v) { return new Reactor(out, coolant, water, Math.clamp(v, 0, HOT), lock, flags); }
    public Reactor lock(int v) { return new Reactor(out, coolant, water, heat, Math.max(0, v), flags); }
    /** Quantas vezes a capacidade base cabe, com os Tanques das pecas vestidas. */
    public static int size(net.minecraft.world.entity.LivingEntity e) { int n = 1; for (var s : dev.exoarmors.Suit.SLOTS) { Modules m = Modules.of(e.getItemBySlot(s)); if (m.on(SuitModule.TANK)) n += m.level(SuitModule.TANK); } return n; }
}

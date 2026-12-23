package dev.exoarmors;

import dev.exoarmors.data.Paint;
import io.netty.buffer.ByteBuf;
import java.util.*;
import java.util.function.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/** Uma armadura: as tres do mod ou a de um addon (dev.exoarmors.api.ExoAddon). A base diz de quem ela herda ataques, HUD e animacoes. */
public final class SuitType implements Comparable<SuitType> {
    /** Uso proprio de uma habilidade, no servidor. A energia e a espera ja foram cobradas. */
    @FunctionalInterface public interface Action { void use(ServerPlayer player, SuitType suit); }

    private static volatile List<SuitType> all = List.of();
    public static final SuitType MK1 = add(new SuitType(ExoArmors.id("mk1"), null, b -> b.tier(1).color(0xFF962C).paint(null).repair(() -> Reg.REINFORCED_PLATE.get())));
    public static final SuitType MK2 = add(new SuitType(ExoArmors.id("mk2"), null, b -> b.tier(2).color(0x54E8FF).paint(new Paint(0xCED3D8, 0x264280, 0x54E8FF)).repair(() -> Reg.CERAMIC.get()).stats(s -> {
        s.capacity = 500_000; s.chargeRate = 4_000; s.primaryDamage = 7; s.punch = 9; s.primaryCost = 400; s.primaryCooldown = 9; s.secondaryCost = 12_000; s.secondaryCooldown = 120; s.reduction = .4; s.energyPerDamage = 400;
        s.mineSpeed = 9; s.mineTier = "diamond"; s.moveSpeed = .2; s.flightSpeed = 1.3; s.moduleSlots = 4; s.armor = new int[]{3, 8, 6, 3}; s.toughness = 2.5f; s.knockback = .05f; s.durability = 40;
    })));
    public static final SuitType MK3 = add(new SuitType(ExoArmors.id("mk3"), null, b -> b.tier(3).color(0xB862FF).paint(new Paint(0x545766, 0x9296A6, 0xB862FF)).repair(() -> Reg.HEXALLOY.get()).stats(s -> {
        s.capacity = 2_000_000; s.chargeRate = 20_000; s.primaryDamage = 9; s.punch = 14; s.primaryCost = 600; s.primaryCooldown = 5; s.secondaryDamage = 26; s.secondaryCost = 25_000; s.secondaryCooldown = 160; s.reduction = .6; s.energyPerDamage = 900;
        s.mineSpeed = 16; s.mineTier = "netherite"; s.moveSpeed = .35; s.flightSpeed = 1.9; s.callable = true; s.moduleSlots = 6; s.armor = new int[]{4, 9, 7, 4}; s.toughness = 4; s.knockback = .1f; s.durability = 60;
        s.beamDamage = 78; s.beamTicks = 26; s.beamCost = 18_000; s.beamCooldown = 80;
    })));

    /** Nome completo (mod:armadura), nome curto e nivel de tecnologia, de 1 a 3. */
    public final ResourceLocation key; public final String id; public final int tier, color;
    /** MK1, MK2 ou MK3. */
    public final SuitType base;
    /** Pintura de fabrica; nula se a armadura nao aceita pintura. */
    public final Paint paint; public final Supplier<Item> repair; final SuitStats stats;
    /** Pesquisa que libera a armadura na tela da bancada. */
    public final ResourceLocation research; public final Action primary, secondary;

    public static final class Builder {
        private int tier, color; private Paint paint; private Supplier<Item> repair; private final SuitStats stats; private ResourceLocation research; private Action primary, secondary;
        private Builder(SuitType b, ResourceLocation key) { stats = b == null ? new SuitStats() : b.stats.copy(); if (b != null) { tier = b.tier; color = b.color; paint = b.paint; repair = b.repair; } research = key.withSuffix("_frame"); }
        /** De 1 a 3: dados que ela coleta, modulos que aceita e cor na bancada. */
        public Builder tier(int t) { if (t < 1 || t > 3) throw new IllegalArgumentException("tier deve ser de 1 a 3: " + t); tier = t; return this; }
        public Builder color(int rgb) { color = rgb; return this; }
        /** Cores de fabrica: blindagem, detalhes e luzes. Nulo: nao aceita pintura e usa a textura como ela e. */
        public Builder paint(Paint p) { paint = p; return this; }
        public Builder repair(Supplier<Item> i) { repair = i; return this; }
        public Builder stats(Consumer<SuitStats> s) { s.accept(stats); return this; }
        public Builder research(ResourceLocation r) { research = r; return this; }
        /** Troca o ataque principal; repete enquanto a tecla estiver apertada. */
        public Builder primary(Action a) { primary = a; return this; }
        /** Troca o especial. */
        public Builder secondary(Action a) { secondary = a; return this; }
    }

    private SuitType(ResourceLocation key, SuitType base, Consumer<Builder> how) {
        Builder b = new Builder(base, key); how.accept(b);
        this.key = key; id = key.getPath(); this.base = base == null ? this : base.base; tier = b.tier; color = b.color; paint = b.paint; repair = b.repair; stats = b.stats; research = b.research; primary = b.primary; secondary = b.secondary;
    }
    private static synchronized SuitType add(SuitType t) {
        for (SuitType q : all) if (q.key.equals(t.key)) throw new IllegalStateException("Armadura repetida: " + t.key);
        List<SuitType> l = new ArrayList<>(all); l.add(t); if (l.size() > 3) l.subList(3, l.size()).sort(Comparator.comparing(q -> q.key)); // os mods carregam em paralelo: a ordem nao pode depender disso
        all = List.copyOf(l); return t;
    }
    static SuitType create(ResourceLocation key, SuitType base, Consumer<Builder> how) { return add(new SuitType(key, Objects.requireNonNull(base, "base"), how)); }

    public static List<SuitType> values() { return all; }
    static List<SuitType> own() { return List.of(MK1, MK2, MK3); }
    public static SuitType of(ResourceLocation key) { for (SuitType t : all) if (t.key.equals(key)) return t; return null; }
    public static final StreamCodec<ByteBuf, SuitType> STREAM = ResourceLocation.STREAM_CODEC.map(SuitType::of, t -> t.key);

    /** t e a armadura b ou descende dela; nulo nunca e. */
    public static boolean like(SuitType t, SuitType b) { return t != null && t.base == b; }
    public boolean addon() { return base != this; }
    /** 0 a 2, pela base. */
    public int index() { return base == MK1 ? 0 : base == MK2 ? 1 : 2; }
    public ExoConfig.Suit config() { return ExoConfig.of(this); }
    /** Chave de traducao no espaco do mod dono: suit.meuaddon.falcao. */
    public String lang(String prefix) { return prefix + "." + key.getNamespace() + "." + id; }
    public MutableComponent title() { return Component.translatable(lang("suit")); }
    @Override public int compareTo(SuitType o) { return Integer.compare(all.indexOf(this), all.indexOf(o)); }
    @Override public String toString() { return key.toString(); }
}

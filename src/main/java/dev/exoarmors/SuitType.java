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

    private static volatile List<SuitType> all = List.of(); private static final int OWN = 8;
    public static final SuitType MK1 = add(new SuitType(ExoArmors.id("mk1"), null, b -> b.tier(1).color(0xFF962C).paint(null).repair(() -> Reg.REINFORCED_PLATE.get())));
    /** Toupeira, a escavadora: broca, garra e dez segundos de lava. Fraca em combate. */
    public static final SuitType MK15 = add(new SuitType(ExoArmors.id("mk15"), MK1, b -> b.color(0xFFB040).primary((p, t) -> Mole.drill(p)).secondary((p, t) -> Mole.pulse(p)).stats(s -> {
        s.air = 15; s.capacity = 150_000; s.chargeRate = 750; s.primaryDamage = 2.5; s.primaryCost = 100; s.primaryCooldown = 5; s.secondaryCost = 1_500; s.secondaryCooldown = 120; s.punch = 3; s.reduction = .15; s.moveSpeed = -.12; s.mineSpeed = 14; s.mineTier = "diamond"; s.armor = new int[]{2, 6, 5, 2}; s.toughness = .5f; s.knockback = .25f;
    })));
    public static final SuitType MK2 = add(new SuitType(ExoArmors.id("mk2"), null, b -> b.tier(2).color(0x54E8FF).paint(new Paint(0xCED3D8, 0x264280, 0x54E8FF)).repair(() -> Reg.CERAMIC.get()).stats(s -> {
        s.air = 300; s.hoverCost = 120; s.boostCost = 360; s.energyUse = 1.5; s.capacity = 500_000; s.chargeRate = 4_000; s.primaryDamage = 7; s.punch = 9; s.primaryCost = 400; s.primaryCooldown = 9; s.secondaryCost = 12_000; s.secondaryCooldown = 120; s.reduction = .4; s.bulletLimit = Ballistics.RIFLE; s.energyPerDamage = 400;
        s.mineSpeed = 9; s.mineTier = "diamond"; s.moveSpeed = .2; s.flightSpeed = 1.3; s.moduleSlots = 4; s.armor = new int[]{3, 8, 6, 3}; s.toughness = 2.5f; s.knockback = .05f; s.durability = 40;
    })));
    /** A maleta: uma MK2 leve e fragil, sem feixe e sem vedacao, que se veste em qualquer lugar. */
    public static final SuitType MK25 = add(new SuitType(ExoArmors.id("mk25"), MK2, b -> b.color(0xE2606A).paint(new Paint(0xC6CBD1, 0x962228, 0x96E2FF)).repair(() -> Reg.REINFORCED_PLATE.get()).stats(s -> {
        s.capacity = 300_000; s.primaryDamage = 5; s.punch = 6; s.reduction = .22; s.bulletLimit = Ballistics.LIGHT; s.energyPerDamage = 550; s.mineSpeed = 7; s.moveSpeed = .25; s.armor = new int[]{2, 5, 4, 2}; s.toughness = 1; s.knockback = 0; s.durability = 20;
    })));
    /** DeepSea, a mergulhadora: nado rapido, arpao e sonar. No ar, so um voo baixo. */
    public static final SuitType MK26 = add(new SuitType(ExoArmors.id("mk26"), MK2, b -> b.color(0x60F0D6).paint(new Paint(0x204E62, 0xE8B638, 0x60F0D6)).secondary((p, t) -> Deep.sonar(p)).stats(s -> {
        s.air = 1800; s.primaryCooldown = 6; s.capacity = 400_000; s.secondaryCost = 6_000; s.secondaryCooldown = 120; s.punch = 5; s.reduction = .3; s.bulletLimit = Ballistics.LIGHT; s.moveSpeed = 0; s.flightSpeed = 70 / 72d; s.hoverCost = 160; s.boostCost = 160; s.armor = new int[]{2, 7, 5, 2}; s.toughness = 1.5f;
    })));
    public static final SuitType MK3 = add(new SuitType(ExoArmors.id("mk3"), null, b -> b.tier(3).color(0xB862FF).paint(new Paint(0x545766, 0x9296A6, 0xB862FF)).repair(() -> Reg.HEXALLOY.get()).stats(s -> {
        s.air = 300; s.hoverCost = 1_000; s.boostCost = 2_500; s.energyUse = 3; s.capacity = 2_000_000; s.chargeRate = 20_000; s.primaryDamage = 9; s.punch = 14; s.primaryCost = 600; s.primaryCooldown = 5; s.secondaryDamage = 26; s.secondaryCost = 25_000; s.secondaryCooldown = 160; s.reduction = .6; s.bulletLimit = Ballistics.HEAVY; s.energyPerDamage = 900;
        s.mineSpeed = 16; s.mineTier = "netherite"; s.moveSpeed = .35; s.flightSpeed = 1.9; s.callable = true; s.moduleSlots = 6; s.armor = new int[]{4, 9, 7, 4}; s.toughness = 4; s.knockback = .1f; s.durability = 60;
        s.beamDamage = 78; s.beamTicks = 26; s.beamCost = 18_000; s.beamCooldown = 80;
    })));
    /** Operaria: quatro abelhas que constroem. Voa e atende ao chamado como a MK3, mas nao tem arma nem escudo. */
    public static final SuitType MK36 = add(new SuitType(ExoArmors.id("mk36"), MK3, b -> b.color(0xFFC448).paint(new Paint(0xE2AA34, 0x3A3C46, 0xFFC448)).primary((p, t) -> {}).secondary((p, t) -> {}).stats(s -> {
        s.primaryDamage = 0; s.primaryCost = 100; s.secondaryCost = 0; s.punch = 4; s.reduction = .3; s.bulletLimit = Ballistics.RIFLE; s.moveSpeed = .25; s.flightSpeed = 1.5; s.armor = new int[]{2, 7, 5, 2}; s.toughness = 2; s.knockback = 0; s.durability = 40;
    })));
    /** Descende da MK3: herda armas, voo e escudo, e sai de um Nucleo Nano. */
    public static final SuitType MK4 = add(new SuitType(ExoArmors.id("mk4"), MK3, b -> b.tier(4).color(0x3CFFB4).paint(new Paint(0x262E42, 0xB4BDCC, 0x3CFFB4)).repair(() -> Reg.NANO_BRAIN.get()).stats(s -> {
        s.air = 900; s.hoverCost = 5_600; s.boostCost = 11_000; s.energyUse = 6; s.capacity = 8_000_000; s.chargeRate = 100_000; s.primaryDamage = 18; s.punch = 30; s.primaryCooldown = 4; s.secondaryDamage = 60; s.secondaryCooldown = 100; s.reduction = .85; s.bulletLimit = Ballistics.SHELL; s.energyPerDamage = 600;
        s.mineSpeed = 28; s.moveSpeed = .5; s.flightSpeed = 2.6; s.moduleSlots = 8; s.armor = new int[]{6, 12, 9, 6}; s.toughness = 6; s.knockback = .2f; s.durability = 120;
        s.beamDamage = 160; s.beamTicks = 18; s.beamCost = 25_000; s.beamCooldown = 50;
    })));

    /** Nome completo (mod:armadura), nome curto e nivel de tecnologia, de 1 a 4. */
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
        /** De 1 a 4: dados que ela coleta (a partir da 3, os da MK3), modulos que aceita e cor na bancada. */
        public Builder tier(int t) { if (t < 1 || t > 4) throw new IllegalArgumentException("tier deve ser de 1 a 4: " + t); tier = t; return this; }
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
        List<SuitType> l = new ArrayList<>(all); l.add(t); if (l.size() > OWN) l.subList(OWN, l.size()).sort(Comparator.comparing(q -> q.key)); // os mods carregam em paralelo: a ordem nao pode depender disso
        all = List.copyOf(l); return t;
    }
    static SuitType create(ResourceLocation key, SuitType base, Consumer<Builder> how) { return add(new SuitType(key, Objects.requireNonNull(base, "base"), how)); }

    public static List<SuitType> values() { return all; }
    static List<SuitType> own() { return List.of(MK1, MK15, MK2, MK25, MK26, MK3, MK36, MK4); }
    public static SuitType of(ResourceLocation key) { for (SuitType t : all) if (t.key.equals(key)) return t; return null; }
    public static final StreamCodec<ByteBuf, SuitType> STREAM = ResourceLocation.STREAM_CODEC.map(SuitType::of, t -> t.key);

    /** t e a armadura b ou descende dela; nulo nunca e. */
    public static boolean like(SuitType t, SuitType b) { return t != null && t.base == b; }
    public boolean addon() { return base != this; }
    /** Variacao do proprio mod, otima numa coisa e fraca no resto; tem ataques proprios. */
    public boolean specialist() { return this == MK15 || this == MK26 || this == MK25 || this == MK36; }
    /** MK3 e quem herda as armas dela: feixe, escudo e zangoes. */
    public static boolean fights(SuitType t) { return like(t, MK3) && t != MK36; }
    /** Tem escudo: quem luta e a Operaria, que so sabe se defender. */
    public static boolean shields(SuitType t) { return fights(t) || t == MK36; }
    /** Capacetes com lanterna. */
    public static boolean lamp(SuitType t) { return t == MK15 || t == MK26; }
    /** As que se vestem na Doca MK1, ou entrando nelas abertas. */
    public static boolean steam(SuitType t) { return t == MK1 || t == MK15; }
    /** 0 a 3: a MK4 tem o proprio, as de addons seguem a base. */
    public int index() { return this == MK4 ? 3 : base == MK1 ? 0 : base == MK2 ? 1 : 2; }
    public ExoConfig.Suit config() { return ExoConfig.of(this); }
    /** Falso quando a configuracao do mundo desligou esta armadura. */
    public boolean enabled() { return ExoConfig.get(config().enabled); }
    /** Armadura que este item e ou carrega: uma peca, a maleta ou o Nucleo Nano; nulo para o resto. */
    public static SuitType of(net.minecraft.world.item.ItemStack s) { return s.is(Reg.SUITCASE.get()) ? MK25 : s.is(Reg.NANO_CORE.get()) ? MK4 : Suit.type(s); }
    /** Nome para o arquivo de configuracao. */
    public String name() { return this == MK15 ? "MK1.5" : this == MK26 ? "MK2.6" : this == MK25 ? "MK2.5" : this == MK36 ? "MK3.6" : id.toUpperCase(Locale.ROOT); }
    /** Chave de traducao no espaco do mod dono: suit.meuaddon.falcao. */
    public String lang(String prefix) { return prefix + "." + key.getNamespace() + "." + id; }
    public MutableComponent title() { return Component.translatable(lang("suit")); }
    @Override public int compareTo(SuitType o) { return Integer.compare(all.indexOf(this), all.indexOf(o)); }
    @Override public String toString() { return key.toString(); }
}

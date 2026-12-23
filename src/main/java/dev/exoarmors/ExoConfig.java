package dev.exoarmors;

import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.*;

/** SERVER: regras do mundo (sincronizadas com os clientes). CLIENT: aparencia do HUD. */
public final class ExoConfig {
    public static final ModConfigSpec SERVER;
    public static final ModConfigSpec CLIENT;

    public static final class Suit {
        public IntValue beamTicks, beamCost, beamCooldown, capacity, chargeRate, primaryCost, secondaryCost, primaryCooldown, secondaryCooldown, energyPerDamage;
        public DoubleValue beamDamage, primaryDamage, secondaryDamage, punch, reduction, mineSpeed, moveSpeed, flightSpeed;
        public ConfigValue<String> mineTier;
        public BooleanValue callable;
        public IntValue moduleSlots;
    }
    /** Ajustes de um modulo. */
    public static final class Mod { public BooleanValue enabled; public IntValue max, cost; public DoubleValue power; }
    public static final Map<dev.exoarmors.data.SuitModule, Mod> MODULES = new java.util.concurrent.ConcurrentHashMap<>();

    public static final Map<SuitType, Suit> SUITS = new java.util.concurrent.ConcurrentHashMap<>();
    public static final IntValue HOVER_COST, BOOST_COST, NIGHT_VISION_COST, MINE_COST, SHIELD_COST, STEAM_JUMP_COST, BEAM_CHARGE_TICKS, BEAM3_CHARGE, BEAM3_COST, BEAM3_COOLDOWN, BEAM_RANGE, BEAM_BLOCKS, MAX_DOCKS, SHIELD_WINDOW, SHIELD_RESTORE;
    public static final DoubleValue DATA_MULTIPLIER, STEAM_JUMP_POWER, BEAM_DAMAGE, BEAM3_DAMAGE, BEAM_RADIUS, BEAM_HARDNESS, BENCH_RESERVE, PUNCH_ARMED, SHIELD_LIMIT;
    public static final BooleanValue REQUIRE_RESEARCH, CROSS_DIMENSION_CALL, BENCH_USES_NEIGHBORS, ABILITIES_BREAK_BLOCKS, BEAM_BREAKS, MK2_DOCK_ONLY, DEATH_RETURN, BENCH_AUTO_PARTS, BENCH_ASKS, HERO_LANDING;
    public static final IntValue DATA_PER_ORE, DATA_PER_CRAFT, DATA_PER_KILL, DATA_PER_SCAN, DATA_FLIGHT_SECONDS, DATA_BLOCKS, BENCH_CAPACITY, DOCK_CAPACITY, DOCK_RATE, DOCK_USE_COST, LINK_RATE, RACK_CAPACITY, RACK_RATE, RACK_USE_COST, GENERATOR_RATE, SCAN_RANGE;

    public static final BooleanValue HUD_ENABLED, HUD_TEXT_SHADOW, HUD_BRACKETS, HUD_BOOT, HUD_SUIT_COLOR, HUD_CLOCK, HUD_REPLACE, FLIGHT_FOV, FIRST_PERSON_ARM, DATA_POPUPS, DOCK_CAMERA, CAMERA_SHAKE;
    public static final DoubleValue HUD_SCALE, HUD_OPACITY;
    public static final ConfigValue<String> HUD_COLOR;
    public static final IntValue THREAT_RANGE, MAX_BRACKETS;
    public static final ConfigValue<List<? extends String>> HUD_LAYOUT;

    static {
        Builder b = new Builder();
        for (SuitType t : SuitType.own()) suit(b, t);
        b.push("abilities");
        HOVER_COST = b.comment("FE/t pairando").defineInRange("hoverCost", 40, 0, Integer.MAX_VALUE);
        BOOST_COST = b.comment("FE/t em impulso").defineInRange("boostCost", 160, 0, Integer.MAX_VALUE);
        NIGHT_VISION_COST = b.defineInRange("nightVisionCost", 5, 0, Integer.MAX_VALUE);
        MINE_COST = b.comment("FE por bloco minerado").defineInRange("mineCost", 80, 0, Integer.MAX_VALUE);
        SHIELD_COST = b.comment("FE por ponto de dano bloqueado pelo escudo").defineInRange("shieldCost", 2_500, 0, Integer.MAX_VALUE);
        SHIELD_LIMIT = b.comment("Dano que o escudo aguenta dentro da janela; acima disso ele quebra (0 = nunca quebra)").defineInRange("shieldLimit", 20.0, 0, 1_000_000);
        SHIELD_WINDOW = b.comment("Janela, em ticks, em que o dano do escudo se acumula").defineInRange("shieldWindow", 60, 1, 1200);
        SHIELD_RESTORE = b.comment("Ticks ate um escudo quebrado voltar").defineInRange("shieldRestore", 300, 1, 72_000);
        DEATH_RETURN = b.comment("Ao morrer, as pecas chamaveis voltam para a doca vinculada em vez de cair").define("returnOnDeath", true);
        STEAM_JUMP_COST = b.defineInRange("steamJumpCost", 1_500, 0, Integer.MAX_VALUE);
        STEAM_JUMP_POWER = b.defineInRange("steamJumpPower", 1.15, 0, 5);
        ABILITIES_BREAK_BLOCKS = b.comment("Mineracao em area 3x3 permitida").define("areaMining", true);
        CROSS_DIMENSION_CALL = b.comment("Chamar a armadura de outra dimensao").define("crossDimensionCall", true);
        BEAM_CHARGE_TICKS = b.comment("Ticks para carregar o feixe da MK2 (20 = 1 segundo)").defineInRange("beamChargeTicks", 40, 1, 400);
        BEAM_DAMAGE = b.comment("Dano do feixe carregado da MK2").defineInRange("beamDamage", 60.0, 0, 100_000);
        BEAM3_DAMAGE = b.comment("Dano do feixe carregado da MK3").defineInRange("mk3BeamDamage", 78.0, 0, 100_000);
        BEAM3_CHARGE = b.comment("Ticks para carregar o feixe da MK3").defineInRange("mk3BeamChargeTicks", 26, 1, 400);
        BEAM3_COST = b.comment("FE por feixe da MK3").defineInRange("mk3BeamCost", 18_000, 0, Integer.MAX_VALUE);
        BEAM3_COOLDOWN = b.comment("Ticks de espera entre feixes da MK3").defineInRange("mk3BeamCooldown", 80, 1, 12_000);
        BEAM_RANGE = b.defineInRange("beamRange", 64, 4, 160);
        BEAM_BREAKS = b.comment("O feixe quebra blocos").define("beamBreaksBlocks", true);
        BEAM_RADIUS = b.comment("Raio do tunel aberto pelo feixe").defineInRange("beamRadius", 1.5, .1, 5);
        BEAM_BLOCKS = b.comment("Maximo de blocos quebrados por feixe").defineInRange("beamMaxBlocks", 160, 0, 4096);
        BEAM_HARDNESS = b.comment("Dureza maxima que o feixe quebra (pedra 1.5, bloco de ferro 5, obsidiana 50)").defineInRange("beamMaxHardness", 25.0, 0, 1000);
        PUNCH_ARMED = b.comment("Fracao do bonus de soco que vale ao atacar com um item na mao").defineInRange("punchWithItem", .5, 0, 1);
        MK2_DOCK_ONLY = b.comment("A MK2 so pode ser vestida na doca").define("mk2DockOnly", true);
        MAX_DOCKS = b.comment("Docas vinculadas por jogador").defineInRange("maxLinkedDocks", 8, 1, 32);
        SCAN_RANGE = b.defineInRange("scanRange", 48, 4, 128);
        b.pop().push("research");
        REQUIRE_RESEARCH = b.comment("false = tudo liberado desde o inicio").define("requireResearch", true);
        DATA_MULTIPLIER = b.comment("Multiplicador global de dados").defineInRange("dataMultiplier", 1.0, 0, 1000);
        DATA_PER_KILL = b.defineInRange("dataPerKill", 4, 0, 10_000);
        DATA_PER_ORE = b.comment("Dados de campo por minerio quebrado sem armadura").defineInRange("dataPerOre", 2, 0, 10_000);
        DATA_PER_CRAFT = b.comment("Dados de campo ao fabricar um item pela primeira vez").defineInRange("dataPerNewCraft", 1, 0, 10_000);
        DATA_PER_SCAN = b.comment("Dados ao escanear algo pela primeira vez").defineInRange("dataPerScan", 3, 0, 10_000);
        DATA_FLIGHT_SECONDS = b.comment("Segundos de voo por dado").defineInRange("flightSecondsPerData", 4, 1, 3600);
        DATA_BLOCKS = b.comment("Blocos minerados por dado").defineInRange("blocksPerData", 6, 1, 10_000);
        b.pop().push("machines");
        BENCH_CAPACITY = b.defineInRange("benchCapacity", 200_000, 1000, Integer.MAX_VALUE);
        BENCH_USES_NEIGHBORS = b.comment("A bancada usa itens de inventarios e redes (AE2/RS) encostados nela").define("benchUsesNeighbors", true);
        BENCH_AUTO_PARTS = b.comment("A bancada fabrica sozinha as pecas intermediarias que faltarem").define("benchAutoParts", true);
        BENCH_ASKS = b.comment("O que faltar e a rede (AE2/RS) souber fabricar e encomendado a ela").define("benchAsksNetwork", true);
        DOCK_CAPACITY = b.defineInRange("dockCapacity", 1_000_000, 1000, Integer.MAX_VALUE);
        DOCK_RATE = b.comment("FE/t que a doca envia a cada peca").defineInRange("dockRate", 5_000, 1, Integer.MAX_VALUE);
        DOCK_USE_COST = b.comment("FE por operacao da doca MK2: vestir, guardar, bau, pintura e chamada").defineInRange("dockUseCost", 5_000, 0, Integer.MAX_VALUE);
        LINK_RATE = b.comment("FE/t que a bancada envia a cada doca ligada a ela").defineInRange("linkRate", 2_000, 0, Integer.MAX_VALUE);
        BENCH_RESERVE = b.comment("Fracao da energia que a bancada guarda para si antes de abastecer docas").defineInRange("benchReserve", .25, 0, 1);
        HERO_LANDING = b.comment("Pouso pesado ao voar contra o chao").define("heroLanding", true);
        RACK_CAPACITY = b.comment("Doca MK1").defineInRange("rackCapacity", 60_000, 1000, Integer.MAX_VALUE);
        RACK_RATE = b.comment("FE/t que a doca MK1 envia a cada peca").defineInRange("rackRate", 250, 1, Integer.MAX_VALUE);
        RACK_USE_COST = b.comment("FE para abrir a armadura na doca MK1").defineInRange("rackUseCost", 500, 0, Integer.MAX_VALUE);
        GENERATOR_RATE = b.comment("FE/t do gerador a vapor").defineInRange("generatorRate", 60, 1, Integer.MAX_VALUE);
        b.pop().comment("Modulos: custo em FE e potencia por nivel").push("modules");
        for (var m : dev.exoarmors.data.SuitModule.own()) module(b, m);
        b.pop();
        SERVER = b.build();

        Builder c = new Builder();
        c.push("hud");
        HUD_ENABLED = c.define("enabled", true);
        HUD_SCALE = c.defineInRange("scale", 1.0, .5, 2.0);
        HUD_OPACITY = c.defineInRange("opacity", .9, .1, 1.0);
        HUD_SUIT_COLOR = c.comment("Usa a cor da armadura; se false usa 'color'").define("useSuitColor", true);
        HUD_COLOR = c.comment("Cor em hexadecimal, ex: 54E8FF").define("color", "54E8FF");
        HUD_TEXT_SHADOW = c.define("textShadow", true);
        HUD_BRACKETS = c.comment("Marcadores em volta de ameacas").define("brackets", true);
        MAX_BRACKETS = c.defineInRange("maxBrackets", 6, 0, 64);
        THREAT_RANGE = c.defineInRange("threatRange", 24, 4, 96);
        HUD_BOOT = c.comment("Animacao de inicializacao ao vestir o capacete").define("bootAnimation", true);
        HUD_REPLACE = c.comment("Com a armadura, o painel do ExoArmors toma o lugar do Jade e parecidos").define("replaceTooltips", true);
        HUD_CLOCK = c.define("clock", true);
        DATA_POPUPS = c.comment("Aviso na tela ao ganhar dados de pesquisa").define("dataPopups", true);
        HUD_LAYOUT = c.comment("modulo;ancoraX;ancoraY;ligado (0-1). Edite no jogo pela tela do HUD").defineListAllowEmpty("layout", List.of(), () -> "", o -> o instanceof String);
        c.pop().push("visual");
        FLIGHT_FOV = c.define("flightFov", true);
        DOCK_CAMERA = c.comment("Camera frontal enquanto a doca veste a armadura").define("dockCamera", true);
        CAMERA_SHAKE = c.define("cameraShake", true);
        FIRST_PERSON_ARM = c.comment("Mostra a manopla em primeira pessoa").define("firstPersonGauntlet", true);
        c.pop();
        CLIENT = c.build();
    }

    /** Escreve a secao de uma armadura; os addons usam a mesma no arquivo deles. */
    static void suit(Builder b, SuitType t) {
            SuitStats d = t.stats; Suit s = new Suit();
            b.comment("Atributos da " + t.id.toUpperCase()).push(t.id);
            s.capacity = b.comment("Energia (FE) por peca").defineInRange("capacity", d.capacity, 1000, Integer.MAX_VALUE);
            s.chargeRate = b.comment("FE/t que cada peca aceita").defineInRange("chargeRate", d.chargeRate, 1, Integer.MAX_VALUE);
            s.primaryDamage = b.defineInRange("primaryDamage", d.primaryDamage, 0, 10_000);
            s.punch = b.comment("Dano somado ao soco enquanto a armadura tem energia").defineInRange("punchDamage", d.punch, 0, 10_000);
            s.primaryCost = b.defineInRange("primaryCost", d.primaryCost, 0, Integer.MAX_VALUE);
            s.primaryCooldown = b.comment("Ticks entre disparos").defineInRange("primaryCooldown", d.primaryCooldown, 1, 1200);
            if (t.addon() || t == SuitType.MK1) s.secondaryDamage = b.defineInRange("secondaryDamage", d.secondaryDamage, 0, 10_000);
            if (t == SuitType.MK3) s.secondaryDamage = b.comment("Dano de cada zangao (um zumbi tem 20 de vida)").defineInRange("droneDamage", d.secondaryDamage, 0, 10_000);
            if (t.addon() && t.base != SuitType.MK1) { // nas do mod o feixe fica em "abilities"
                s.beamDamage = b.defineInRange("beamDamage", d.beamDamage, 0, 100_000); s.beamTicks = b.defineInRange("beamChargeTicks", d.beamTicks, 1, 400);
                s.beamCost = b.defineInRange("beamCost", d.beamCost, 0, Integer.MAX_VALUE); s.beamCooldown = b.defineInRange("beamCooldown", d.beamCooldown, 1, 12_000);
            }
            s.secondaryCost = b.defineInRange("secondaryCost", d.secondaryCost, 0, Integer.MAX_VALUE);
            s.secondaryCooldown = b.defineInRange("secondaryCooldown", d.secondaryCooldown, 1, 12_000);
            s.reduction = b.comment("Reducao extra de dano com o conjunto completo e energizado (0-1)").defineInRange("damageReduction", d.reduction, 0, 1);
            s.energyPerDamage = b.comment("FE gastos por ponto de dano absorvido").defineInRange("energyPerDamage", d.energyPerDamage, 0, Integer.MAX_VALUE);
            s.mineSpeed = b.comment("Multiplicador de mineracao").defineInRange("mineSpeed", d.mineSpeed, 1, 1000);
            s.mineTier = b.comment("Nivel de ferramenta: wood, stone, iron, diamond, netherite").define("mineTier", d.mineTier);
            s.moveSpeed = b.comment("Bonus de velocidade no chao (negativo = mais lenta)").defineInRange("moveSpeed", d.moveSpeed, -.9, 10);
            s.flightSpeed = b.comment("Velocidade do impulso, em blocos por tick (0 = nao voa)").defineInRange("flightSpeed", d.flightSpeed, 0, 8);
            s.callable = b.comment("As pecas podem ser chamadas da doca").define("callable", d.callable);
            s.moduleSlots = b.comment("Tipos de modulos por peca").defineInRange("moduleSlots", d.moduleSlots, 0, 16);
            b.pop();
            SUITS.put(t, s);
    }
    static void module(Builder b, dev.exoarmors.data.SuitModule m) {
            Mod k = new Mod(); b.push(m.id);
            k.enabled = b.define("moduleEnabled", true); k.max = b.defineInRange("moduleMax", m.max, 1, 64);
            k.cost = b.comment("FE: por tick, por uso ou por ponto, conforme o modulo").defineInRange("moduleCost", m.cost, 0, Integer.MAX_VALUE); k.power = b.defineInRange("modulePower", m.power, 0, 100_000);
            b.pop(); MODULES.put(m, k);
    }
    public static Suit of(SuitType t) { return SUITS.get(t); }

    /** Valor seguro mesmo antes de o mundo carregar. */
    public static <T> T get(ConfigValue<T> v) {
        try { return v.get(); } catch (IllegalStateException e) { return v.getDefault(); }
    }

    private ExoConfig() {}
}

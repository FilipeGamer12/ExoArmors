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
        public IntValue beamTicks, beamCost, beamCooldown, hoverCost, boostCost, capacity, chargeRate, primaryCost, secondaryCost, primaryCooldown, secondaryCooldown, energyPerDamage, bulletLimit;
        public DoubleValue energyUse, beamDamage, primaryDamage, secondaryDamage, punch, reduction, mineSpeed, moveSpeed, flightSpeed;
        public ConfigValue<String> mineTier;
        public BooleanValue callable;
        public IntValue moduleSlots;
    }
    /** Ajustes de um modulo. */
    public static final class Mod { public BooleanValue enabled; public IntValue max, cost; public DoubleValue power; }
    public static final Map<dev.exoarmors.data.SuitModule, Mod> MODULES = new java.util.concurrent.ConcurrentHashMap<>();

    public static final Map<SuitType, Suit> SUITS = new java.util.concurrent.ConcurrentHashMap<>();
    public static final IntValue THERMAL_COST, NIGHT_VISION_COST, MINE_COST, SHIELD_COST, STEAM_JUMP_COST, BEAM_CHARGE_TICKS, BEAM3_CHARGE, BEAM3_COST, BEAM3_COOLDOWN, BEAM_RANGE, BEAM_BLOCKS, MAX_DOCKS, DRONE_ORBIT, SHIELD_WINDOW, SHIELD_RESTORE;
    public static final DoubleValue DATA_MULTIPLIER, STEAM_JUMP_POWER, STEAM_JUMP_REACH, BEAM_DAMAGE, BEAM3_DAMAGE, BEAM_RADIUS, BEAM_HARDNESS, BENCH_RESERVE, PUNCH_ARMED, SHIELD_LIMIT;
    public static final BooleanValue REQUIRE_RESEARCH, CROSS_DIMENSION_CALL, CALL_SURFACE, BENCH_USES_NEIGHBORS, ABILITIES_BREAK_BLOCKS, BEAM_BREAKS, FLAMES_IGNITE, MK1_DOCK_ONLY, MK2_DOCK_ONLY, DEATH_RETURN, BENCH_AUTO_PARTS, BENCH_ASKS, HERO_LANDING;
    public static final BooleanValue BULLETPROOF; public static final ConfigValue<List<? extends String>> CALIBERS;
    public static final IntValue DATA_PER_ORE, DATA_PER_CRAFT, DATA_PER_KILL, DATA_PER_SCAN, DATA_FLIGHT_SECONDS, DATA_BLOCKS, BENCH_CAPACITY, DOCK_CAPACITY, DOCK_RATE, DOCK_USE_COST, CABLE_RATE, RACK_CAPACITY, RACK_RATE, RACK_USE_COST, GENERATOR_RATE, SCAN_RANGE;
    public static final IntValue ROD_TICKS, SHIFT_FISSION, SHIFT_FUSION, RESCUE_WAIT, CASE_CELL, CLOAK_COST, REPAIR_COST, DOME_COST, NANO_DOCK_CAPACITY, ORE_RANGE, CHEST_RANGE, BUTLER_RANGE, GUARD_COST, CHARGER_RANGE, CHARGER_BLOCKS;
    public static final DoubleValue GUARD_DAMAGE, DOME_RADIUS, DOME_LIMIT; public static final BooleanValue MELTDOWN, SHIFT_CROSS, SEE_CONTAINERS, NANO_TOOLS;
    public static final IntValue FAB_CAPACITY, FAB_COST, FAB_COST2; public static final IntValue[] BOOST_COST = new IntValue[3]; public static final ConfigValue<List<? extends String>> BOOST_1, BOOST_2; public static final BooleanValue BOOST_SCALES;
    public static final BooleanValue JERVIS_SERVER, NEED_STATION, MK4_SERVER, LIVE_CABLES; public static final IntValue JERVIS_RANGE, SERVER_COST, SERVER_CAPACITY;
    public static final BooleanValue JERVIS_TEXT, JERVIS_SOUND, MAP_IMPORT, MAP_EXPORT;

    public static final BooleanValue HUD_ENABLED, HUD_TEXT_SHADOW, HUD_BRACKETS, HUD_BOOT, HUD_SUIT_COLOR, HUD_CLOCK, HUD_REPLACE, FLIGHT_FOV, FIRST_PERSON_ARM, HIDE_CAPE, DATA_POPUPS, DOCK_CAMERA, CAMERA_SHAKE, GUN_KEYS;
    public static final DoubleValue HUD_SCALE, HUD_OPACITY;
    public static final ConfigValue<String> HUD_COLOR;
    public static final IntValue THREAT_RANGE, MAX_BRACKETS;
    public static final ConfigValue<List<? extends String>> HUD_LAYOUT;

    static {
        Builder b = new Builder();
        for (SuitType t : SuitType.own()) suit(b, t);
        b.push("abilities");
        THERMAL_COST = b.comment("FE/t da visao termica na MK3 e na MK4; na MK2 vale o custo do modulo").defineInRange("thermalVisionCost", 40, 0, Integer.MAX_VALUE);
        NIGHT_VISION_COST = b.defineInRange("nightVisionCost", 5, 0, Integer.MAX_VALUE);
        MINE_COST = b.comment("FE por bloco minerado").defineInRange("mineCost", 80, 0, Integer.MAX_VALUE);
        SHIELD_COST = b.comment("FE por ponto de dano bloqueado pelo escudo").defineInRange("shieldCost", 2_500, 0, Integer.MAX_VALUE);
        SHIELD_LIMIT = b.comment("Dano que o escudo aguenta dentro da janela; acima disso ele quebra (0 = nunca quebra)").defineInRange("shieldLimit", 20.0, 0, 1_000_000);
        SHIELD_WINDOW = b.comment("Janela, em ticks, em que o dano do escudo se acumula").defineInRange("shieldWindow", 60, 1, 1200);
        SHIELD_RESTORE = b.comment("Ticks ate um escudo quebrado voltar").defineInRange("shieldRestore", 300, 1, 72_000);
        DEATH_RETURN = b.comment("Ao morrer, as pecas chamaveis voltam para a doca vinculada em vez de cair").define("returnOnDeath", true);
        STEAM_JUMP_COST = b.defineInRange("steamJumpCost", 1_500, 0, Integer.MAX_VALUE);
        STEAM_JUMP_POWER = b.comment("Impulso do salto a vapor para cima, em blocos por tick").defineInRange("steamJumpLift", 1.45, 0, 3.9);
        STEAM_JUMP_REACH = b.comment("Impulso do salto a vapor para a frente").defineInRange("steamJumpThrust", 2.8, 0, 3.9);
        ABILITIES_BREAK_BLOCKS = b.comment("Mineracao em area 3x3 permitida").define("areaMining", true);
        CALL_SURFACE = b.comment("A MK3 so vem da doca, e so volta sozinha para ela, com o jogador na superficie e na mesma dimensao").define("mk3NeedsSurface", true);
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
        FLAMES_IGNITE = b.comment("As chamas da MK1 (com Sobrepressao) botam fogo nos blocos").define("mk1FlamesIgnite", true);
        MK1_DOCK_ONLY = b.comment("A MK1 so pode ser vestida na doca dela ou quando esta parada aberta").define("mk1DockOnly", true);
        MK2_DOCK_ONLY = b.comment("A MK2 so pode ser vestida na doca").define("mk2DockOnly", true);
        DRONE_ORBIT = b.comment("Segundos que os zangoes circulam o dono esperando um alvo").defineInRange("droneOrbitSeconds", 60, 5, 3600);
        BULLETPROOF = b.comment("Blindagem por calibre contra as armas do Timeless and Classics Zero").define("bulletproof", true);
        CALIBERS = b.comment("Forca de um calibre, para corrigir ou acrescentar municao de outros pacotes de armas. Ex: \"tacz:9mm=500\". Referencia: 9 mm 500, 5,56 1750, .308 3500, .45-70 4200, .338 6800, .50 BMG 8900, foguete 60000").defineListAllowEmpty("caliberForce", List.of(), () -> "tacz:9mm=500", o -> o instanceof String);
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
        CABLE_RATE = b.comment("FE/t que passam pelo Cabo Exo e da bancada para cada doca ligada a ela").defineInRange("cableRate", 100_000, 0, Integer.MAX_VALUE);
        BENCH_RESERVE = b.comment("Fracao da energia que a bancada guarda para si antes de abastecer docas").defineInRange("benchReserve", .25, 0, 1);
        HERO_LANDING = b.comment("Pouso pesado ao voar contra o chao").define("heroLanding", true);
        RACK_CAPACITY = b.comment("Doca MK1").defineInRange("rackCapacity", 60_000, 1000, Integer.MAX_VALUE);
        RACK_RATE = b.comment("FE/t que a doca MK1 envia a cada peca").defineInRange("rackRate", 250, 1, Integer.MAX_VALUE);
        RACK_USE_COST = b.comment("FE para abrir a armadura na doca MK1").defineInRange("rackUseCost", 500, 0, Integer.MAX_VALUE);
        GENERATOR_RATE = b.comment("FE/t do gerador a vapor").defineInRange("generatorRate", 60, 1, Integer.MAX_VALUE);
        NANO_DOCK_CAPACITY = b.comment("Doca MK3").defineInRange("nanoDockCapacity", 10_000_000, 1000, Integer.MAX_VALUE);
        NEED_STATION = b.comment("Armaduras a partir da MK2 so sao montadas com uma Estacao de Fabricacao ligada a bancada").define("suitsNeedStation", true);
        FAB_CAPACITY = b.comment("Fabrica Exo; no nivel MK2 ela guarda cinco vezes isto").defineInRange("factoryCapacity", 200_000, 1000, 400_000_000);
        FAB_COST = b.comment("FE/t da Fabrica Exo MK1 enquanto monta, alem do que a bancada gasta").defineInRange("factoryCost", 200, 0, 100_000);
        FAB_COST2 = b.comment("FE/t da Fabrica Exo MK2 enquanto monta").defineInRange("factoryMk2Cost", 1_500, 0, 100_000);
        SERVER_CAPACITY = b.comment("Servidor").defineInRange("serverCapacity", 500_000, 1000, Integer.MAX_VALUE);
        SERVER_COST = b.comment("FE/t do servidor ligado").defineInRange("serverCost", 40, 0, Integer.MAX_VALUE);
        MK4_SERVER = b.comment("Pesquisar a MK4 exige um servidor ligado a bancada").define("mk4NeedsServer", true);
        LIVE_CABLES = b.comment("Energia e itens aparecem correndo pelos Cabos Exo").define("liveCables", true);
        b.pop().comment("MK4 e reatores").push("nano");
        NANO_TOOLS = b.comment("A mao vazia da MK4 vira ferramenta").define("nanoTools", true);
        ROD_TICKS = b.comment("Ticks que cada Vareta de Combustivel queima").defineInRange("rodLife", 24_000, 1, Integer.MAX_VALUE);
        MELTDOWN = b.comment("Reator de fissao superaquecido explode em vez de so desligar").define("meltdown", false);
        SHIFT_FISSION = b.comment("Ticks do Salto Espacial com reator de fissao").defineInRange("shiftTicksFission", 100, 1, 1200);
        SHIFT_FUSION = b.comment("Ticks do Salto Espacial com reator de fusao").defineInRange("shiftTicksFusion", 24, 1, 1200);
        SHIFT_CROSS = b.comment("O Salto Espacial atravessa dimensoes").define("shiftCrossDimension", true);
        CASE_CELL = b.comment("FE que uma Celula Ionica poe na MK2.5 Suitcase").defineInRange("suitcaseCell", 150_000, 0, Integer.MAX_VALUE);
        RESCUE_WAIT = b.comment("Ticks entre resgates automaticos do Nucleo Nano e da maleta (0 = sem espera)").defineInRange("rescueCooldown", 6_000, 0, Integer.MAX_VALUE);
        CLOAK_COST = b.comment("FE/t da camuflagem").defineInRange("cloakCost", 400, 0, Integer.MAX_VALUE);
        REPAIR_COST = b.comment("FE por ponto de casco refeito").defineInRange("repairCost", 1_000, 0, Integer.MAX_VALUE);
        DOME_RADIUS = b.comment("Raio da cupula de protecao").defineInRange("domeRadius", 5.0, 2, 16);
        DOME_LIMIT = b.comment("Quantas vezes o limite do escudo a cupula aguenta").defineInRange("domeLimit", 3.0, .1, 1000);
        DOME_COST = b.comment("FE/t para manter a cupula").defineInRange("domeCost", 1_000, 0, Integer.MAX_VALUE);
        CHARGER_RANGE = b.comment("Alcance do Carregador sem Fio ate os blocos").defineInRange("chargerRange", 3, 1, 8);
        CHARGER_BLOCKS = b.comment("Nivel a partir do qual o Carregador sem Fio alcanca blocos").defineInRange("chargerBlockLevel", 4, 1, 64);
        b.pop().comment("Jervis").push("jervis_ai");
        JERVIS_SERVER = b.comment("O Jervis so funciona ao alcance de um servidor ligado").define("jervisNeedsServer", true);
        JERVIS_RANGE = b.comment("Alcance inicial do servidor, em blocos; os Range Boosters aumentam").defineInRange("serverRange", 1000, 16, 1_000_000);
        int[] cost = {240, 1_000, 4_000}; for (int i = 0; i < 3; i++) BOOST_COST[i] = b.comment("FE/t a mais com " + (i + 1) + " Range Booster(s) no servidor, antes do ajuste pelos mods").defineInRange("rangeBooster" + (i + 1) + "Cost", cost[i], 0, 1_000_000);
        BOOST_SCALES = b.comment("O custo dos Range Boosters cresce com os mods de energia instalados e com as dimensoes de mods ao alcance").define("rangeBoosterScalesWithMods", true);
        BOOST_1 = b.comment("Dimensoes cobertas por inteiro com 1 Range Booster").defineListAllowEmpty("rangeBooster1Dimensions", List.of("minecraft:overworld", "ad_astra:earth_orbit", "ad_astra:moon", "ad_astra:moon_orbit"), () -> "", o -> o instanceof String);
        BOOST_2 = b.comment("Dimensoes que o segundo acrescenta; o terceiro cobre todas").defineListAllowEmpty("rangeBooster2Dimensions", List.of("minecraft:the_nether", "aether:the_aether", "ad_astra:mars", "ad_astra:mars_orbit", "ad_astra:venus", "ad_astra:venus_orbit", "ad_astra:mercury", "ad_astra:mercury_orbit"), () -> "", o -> o instanceof String);
        ORE_RANGE = b.comment("Alcance do rastreador de minerios, em blocos").defineInRange("oreRange", 40, 4, 96);
        CHEST_RANGE = b.comment("Alcance do radar de encantamentos").defineInRange("enchantRange", 32, 4, 96);
        SEE_CONTAINERS = b.comment("O radar de encantamentos pode olhar dentro de baus").define("seeContainers", true);
        BUTLER_RANGE = b.comment("Alcance do mordomo ate os baus").defineInRange("butlerRange", 10, 1, 48);
        GUARD_DAMAGE = b.comment("Dano de cada zangao do modo guardiao").defineInRange("guardDamage", 10.0, 0, 10_000);
        GUARD_COST = b.comment("FE por zangao do modo guardiao").defineInRange("guardCost", 4_000, 0, Integer.MAX_VALUE);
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
        JERVIS_TEXT = c.comment("Falas do Jervis na tela").define("jervisText", true);
        JERVIS_SOUND = c.comment("Sons do Jervis").define("jervisSound", true);
        MAP_IMPORT = c.comment("Lista os waypoints do JourneyMap e do Xaero na navegacao do Jervis").define("mapImport", true);
        MAP_EXPORT = c.comment("Mostra os pontos do Jervis no JourneyMap e no Xaero").define("mapExport", true);
        c.pop().push("visual");
        FLIGHT_FOV = c.define("flightFov", true);
        DOCK_CAMERA = c.comment("Camera frontal enquanto a doca veste a armadura").define("dockCamera", true);
        CAMERA_SHAKE = c.define("cameraShake", true);
        GUN_KEYS = c.comment("Com uma arma do TaCZ na mao, as teclas que os dois mods dividem ficam com ela").define("gunKeysFirst", true);
        HIDE_CAPE = c.comment("Esconde a capa do jogador enquanto ele veste a armadura").define("hideCape", true);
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
            if (t.addon() && t != SuitType.MK25 || t == SuitType.MK1) s.secondaryDamage = b.defineInRange("secondaryDamage", d.secondaryDamage, 0, 10_000);
            if (t == SuitType.MK3) s.secondaryDamage = b.comment("Dano de cada zangao (um zumbi tem 20 de vida)").defineInRange("droneDamage", d.secondaryDamage, 0, 10_000);
            if (t.addon() && t.base != SuitType.MK1 && t != SuitType.MK25) { // nas do mod o feixe fica em "abilities"
                s.beamDamage = b.defineInRange("beamDamage", d.beamDamage, 0, 100_000); s.beamTicks = b.defineInRange("beamChargeTicks", d.beamTicks, 1, 400);
                s.beamCost = b.defineInRange("beamCost", d.beamCost, 0, Integer.MAX_VALUE); s.beamCooldown = b.defineInRange("beamCooldown", d.beamCooldown, 1, 12_000);
            }
            s.secondaryCost = b.defineInRange("secondaryCost", d.secondaryCost, 0, Integer.MAX_VALUE);
            s.secondaryCooldown = b.defineInRange("secondaryCooldown", d.secondaryCooldown, 1, 12_000);
            s.reduction = b.comment("Reducao extra de dano com o conjunto completo e energizado (0-1)").defineInRange("damageReduction", d.reduction, 0, 1);
            s.energyPerDamage = b.comment("FE gastos por ponto de dano absorvido").defineInRange("energyPerDamage", d.energyPerDamage, 0, Integer.MAX_VALUE);
            s.bulletLimit = b.comment("Forca do maior calibre que a blindagem para por completo; acima dele o dano so diminui (veja caliberForce)").defineInRange("bulletLimit", d.bulletLimit, 0, 1_000_000);
            s.mineSpeed = b.comment("Multiplicador de mineracao").defineInRange("mineSpeed", d.mineSpeed, 1, 1000);
            s.mineTier = b.comment("Nivel de ferramenta: wood, stone, iron, diamond, netherite").define("mineTier", d.mineTier);
            s.moveSpeed = b.comment("Bonus de velocidade no chao (negativo = mais lenta)").defineInRange("moveSpeed", d.moveSpeed, -.9, 10);
            s.flightSpeed = b.comment("Velocidade do impulso, em blocos por tick (0 = nao voa)").defineInRange("flightSpeed", d.flightSpeed, 0, 8);
            s.energyUse = b.comment("Quantas vezes cada acao custa mais do que na MK1").defineInRange("energyUse", d.energyUse, 0, 1000);
            if (t.base != SuitType.MK1) { s.hoverCost = b.comment("FE/t pairando").defineInRange("hoverCost", d.hoverCost, 0, Integer.MAX_VALUE); s.boostCost = b.comment("FE/t em impulso").defineInRange("boostCost", d.boostCost, 0, Integer.MAX_VALUE); }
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

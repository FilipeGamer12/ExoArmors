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
        public IntValue beamTicks, beamCost, beamCooldown, hoverCost, boostCost, capacity, chargeRate, primaryCost, secondaryCost, primaryCooldown, secondaryCooldown, energyPerDamage, bulletLimit, air;
        public DoubleValue energyUse, beamDamage, primaryDamage, secondaryDamage, punch, reduction, mineSpeed, moveSpeed, flightSpeed;
        public ConfigValue<String> mineTier;
        public BooleanValue callable, enabled;
        public IntValue moduleSlots;
    }
    /** Ajustes de um modulo. */
    public static final class Mod { public BooleanValue enabled; public IntValue max, cost; public DoubleValue power; }
    public static final Map<dev.exoarmors.data.SuitModule, Mod> MODULES = new java.util.concurrent.ConcurrentHashMap<>();

    public static final Map<SuitType, Suit> SUITS = new java.util.concurrent.ConcurrentHashMap<>();
    public static final IntValue THERMAL_COST, NIGHT_VISION_COST, MINE_COST, SHIELD_COST, STEAM_JUMP_COST, BEAM_CHARGE_TICKS, BEAM3_CHARGE, BEAM3_COST, BEAM3_COOLDOWN, BEAM_RANGE, BEAM_BLOCKS, MAX_DOCKS, DRONE_ORBIT, MOLE_HEAT, VEIN_MAX, ZIP_RANGE, ZIP_COUNT, ZIP_COST, SEISMIC_RANGE, DEEP_CEILING, HARPOON_COST, HARPOON_RANGE, SONAR_RANGE, BUILD_REACH, BUILD_MAX, SHIELD_WINDOW, SHIELD_RESTORE;
    public static final DoubleValue DATA_MULTIPLIER, STEAM_JUMP_POWER, STEAM_JUMP_REACH, BEAM_DAMAGE, BEAM3_DAMAGE, BEAM_RADIUS, BEAM_HARDNESS, BENCH_RESERVE, PUNCH_ARMED, SHIELD_LIMIT, COLLECTOR_BONUS, SWIM_POWER, HARPOON_DAMAGE, WORKER_SHIELD, MOLE_DEPTH;
    public static final BooleanValue REQUIRE_RESEARCH, COLLECTOR_REQUIRED, CROSS_DIMENSION_CALL, CALL_SURFACE, BENCH_USES_NEIGHBORS, ABILITIES_BREAK_BLOCKS, BEAM_BREAKS, FLAMES_IGNITE, MK1_DOCK_ONLY, MK2_DOCK_ONLY, DEATH_RETURN, BENCH_AUTO_PARTS, BENCH_ASKS, HERO_LANDING, VEIN_TO_PLAYER;
    public static final BooleanValue BULLETPROOF; public static final ConfigValue<List<? extends String>> CALIBERS;
    /** Um valor por nivel do gerador, do MK1 ao MK4. */
    public static final IntValue[] GENERATOR_RATES, GENERATOR_CAPACITIES;
    public static final IntValue DATA_PER_ORE, DATA_PER_CRAFT, DATA_PER_KILL, DATA_PER_SCAN, DATA_FLIGHT_SECONDS, DATA_BLOCKS, BENCH_CAPACITY, DOCK_CAPACITY, DOCK_RATE, DOCK_USE_COST, CABLE_RATE, RACK_CAPACITY, RACK_RATE, RACK_USE_COST, GENERATOR_RATE, GENERATOR_CAPACITY, SCAN_RANGE;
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

    /** Nivel geral de equilibrio: multiplica os valores da configuracao na hora de ler, sem mexer no arquivo. */
    public enum Preset implements net.neoforged.neoforge.common.TranslatableEnum {
        EASY, NORMAL, HARD;
        @Override public net.minecraft.network.chat.Component getTranslatedName() { return net.minecraft.network.chat.Component.translatable("exoarmors.configuration.preset." + name().toLowerCase(java.util.Locale.ROOT)); }
    }
    public static final EnumValue<Preset> PRESET;
    /** Quanto cada valor muda em EASY e em HARD. */
    private static final Map<ConfigValue<?>, double[]> SCALED = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());
    private static void scale(double easy, double hard, ConfigValue<?>... all) { for (ConfigValue<?> v : all) if (v != null) SCALED.put(v, new double[]{easy, hard}); }

    static {
        Builder b = new Builder();
        b.push("balance");
        PRESET = b.comment("Overall balance, applied on top of the values below. EASY: half the energy cost, +25% weapon damage, double research data. NORMAL: the values as they are. HARD: double the energy cost, -30% weapon damage, -20% damage reduction, half the shield limit and half the research data.").defineEnum("preset", Preset.NORMAL);
        b.pop();
        for (SuitType t : SuitType.own()) suit(b, t);
        b.push("abilities");
        THERMAL_COST = b.comment("FE/t of thermal vision on the MK3 and MK4; on the MK2 the module cost applies").defineInRange("thermalVisionCost", 40, 0, Integer.MAX_VALUE);
        NIGHT_VISION_COST = b.comment("FE/t of night vision").defineInRange("nightVisionCost", 5, 0, Integer.MAX_VALUE);
        MINE_COST = b.comment("FE per mined block").defineInRange("mineCost", 80, 0, Integer.MAX_VALUE);
        SHIELD_COST = b.comment("FE per point of damage blocked by the shield").defineInRange("shieldCost", 2_500, 0, Integer.MAX_VALUE);
        SHIELD_LIMIT = b.comment("Damage the shield takes within the window; beyond that it breaks (0 = never breaks)").defineInRange("shieldLimit", 20.0, 0, 1_000_000);
        SHIELD_WINDOW = b.comment("Window, in ticks, over which shield damage adds up").defineInRange("shieldWindow", 60, 1, 1200);
        SHIELD_RESTORE = b.comment("Ticks until a broken shield comes back").defineInRange("shieldRestore", 300, 1, 72_000);
        DEATH_RETURN = b.comment("On death, callable pieces go back to the linked dock instead of dropping").define("returnOnDeath", true);
        STEAM_JUMP_COST = b.comment("FE per MK1 steam jump").defineInRange("steamJumpCost", 1_500, 0, Integer.MAX_VALUE);
        STEAM_JUMP_POWER = b.comment("Upward push of the steam jump, in blocks per tick").defineInRange("steamJumpLift", 1.45, 0, 3.9);
        STEAM_JUMP_REACH = b.comment("Forward push of the steam jump, in blocks per tick").defineInRange("steamJumpThrust", 2.8, 0, 3.9);
        ABILITIES_BREAK_BLOCKS = b.comment("Allows 3x3 area mining").define("areaMining", true);
        CALL_SURFACE = b.comment("The MK3 only comes from the dock, and only returns to it on its own, with the player on the surface and in the same dimension. Turn it off in worlds with no surface, such as stone worlds").define("mk3NeedsSurface", true);
        CROSS_DIMENSION_CALL = b.comment("Allows calling the suit from another dimension").define("crossDimensionCall", true);
        BEAM_CHARGE_TICKS = b.comment("Ticks to charge the MK2 beam (20 = 1 second)").defineInRange("beamChargeTicks", 40, 1, 400);
        BEAM_DAMAGE = b.comment("Damage of the MK2 charged beam").defineInRange("beamDamage", 60.0, 0, 100_000);
        BEAM3_DAMAGE = b.comment("Damage of the MK3 charged beam").defineInRange("mk3BeamDamage", 78.0, 0, 100_000);
        BEAM3_CHARGE = b.comment("Ticks to charge the MK3 beam").defineInRange("mk3BeamChargeTicks", 26, 1, 400);
        BEAM3_COST = b.comment("FE per MK3 beam").defineInRange("mk3BeamCost", 18_000, 0, Integer.MAX_VALUE);
        BEAM3_COOLDOWN = b.comment("Ticks between MK3 beams").defineInRange("mk3BeamCooldown", 80, 1, 12_000);
        BEAM_RANGE = b.comment("Range of the beam, in blocks").defineInRange("beamRange", 64, 4, 160);
        BEAM_BREAKS = b.comment("The beam breaks blocks").define("beamBreaksBlocks", true);
        BEAM_RADIUS = b.comment("Radius of the tunnel the beam opens").defineInRange("beamRadius", 1.5, .1, 5);
        BEAM_BLOCKS = b.comment("Most blocks broken by one beam").defineInRange("beamMaxBlocks", 160, 0, 4096);
        BEAM_HARDNESS = b.comment("Highest hardness the beam breaks (stone 1.5, iron block 5, obsidian 50)").defineInRange("beamMaxHardness", 25.0, 0, 1000);
        PUNCH_ARMED = b.comment("Share of the punch bonus that applies when attacking with an item in hand").defineInRange("punchWithItem", .5, 0, 1);
        FLAMES_IGNITE = b.comment("MK1 flames (with Overpressure) set blocks on fire").define("mk1FlamesIgnite", true);
        MK1_DOCK_ONLY = b.comment("The MK1 can only be put on at its dock or while it stands open").define("mk1DockOnly", true);
        MK2_DOCK_ONLY = b.comment("The MK2 can only be put on at the dock").define("mk2DockOnly", true);
        DRONE_ORBIT = b.comment("Seconds the drones circle their owner waiting for a target").defineInRange("droneOrbitSeconds", 60, 5, 3600);
        BULLETPROOF = b.comment("Armor by caliber against Timeless and Classics Zero guns").define("bulletproof", true);
        CALIBERS = b.comment("Force of a caliber, to correct or add ammo from other gun packs. Example: \"tacz:9mm=500\". For reference: 9 mm 500, 5.56 1750, .308 3500, .45-70 4200, .338 6800, .50 BMG 8900, rocket 60000").defineListAllowEmpty("caliberForce", List.of(), () -> "tacz:9mm=500", o -> o instanceof String);
        MAX_DOCKS = b.comment("Linked docks per player").defineInRange("maxLinkedDocks", 8, 1, 32);
        SCAN_RANGE = b.comment("Range of the scanner, in blocks").defineInRange("scanRange", 48, 4, 128);
        b.pop().comment("Specialist suits: MK1.5 Mole, MK2.6 DeepSea and MK3.6 Worker").push("specialists");
        MOLE_HEAT = b.comment("Seconds the full MK1.5 lasts inside lava (0 = no protection)").defineInRange("moleLavaSeconds", 10, 0, 3600); VEIN_MAX = b.comment("Most blocks the drill takes from a vein (0 turns it off)").defineInRange("moleVeinBlocks", 64, 0, 1024); VEIN_TO_PLAYER = b.comment("What a vein drops appears where the drill hit").define("moleVeinToPlayer", true); SEISMIC_RANGE = b.comment("Range of the seismic pulse, in blocks").defineInRange("moleSeismicRange", 5, 0, 64);
        ZIP_RANGE = b.comment("Longest zipline, in blocks").defineInRange("moleZiplineRange", 40, 8, 96); ZIP_COUNT = b.comment("Ziplines per player; past that, the oldest one falls").defineInRange("moleZiplines", 3, 1, 32); ZIP_COST = b.comment("FE per zipline").defineInRange("moleZiplineCost", 3_000, 0, Integer.MAX_VALUE);
        SWIM_POWER = b.comment("How much the MK2.6 adds to swim speed (1 = double)").defineInRange("deepSwimPower", 3.5, 0, 20); DEEP_CEILING = b.comment("Highest the MK2.6 flies above the ground, in blocks").defineInRange("deepFlightCeiling", 15, 1, 512); HARPOON_RANGE = b.comment("Range of the harpoon under water, in blocks").defineInRange("deepHarpoonRange", 40, 4, 128); SONAR_RANGE = b.comment("Range of the sonar under water, in blocks; half of it outside").defineInRange("deepSonarRange", 48, 4, 128);
        HARPOON_DAMAGE = b.comment("Damage of the harpoon under water; half of it outside").defineInRange("deepHarpoonDamage", 16.0, 0, 10_000); HARPOON_COST = b.comment("FE per harpoon shot").defineInRange("deepHarpoonCost", 900, 0, Integer.MAX_VALUE);
        MOLE_DEPTH = b.comment("How much the MK1.5 armor points multiply with no sky in sight (1 turns it off)").defineInRange("moleUndergroundArmor", 2.0, 1, 10);
        WORKER_SHIELD = b.comment("How much more the MK3.6 shield takes than the usual one (0.3 = +30%); its cost drops to match").defineInRange("workerShieldBonus", .3, 0, 10);
        BUILD_REACH = b.comment("How far the MK3.6 can mark a job, in blocks").defineInRange("workerReach", 32, 4, 96); BUILD_MAX = b.comment("Most blocks in one job of the bees").defineInRange("workerMaxBlocks", 256, 1, 4096);
        b.pop().push("research");
        REQUIRE_RESEARCH = b.comment("When off, everything is unlocked from the start").define("requireResearch", true);
        DATA_MULTIPLIER = b.comment("Multiplier for all research data").defineInRange("dataMultiplier", 1.0, 0, 1000);
        COLLECTOR_REQUIRED = b.comment("Mechatronics is only earned while carrying the Data Collector in the hotbar, the other hand or Curios, and wearing a piece of metal armor. The item tags metal_armor and not_metal_armor fix cases from other mods").define("collectorRequired", true);
        COLLECTOR_BONUS = b.comment("Extra data exo suits earn with the Data Collector (0.2 = +20%)").defineInRange("collectorBonus", .2, 0, 100);
        DATA_PER_KILL = b.comment("Data per defeated creature").defineInRange("dataPerKill", 4, 0, 10_000);
        DATA_PER_ORE = b.comment("Field data per ore broken without a suit").defineInRange("dataPerOre", 2, 0, 10_000);
        DATA_PER_CRAFT = b.comment("Field data for crafting an item for the first time").defineInRange("dataPerNewCraft", 1, 0, 10_000);
        DATA_PER_SCAN = b.comment("Data for scanning something for the first time").defineInRange("dataPerScan", 3, 0, 10_000);
        DATA_FLIGHT_SECONDS = b.comment("Seconds of flight per data point").defineInRange("flightSecondsPerData", 4, 1, 3600);
        DATA_BLOCKS = b.comment("Mined blocks per data point").defineInRange("blocksPerData", 6, 1, 10_000);
        b.pop().push("machines");
        BENCH_CAPACITY = b.comment("FE the bench holds").defineInRange("benchCapacity", 200_000, 1000, Integer.MAX_VALUE);
        BENCH_USES_NEIGHBORS = b.comment("The bench uses items from inventories and networks (AE2/RS) touching it").define("benchUsesNeighbors", true);
        BENCH_AUTO_PARTS = b.comment("The bench makes missing intermediate parts by itself").define("benchAutoParts", true);
        BENCH_ASKS = b.comment("Anything missing that the network (AE2/RS) can craft is ordered from it").define("benchAsksNetwork", true);
        DOCK_CAPACITY = b.comment("FE the MK2 Dock holds").defineInRange("dockCapacity", 1_000_000, 1000, Integer.MAX_VALUE);
        DOCK_RATE = b.comment("FE/t the dock sends to each piece").defineInRange("dockRate", 5_000, 1, Integer.MAX_VALUE);
        DOCK_USE_COST = b.comment("FE per MK2 Dock operation: suiting up, storing, crate, painting and calling").defineInRange("dockUseCost", 5_000, 0, Integer.MAX_VALUE);
        CABLE_RATE = b.comment("FE/t per Exo Cable connection, and from the bench to each dock linked to it").defineInRange("cableRate", 100_000, 0, Integer.MAX_VALUE);
        BENCH_RESERVE = b.comment("Share of its energy the bench keeps before supplying docks").defineInRange("benchReserve", .25, 0, 1);
        HERO_LANDING = b.comment("Heavy landing when flying into the ground").define("heroLanding", true);
        RACK_CAPACITY = b.comment("FE the MK1 Dock holds").defineInRange("rackCapacity", 60_000, 1000, Integer.MAX_VALUE);
        RACK_RATE = b.comment("FE/t the MK1 Dock sends to each piece").defineInRange("rackRate", 250, 1, Integer.MAX_VALUE);
        RACK_USE_COST = b.comment("FE to open the suit at the MK1 Dock").defineInRange("rackUseCost", 500, 0, Integer.MAX_VALUE);
        GENERATOR_RATE = b.comment("FE/t of the Steam Generator").defineInRange("generatorRate", 60, 1, Integer.MAX_VALUE);
        GENERATOR_CAPACITY = b.comment("FE the Steam Generator stores").defineInRange("generatorCapacity", 50_000, 1_000, Integer.MAX_VALUE);
        GENERATOR_RATES = new IntValue[]{GENERATOR_RATE, b.comment("FE/t of the MK2 Generator. It burns fuel 3 times as fast as the Steam Generator").defineInRange("generatorMk2Rate", 270, 1, Integer.MAX_VALUE), b.comment("FE/t of the MK3 Generator. It burns fuel 6 times as fast").defineInRange("generatorMk3Rate", 720, 1, Integer.MAX_VALUE), b.comment("FE/t of the MK4 Generator. It burns fuel 12 times as fast").defineInRange("generatorMk4Rate", 2_160, 1, Integer.MAX_VALUE)};
        GENERATOR_CAPACITIES = new IntValue[]{GENERATOR_CAPACITY, b.comment("FE the MK2 Generator stores").defineInRange("generatorMk2Capacity", 250_000, 1_000, Integer.MAX_VALUE), b.comment("FE the MK3 Generator stores").defineInRange("generatorMk3Capacity", 1_000_000, 1_000, Integer.MAX_VALUE), b.comment("FE the MK4 Generator stores").defineInRange("generatorMk4Capacity", 4_000_000, 1_000, Integer.MAX_VALUE)};
        NANO_DOCK_CAPACITY = b.comment("FE the MK3 Dock holds").defineInRange("nanoDockCapacity", 10_000_000, 1000, Integer.MAX_VALUE);
        NEED_STATION = b.comment("Suits from the MK2 onward are only built with an Exo Factory linked to the bench").define("suitsNeedStation", true);
        FAB_CAPACITY = b.comment("FE the Exo Factory holds; at MK2 level it holds five times this").defineInRange("factoryCapacity", 200_000, 1000, 400_000_000);
        FAB_COST = b.comment("FE/t of the MK1 Exo Factory while building, on top of what the bench uses").defineInRange("factoryCost", 200, 0, 100_000);
        FAB_COST2 = b.comment("FE/t of the MK2 Exo Factory while building").defineInRange("factoryMk2Cost", 1_500, 0, 100_000);
        SERVER_CAPACITY = b.comment("FE the Jervis Server holds").defineInRange("serverCapacity", 500_000, 1000, Integer.MAX_VALUE);
        SERVER_COST = b.comment("FE/t of a running server").defineInRange("serverCost", 40, 0, Integer.MAX_VALUE);
        MK4_SERVER = b.comment("Researching the MK4 requires a server linked to the bench").define("mk4NeedsServer", true);
        LIVE_CABLES = b.comment("Energy and items are seen running through Exo Cables").define("liveCables", true);
        b.pop().comment("MK4 and reactors").push("nano");
        NANO_TOOLS = b.comment("The empty hand of the MK4 turns into a tool").define("nanoTools", true);
        ROD_TICKS = b.comment("Ticks each Fuel Rod burns").defineInRange("rodLife", 24_000, 1, Integer.MAX_VALUE);
        MELTDOWN = b.comment("An overheated fission reactor explodes instead of just shutting down").define("meltdown", false);
        SHIFT_FISSION = b.comment("Ticks of a Space Shift with a fission reactor").defineInRange("shiftTicksFission", 100, 1, 1200);
        SHIFT_FUSION = b.comment("Ticks of a Space Shift with a fusion reactor").defineInRange("shiftTicksFusion", 24, 1, 1200);
        SHIFT_CROSS = b.comment("Space Shift crosses dimensions").define("shiftCrossDimension", true);
        CASE_CELL = b.comment("FE one Ion Cell adds to the MK2.5 Suitcase").defineInRange("suitcaseCell", 150_000, 0, Integer.MAX_VALUE);
        RESCUE_WAIT = b.comment("Ticks between automatic rescues by the Nano Core and the case (0 = no wait)").defineInRange("rescueCooldown", 6_000, 0, Integer.MAX_VALUE);
        CLOAK_COST = b.comment("FE/t of the cloak").defineInRange("cloakCost", 400, 0, Integer.MAX_VALUE);
        REPAIR_COST = b.comment("FE per point of hull rebuilt").defineInRange("repairCost", 1_000, 0, Integer.MAX_VALUE);
        DOME_RADIUS = b.comment("Radius of the protective dome, in blocks").defineInRange("domeRadius", 5.0, 2, 16);
        DOME_LIMIT = b.comment("How many times the shield limit the dome takes").defineInRange("domeLimit", 3.0, .1, 1000);
        DOME_COST = b.comment("FE/t to keep the dome up").defineInRange("domeCost", 1_000, 0, Integer.MAX_VALUE);
        CHARGER_RANGE = b.comment("Range of the Wireless Charger to blocks").defineInRange("chargerRange", 3, 1, 8);
        CHARGER_BLOCKS = b.comment("Level from which the Wireless Charger reaches blocks").defineInRange("chargerBlockLevel", 4, 1, 64);
        b.pop().comment("The assistant and its server").push("jervis_ai");
        JERVIS_SERVER = b.comment("Jervis only works within range of a running server").define("jervisNeedsServer", true);
        JERVIS_RANGE = b.comment("Starting range of the server, in blocks; Range Boosters extend it").defineInRange("serverRange", 1000, 16, 1_000_000);
        int[] cost = {240, 1_000, 4_000}; for (int i = 0; i < 3; i++) BOOST_COST[i] = b.comment("Extra FE/t with " + (i + 1) + " Range Booster(s) in the server, before scaling with mods").defineInRange("rangeBooster" + (i + 1) + "Cost", cost[i], 0, 1_000_000);
        BOOST_SCALES = b.comment("Range Boosters cost more with each energy mod installed and each modded dimension in range").define("rangeBoosterScalesWithMods", true);
        BOOST_1 = b.comment("Dimensions fully covered with 1 Range Booster").defineListAllowEmpty("rangeBooster1Dimensions", List.of("minecraft:overworld", "ad_astra:earth_orbit", "ad_astra:moon", "ad_astra:moon_orbit"), () -> "", o -> o instanceof String);
        BOOST_2 = b.comment("Dimensions the second one adds; the third covers them all").defineListAllowEmpty("rangeBooster2Dimensions", List.of("minecraft:the_nether", "aether:the_aether", "ad_astra:mars", "ad_astra:mars_orbit", "ad_astra:venus", "ad_astra:venus_orbit", "ad_astra:mercury", "ad_astra:mercury_orbit"), () -> "", o -> o instanceof String);
        ORE_RANGE = b.comment("Range of the ore tracker, in blocks").defineInRange("oreRange", 40, 4, 96);
        CHEST_RANGE = b.comment("Range of the enchantment radar, in blocks").defineInRange("enchantRange", 32, 4, 96);
        SEE_CONTAINERS = b.comment("The enchantment radar can look inside chests").define("seeContainers", true);
        BUTLER_RANGE = b.comment("Range of the butler to chests, in blocks").defineInRange("butlerRange", 10, 1, 48);
        GUARD_DAMAGE = b.comment("Damage of each drone in guardian mode").defineInRange("guardDamage", 10.0, 0, 10_000);
        GUARD_COST = b.comment("FE per drone in guardian mode").defineInRange("guardCost", 4_000, 0, Integer.MAX_VALUE);
        b.pop().comment("Modules: FE cost and power per level").push("modules");
        for (var m : dev.exoarmors.data.SuitModule.own()) module(b, m);
        b.pop();
        SERVER = b.build();
        scale(.5, 2, CLOAK_COST, DOME_COST, GUARD_COST, REPAIR_COST); scale(1.25, .7, BEAM_DAMAGE, BEAM3_DAMAGE, GUARD_DAMAGE); scale(1, .5, SHIELD_LIMIT); scale(2, .5, DATA_MULTIPLIER);

        Builder c = new Builder();
        c.push("hud");
        HUD_ENABLED = c.define("enabled", true);
        HUD_SCALE = c.defineInRange("scale", 1.0, .5, 2.0);
        HUD_OPACITY = c.defineInRange("opacity", .9, .1, 1.0);
        HUD_SUIT_COLOR = c.comment("Uses the suit color; when off, uses 'color'").define("useSuitColor", true);
        HUD_COLOR = c.comment("Color in hexadecimal, for example 54E8FF").define("color", "54E8FF");
        HUD_TEXT_SHADOW = c.define("textShadow", true);
        HUD_BRACKETS = c.comment("Markers around threats").define("brackets", true);
        MAX_BRACKETS = c.comment("Most markers shown at once").defineInRange("maxBrackets", 6, 0, 64);
        THREAT_RANGE = c.comment("How far threats are marked, in blocks").defineInRange("threatRange", 24, 4, 96);
        HUD_BOOT = c.comment("Boot animation when the helmet goes on").define("bootAnimation", true);
        HUD_REPLACE = c.comment("In a suit, the ExoArmors panel takes the place of Jade and similar mods").define("replaceTooltips", true);
        HUD_CLOCK = c.define("clock", true);
        DATA_POPUPS = c.comment("On-screen notice when earning research data").define("dataPopups", true);
        HUD_LAYOUT = c.comment("module;anchorX;anchorY;on (0-1). Edit it in game on the HUD screen").defineListAllowEmpty("layout", List.of(), () -> "", o -> o instanceof String);
        JERVIS_TEXT = c.comment("Jervis lines on screen").define("jervisText", true);
        JERVIS_SOUND = c.comment("Jervis sounds").define("jervisSound", true);
        MAP_IMPORT = c.comment("Lists JourneyMap and Xaero waypoints in Jervis navigation").define("mapImport", true);
        MAP_EXPORT = c.comment("Shows Jervis points on JourneyMap and Xaero").define("mapExport", true);
        c.pop().push("visual");
        FLIGHT_FOV = c.comment("Widens the field of view when flying fast").define("flightFov", true);
        DOCK_CAMERA = c.comment("Front camera while the dock puts the suit on").define("dockCamera", true);
        CAMERA_SHAKE = c.define("cameraShake", true);
        GUN_KEYS = c.comment("With a TaCZ gun in hand, keys shared by both mods go to the gun").define("gunKeysFirst", true);
        HIDE_CAPE = c.comment("Hides the player cape while a suit is worn").define("hideCape", true);
        FIRST_PERSON_ARM = c.comment("Shows the gauntlet in first person").define("firstPersonGauntlet", true);
        c.pop();
        CLIENT = c.build();
    }

    /** Escreve a secao de uma armadura; os addons usam a mesma no arquivo deles. */
    static void suit(Builder b, SuitType t) {
            SuitStats d = t.stats; Suit s = new Suit();
            b.comment(t.name() + " stats").push(t.id);
            s.enabled = b.comment("When off, the suit disappears from research, the bench and the creative tabs, and players who already own one cannot wear it. Later research stays reachable.").define("suitEnabled", true);
            s.capacity = b.comment("Energy (FE) per piece").defineInRange("capacity", d.capacity, 1000, Integer.MAX_VALUE);
            s.chargeRate = b.comment("FE/t each piece accepts").defineInRange("chargeRate", d.chargeRate, 1, Integer.MAX_VALUE);
            s.primaryDamage = b.comment("Damage of the main weapon").defineInRange("primaryDamage", d.primaryDamage, 0, 10_000);
            s.punch = b.comment("Damage added to punches while the suit has energy").defineInRange("punchDamage", d.punch, 0, 10_000);
            s.primaryCost = b.comment("FE per shot of the main weapon").defineInRange("primaryCost", d.primaryCost, 0, Integer.MAX_VALUE);
            s.primaryCooldown = b.comment("Ticks between shots").defineInRange("primaryCooldown", d.primaryCooldown, 1, 1200);
            if (t.addon() && !t.specialist() || t == SuitType.MK1) s.secondaryDamage = b.comment("Damage of the second weapon").defineInRange("secondaryDamage", d.secondaryDamage, 0, 10_000);
            if (t == SuitType.MK3) s.secondaryDamage = b.comment("Damage of each drone (a zombie has 20 health)").defineInRange("droneDamage", d.secondaryDamage, 0, 10_000);
            if (t.addon() && t.base != SuitType.MK1 && !t.specialist()) { // nas do mod o feixe fica em "abilities"
                s.beamDamage = b.comment("Damage of the MK2 charged beam").defineInRange("beamDamage", d.beamDamage, 0, 100_000); s.beamTicks = b.comment("Ticks to charge the MK2 beam (20 = 1 second)").defineInRange("beamChargeTicks", d.beamTicks, 1, 400);
                s.beamCost = b.defineInRange("beamCost", d.beamCost, 0, Integer.MAX_VALUE); s.beamCooldown = b.defineInRange("beamCooldown", d.beamCooldown, 1, 12_000);
            }
            s.secondaryCost = b.comment("FE per use of the second weapon").defineInRange("secondaryCost", d.secondaryCost, 0, Integer.MAX_VALUE);
            s.secondaryCooldown = b.comment("Ticks between uses of the second weapon").defineInRange("secondaryCooldown", d.secondaryCooldown, 1, 12_000);
            s.reduction = b.comment("Extra damage reduction with the full, powered set (0-1)").defineInRange("damageReduction", d.reduction, 0, 1);
            s.energyPerDamage = b.comment("FE used per point of absorbed damage").defineInRange("energyPerDamage", d.energyPerDamage, 0, Integer.MAX_VALUE);
            s.bulletLimit = b.comment("Force of the largest caliber the armor stops completely; above it, damage is only reduced (see caliberForce)").defineInRange("bulletLimit", d.bulletLimit, 0, 1_000_000);
            s.air = b.comment("Seconds of air under water (0 = not sealed)").defineInRange("airSeconds", d.air, 0, 1_000_000);
            s.mineSpeed = b.comment("Mining speed multiplier").defineInRange("mineSpeed", d.mineSpeed, 1, 1000);
            s.mineTier = b.comment("Tool level: wood, stone, iron, diamond, netherite").define("mineTier", d.mineTier);
            s.moveSpeed = b.comment("Ground speed bonus (negative = slower)").defineInRange("moveSpeed", d.moveSpeed, -.9, 10);
            s.flightSpeed = b.comment("Boost speed, in blocks per tick (0 = cannot fly)").defineInRange("flightSpeed", d.flightSpeed, 0, 8);
            s.energyUse = b.comment("How many times more each action costs than on the MK1").defineInRange("energyUse", d.energyUse, 0, 1000);
            if (t.base != SuitType.MK1) { s.hoverCost = b.comment("FE/t while hovering").defineInRange("hoverCost", d.hoverCost, 0, Integer.MAX_VALUE); s.boostCost = b.comment("FE/t while boosting").defineInRange("boostCost", d.boostCost, 0, Integer.MAX_VALUE); }
            s.callable = b.comment("Pieces can be called from the dock").define("callable", d.callable);
            s.moduleSlots = b.comment("Kinds of modules per piece").defineInRange("moduleSlots", d.moduleSlots, 0, 16);
            b.pop();
            scale(.5, 2, s.energyUse, s.hoverCost, s.boostCost); scale(1.25, .7, s.primaryDamage, s.secondaryDamage, s.beamDamage, s.punch); scale(1, .8, s.reduction);
            SUITS.put(t, s);
    }
    static void module(Builder b, dev.exoarmors.data.SuitModule m) {
            Mod k = new Mod(); b.push(m.id);
            k.enabled = b.comment("When off, the module cannot be installed and stops working").define("moduleEnabled", true); k.max = b.comment("Highest level of the module").defineInRange("moduleMax", m.max, 1, 64);
            k.cost = b.comment("FE: per tick, per use or per point, depending on the module").defineInRange("moduleCost", m.cost, 0, Integer.MAX_VALUE); k.power = b.comment("Power per level; what it means depends on the module").defineInRange("modulePower", m.power, 0, 100_000);
            b.pop(); MODULES.put(m, k);
    }
    public static Suit of(SuitType t) { return SUITS.get(t); }

    private static <T> T read(ConfigValue<T> v) {
        try { return v.get(); } catch (IllegalStateException e) { return v.getDefault(); }
    }
    /** Valor seguro mesmo antes de o mundo carregar, ja no nivel de equilibrio escolhido. */
    @SuppressWarnings("unchecked") public static <T> T get(ConfigValue<T> v) {
        T r = read(v); double[] k = SCALED.get(v); if (k == null) return r; Preset p = read(PRESET); if (p == Preset.NORMAL) return r; double f = k[p == Preset.EASY ? 0 : 1];
        return r instanceof Integer i ? (T) (Integer) (int) Math.min(Integer.MAX_VALUE, Math.round(i * f)) : r instanceof Double d ? (T) (Double) (d * f) : r;
    }

    private ExoConfig() {}
}

package dev.exoarmors;

import com.mojang.serialization.Codec;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.*;
import dev.exoarmors.item.ExoArmorItem;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;

public final class Reg {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExoArmors.ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExoArmors.ID);
    static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ExoArmors.ID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExoArmors.ID);
    static final DeferredRegister<AttachmentType<?>> ATTACH = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExoArmors.ID);
    static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.conditions.ICondition>> CONDITIONS = DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.CONDITION_CODECS, ExoArmors.ID);
    public static final Supplier<DataComponentType<net.minecraft.world.level.block.state.BlockState>> COVER = COMPONENTS.registerComponentType("cover", b -> b.persistent(net.minecraft.world.level.block.state.BlockState.CODEC).networkSynchronized(ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY)));
    /** O servidor a que um Comunicador responde. */
    public static final Supplier<DataComponentType<net.minecraft.core.GlobalPos>> SERVER_LINK = COMPONENTS.registerComponentType("server_link", b -> b.persistent(net.minecraft.core.GlobalPos.CODEC).networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));
    public static final Supplier<DataComponentType<Integer>> JERVIS_FNS = COMPONENTS.registerComponentType("jervis_functions", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    static { CONDITIONS.register("ender_conduit", () -> dev.exoarmors.compat.ConduitCondition.CODEC); }
    static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExoArmors.ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExoArmors.ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ExoArmors.ID);
    static final DeferredRegister<RecipeType<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_TYPE, ExoArmors.ID);
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExoArmors.ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ExoArmors.ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExoArmors.ID);

    public static final Supplier<DataComponentType<Integer>> ENERGY = COMPONENTS.registerComponentType("energy",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Paint>> PAINT = COMPONENTS.registerComponentType("paint",
            b -> b.persistent(Paint.CODEC).networkSynchronized(Paint.STREAM));
    public static final Supplier<DataComponentType<Modules>> MODULES = COMPONENTS.registerComponentType("modules",
            b -> b.persistent(Modules.CODEC).networkSynchronized(Modules.STREAM));
    public static final Supplier<DataComponentType<String>> DESIGN = COMPONENTS.registerComponentType("design", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(64)));
    /** Cores proprias de blocos da MK2 e da MK3 (BlockPaint). */
    public static final Supplier<DataComponentType<String>> SKIN = COMPONENTS.registerComponentType("skin", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(BlockPaint.CHARS)));
    public static final Supplier<DataComponentType<Reactor>> REACTOR = COMPONENTS.registerComponentType("reactor", b -> b.persistent(Reactor.CODEC).networkSynchronized(Reactor.STREAM));
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> REACTOR_ITEMS = COMPONENTS.registerComponentType("reactor_items", b -> b.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC).networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));
    public static final Supplier<DataComponentType<Boolean>> FAVORITE = COMPONENTS.registerComponentType("favorite", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<Integer>> CHARGER = COMPONENTS.registerComponentType("charger", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Integer>> ROD_LEFT = COMPONENTS.registerComponentType("rod_left", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<NanoStore>> NANO_STORE = COMPONENTS.registerComponentType("nano_store", b -> b.persistent(NanoStore.CODEC).networkSynchronized(NanoStore.STREAM));
    /** No peitoral da MK2.5 vestida: a maleta de onde ela saiu. */
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> CASE = COMPONENTS.registerComponentType("case", b -> b.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC).networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));
    public static final Supplier<DataComponentType<Integer>> NANO_KIND = COMPONENTS.registerComponentType("nano_kind", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Long>> READY_AT = COMPONENTS.registerComponentType("ready_at", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    public static final Supplier<DataComponentType<net.minecraft.core.GlobalPos>> SHIFT_POINT = COMPONENTS.registerComponentType("shift_point", b -> b.persistent(net.minecraft.core.GlobalPos.CODEC).networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));
    public static final Supplier<DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> FLUID = COMPONENTS.registerComponentType("fluid", b -> b.persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC).networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC));
    public static final Supplier<AttachmentType<PlayerData>> PLAYER_DATA = ATTACH.register("player_data",
            () -> AttachmentType.builder(() -> new PlayerData()).serialize(PlayerData.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<SuitState>> SUIT_STATE = ATTACH.register("suit_state",
            () -> AttachmentType.builder(() -> new SuitState()).serialize(Codec.INT.xmap(SuitState::new, s -> s.flags)).build());

    /** Portais que o jogador ja atravessou, para o Jervis trazer a MK3 por eles. */
    public static final Supplier<AttachmentType<List<Route.Passage>>> PASSAGES = ATTACH.register("passages", () -> AttachmentType.<List<Route.Passage>>builder(() -> List.of()).serialize(Route.Passage.CODEC.listOf()).copyOnDeath().build());

    // ---- Sons (sintetizados por tools/gen_sounds.py) ----
    public static final Supplier<SoundEvent> LASER_ION = sound("laser_ion"), LASER_PLASMA = sound("laser_plasma"), BEAM_CHARGE = sound("beam_charge"), BEAM_READY = sound("beam_ready"), BEAM_FIRE = sound("beam_fire"),
            SHIELD_UP = sound("shield_up"), SHIELD_DOWN = sound("shield_down"), SHIELD_HIT = sound("shield_hit"), SHIELD_BREAK = sound("shield_break"), NANO = sound("nano"), JERVIS_ON = sound("jervis"), JERVIS_ALERT = sound("jervis_alert"), SHIFT = sound("space_shift"), LOCK = sound("lock"), SERVO_SOUND = sound("servo"), HATCH = sound("hatch"),
            FLIGHT_START = sound("flight_start"), FLIGHT_STOP = sound("flight_stop"), FLIGHT_LOOP = sound("flight_loop"), STEP_STEAM = sound("step_steam"), STEP_SERVO = sound("step_servo"), STEP_NANO = sound("step_nano"), PUNCH = sound("punch_servo"),
            PUNCH_PISTON = sound("punch_piston"), MK1_BOOT = sound("mk1_boot"), THERMAL_ON = sound("thermal_on"), THERMAL_OFF = sound("thermal_off"), SHIFT_END = sound("shift_end"), DRONE_LOCK = sound("drone_lock"), DRILL = sound("drill"), SONAR = sound("sonar"), OVERHEAT = sound("overheat"), VENT = sound("vent"), SEISMIC = sound("seismic"), LAMP = sound("lamp"), TICK = sound("tick"), AIR_LOW = sound("air_low"), STEP_STEAM_WET = sound("step_steam_wet"), STEP_SERVO_WET = sound("step_servo_wet"), STEP_NANO_WET = sound("step_nano_wet"), HARPOON_FIRE = sound("harpoon_fire"), HARPOON_HIT = sound("harpoon_hit"),
            ZIP_FIRE = sound("zip_fire"), ZIP_HOOK = sound("zip_hook"), ZIP_GRAB = sound("zip_grab"), ZIP_SLIDE = sound("zip_slide"), ZIP_BREAK = sound("zip_break"), BEE_LOOP = sound("bee_loop"), BEE_OUT = sound("bee_out"), BEE_IN = sound("bee_in"), BEE_DROP = sound("bee_drop"), BEE_TAKE = sound("bee_take"), HIVE_COPY = sound("hive_copy"), GENERATOR_CHUG = sound("generator_chug"), GENERATOR_HUM = sound("generator_hum");
    private static Supplier<SoundEvent> sound(String n) { return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(ExoArmors.id(n))); }

    // ---- Componentes ----
    public static final List<DeferredItem<? extends Item>> PARTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static final DeferredItem<Item> REINFORCED_PLATE = part("reinforced_plate"), SERVO = part("servo_motor"), PRESSURE_CORE = part("pressure_core"),
            CIRCUIT = part("control_circuit"), CERAMIC = part("ceramic_plate"), THRUSTER = part("ion_thruster"), ION_CELL = part("ion_cell"),
            HEXALLOY = part("hexalloy_scale"), ION_CIRCUIT = part("ion_circuit"), SWARM_CIRCUIT = part("swarm_circuit"), NANO_LINK = part("nano_link"), SWARM_CORE = part("swarm_core"), KIT = tip("dock_kit"), BAY = tip("dock_bay"),
            AI_CHIP = part("ai_chip"), NANO_BRAIN = part("nano_brain"), FUEL_ROD = own("fuel_rod", dev.exoarmors.item.FuelRodItem::new), NANO_KIT = tip("nano_kit"), FAB_KIT = tip("fab_kit"), GENERATOR_KIT2 = tip("generator_kit_mk2"), GENERATOR_KIT3 = tip("generator_kit_mk3"), GENERATOR_KIT4 = tip("generator_kit_mk4"), BOOSTER = own("range_booster", p -> new dev.exoarmors.item.BoosterItem(p.stacksTo(16).rarity(Rarity.RARE)));
    public static final DeferredItem<dev.exoarmors.item.CellItem> COOLANT_CELL = cell("coolant_cell", Reactor.COOLANT, 400), FUEL_CELL = cell("fuel_cell", Reactor.WATER, 25);
    private static DeferredItem<dev.exoarmors.item.CellItem> cell(String n, int size, int rate) { var i = ITEMS.registerItem(n, p -> new dev.exoarmors.item.CellItem(size, rate, p.stacksTo(1))); PARTS.add(i); return i; }
    public static final DeferredItem<Item> DATA_COLLECTOR = own("data_collector", p -> new dev.exoarmors.item.DataCollectorItem(p.stacksTo(1)));
    public static final DeferredItem<Item> COMMUNICATOR = own("communicator", p -> new dev.exoarmors.item.CommunicatorItem(p.stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<dev.exoarmors.item.NanoCoreItem> NANO_CORE = ITEMS.registerItem("nano_core", p -> new dev.exoarmors.item.NanoCoreItem(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<dev.exoarmors.item.SuitcaseItem> SUITCASE = ITEMS.registerItem("suitcase", p -> new dev.exoarmors.item.SuitcaseItem(p.stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<dev.exoarmors.item.NanoToolItem> NANO_TOOL = ITEMS.registerItem("nano_tool", p -> new dev.exoarmors.item.NanoToolItem(p.stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> COUPLER = ITEMS.registerItem("net_coupler", dev.exoarmors.item.CouplerItem::new);
    public static final DeferredItem<dev.exoarmors.item.WrenchItem> WRENCH = ITEMS.registerItem("exo_wrench", p -> new dev.exoarmors.item.WrenchItem(p.stacksTo(1)));
    static { PARTS.add(COUPLER); PARTS.add(WRENCH); }
    public static final Map<SuitModule, DeferredItem<dev.exoarmors.item.ModuleItem>> MODULE = Collections.synchronizedMap(new TreeMap<>());
    static { for (SuitModule m : SuitModule.own()) module(m, ITEMS); }
    static void module(SuitModule m, DeferredRegister.Items to) { MODULE.put(m, to.registerItem("module_" + m.id, p -> new dev.exoarmors.item.ModuleItem(m, p.stacksTo(16)))); }
    private static DeferredItem<Item> tip(String n) {
        DeferredItem<Item> i = ITEMS.registerItem(n, p -> new Item(p) { @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors." + n).withStyle(net.minecraft.ChatFormatting.GRAY)); } });
        PARTS.add(i); return i;
    }
    private static DeferredItem<Item> own(String n, java.util.function.Function<Item.Properties, Item> f) { DeferredItem<Item> i = ITEMS.registerItem(n, f); PARTS.add(i); return i; }
    private static DeferredItem<Item> part(String n) { DeferredItem<Item> i = ITEMS.registerSimpleItem(n); PARTS.add(i); return i; }

    // ---- Armaduras ----
    /** Em ordem de armadura; as de addons vem depois. */
    private static final Map<SuitType, List<DeferredItem<ExoArmorItem>>> PIECES = Collections.synchronizedMap(new TreeMap<>());
    public static final Map<SuitType, Map<Type, DeferredItem<ExoArmorItem>>> SUITS = Collections.synchronizedMap(new TreeMap<>());
    public static List<DeferredItem<ExoArmorItem>> armor() { return PIECES.values().stream().flatMap(List::stream).toList(); }
    static { for (SuitType t : SuitType.own()) suit(t, ITEMS, MATERIALS); }
    static void suit(SuitType t, DeferredRegister.Items items, DeferredRegister<ArmorMaterial> mats) {
        SuitStats v = t.stats; Map<Type, Integer> d = new EnumMap<>(Type.class);
        d.put(Type.HELMET, v.armor[0]); d.put(Type.CHESTPLATE, v.armor[1]); d.put(Type.LEGGINGS, v.armor[2]); d.put(Type.BOOTS, v.armor[3]); d.put(Type.BODY, v.armor[1]);
        // Sem camadas de textura: o modelo 3D e desenhado por ExoSuitLayer.
        var mat = mats.register(t.id, () -> new ArmorMaterial(d, 12, t.base == SuitType.MK1 ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(t.repair.get()), List.of(), v.toughness, v.knockback));
        Map<Type, DeferredItem<ExoArmorItem>> m = new EnumMap<>(Type.class); List<DeferredItem<ExoArmorItem>> l = new ArrayList<>();
        for (Type p : new Type[]{Type.HELMET, Type.CHESTPLATE, Type.LEGGINGS, Type.BOOTS}) {
            var it = items.register(t.id + "_" + p.getName(), () -> new ExoArmorItem(t, mat, p, new Item.Properties().durability(p.getDurability(v.durability)).rarity(t.tier >= 3 ? Rarity.EPIC : t.tier == 2 ? Rarity.RARE : Rarity.UNCOMMON).component(ENERGY.get(), 0)));
            m.put(p, it); l.add(it);
        }
        SUITS.put(t, m); PIECES.put(t, l);
    }

    // ---- Blocos ----
    private static BlockBehaviour.Properties metal() { return BlockBehaviour.Properties.of().strength(4, 8).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().noOcclusion(); }
    public static final DeferredBlock<BenchBlock> BENCH = BLOCKS.register("exo_bench", () -> new BenchBlock(metal().lightLevel(s -> 7)));
    public static final DeferredBlock<DockBlock> DOCK = BLOCKS.register("suit_dock", () -> new DockBlock(metal().lightLevel(s -> 5).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<DockPartBlock> DOCK_PART = BLOCKS.register("suit_dock_part", () -> new DockPartBlock(metal().lightLevel(s -> 5).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<DockBlock> NANO_DOCK = BLOCKS.register("nano_dock", () -> new DockBlock(metal().lightLevel(s -> 8).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));
    public static final DeferredBlock<DockPartBlock> NANO_DOCK_PART = BLOCKS.register("nano_dock_part", () -> new DockPartBlock(metal().lightLevel(s -> 8).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true));
    public static final DeferredBlock<GeneratorBlock> GENERATOR = generator("steam_generator", 1);
    /** Do MK1, a vapor, ao MK4; cada um vira o seguinte com o kit dele. */
    public static final List<DeferredBlock<GeneratorBlock>> GENERATORS = List.of(GENERATOR, generator("generator_mk2", 2), generator("generator_mk3", 3), generator("generator_mk4", 4));
    private static DeferredBlock<GeneratorBlock> generator(String n, int tier) { return BLOCKS.register(n, () -> new GeneratorBlock(metal().lightLevel(s -> s.getValue(GeneratorBlock.LIT) ? 13 : 0), tier)); }
    public static final DeferredBlock<RackBlock> RACK = BLOCKS.register("suit_rack", () -> new RackBlock(metal().lightLevel(s -> s.getValue(RackBlock.PART) == 2 ? 6 : 0).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<CableBlock> CABLE = BLOCKS.register("exo_cable", () -> new CableBlock(BlockBehaviour.Properties.of().strength(1, 4).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<FacadeBlock> FACADE = BLOCKS.register("facade", () -> new FacadeBlock(BlockBehaviour.Properties.of().strength(1, 4).sound(SoundType.COPPER).noOcclusion().isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredBlock<ServerBlock> SERVER = BLOCKS.register("jervis_server", () -> new ServerBlock(metal().lightLevel(s -> s.getValue(ServerBlock.OPEN) ? 7 : 4).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<FabBlock> FAB = BLOCKS.register("fab_station", () -> new FabBlock(metal().lightLevel(s -> 8).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<FabPartBlock> FAB_PART = BLOCKS.register("fab_station_part", () -> new FabPartBlock(metal().lightLevel(s -> s.getValue(FabPartBlock.CELL) >= 27 ? 9 : 0).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    static {
        ITEMS.registerItem("facade", p -> new dev.exoarmors.item.FacadeItem(FACADE.get(), p));
        for (var b : List.of(SERVER, FAB)) ITEMS.registerItem(b.getId().getPath(), p -> new BlockItem(b.get(), p) { @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors." + b.getId().getPath()).withStyle(net.minecraft.ChatFormatting.GRAY)); int n = s.getOrDefault(JERVIS_FNS.get(), 0); if (n != 0) t.add(Component.translatable("tooltip.exoarmors.jervis_server.fns", Integer.bitCount(n), JervisFn.values().length).withColor(0xFFD27A)); } });
        for (var b : List.of(RACK, DOCK, NANO_DOCK)) ITEMS.registerSimpleBlockItem(b); GENERATORS.forEach(ITEMS::registerSimpleBlockItem);
        for (var b : List.of(BENCH, CABLE)) ITEMS.registerItem(b.getId().getPath(), p -> new BlockItem(b.get(), p) { @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors." + b.getId().getPath()).withStyle(net.minecraft.ChatFormatting.GRAY)); } });
    }

    public static final Supplier<BlockEntityType<BenchBlockEntity>> BENCH_BE = BES.register("exo_bench", () -> BlockEntityType.Builder.of(BenchBlockEntity::new, BENCH.get()).build(null));
    public static final Supplier<BlockEntityType<DockBlockEntity>> DOCK_BE = BES.register("suit_dock", () -> BlockEntityType.Builder.of(DockBlockEntity::new, DOCK.get(), NANO_DOCK.get()).build(null));
    public static final Supplier<BlockEntityType<PartBlockEntity>> PART_BE = BES.register("machine_part", () -> BlockEntityType.Builder.of(PartBlockEntity::new, BENCH.get(), DOCK_PART.get(), NANO_DOCK_PART.get(), SERVER.get(), FAB_PART.get()).build(null));
    public static final Supplier<BlockEntityType<FacadeBlockEntity>> FACADE_BE = BES.register("facade", () -> BlockEntityType.Builder.of(FacadeBlockEntity::new, FACADE.get()).build(null));
    public static final Supplier<BlockEntityType<ServerBlockEntity>> SERVER_BE = BES.register("jervis_server", () -> BlockEntityType.Builder.of(ServerBlockEntity::new, SERVER.get()).build(null));
    public static final Supplier<BlockEntityType<FabBlockEntity>> FAB_BE = BES.register("fab_station", () -> BlockEntityType.Builder.of(FabBlockEntity::new, FAB.get()).build(null));
    public static final Supplier<BlockEntityType<RackBlockEntity>> RACK_BE = BES.register("suit_rack", () -> BlockEntityType.Builder.of(RackBlockEntity::new, RACK.get()).build(null));
    public static final Supplier<BlockEntityType<CableBlockEntity>> CABLE_BE = BES.register("exo_cable", () -> BlockEntityType.Builder.of(CableBlockEntity::new, CABLE.get()).build(null));
    public static final Supplier<BlockEntityType<GeneratorBlockEntity>> GENERATOR_BE = BES.register("steam_generator", () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, GENERATORS.stream().map(DeferredBlock::get).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    public static final Supplier<MenuType<BenchMenu>> BENCH_MENU = MENUS.register("exo_bench", () -> IMenuTypeExtension.create((id, inv, buf) -> new BenchMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<DockMenu>> DOCK_MENU = MENUS.register("suit_dock", () -> IMenuTypeExtension.create((id, inv, buf) -> new DockMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<CrateMenu>> CRATE_MENU = MENUS.register("suit_crate", () -> IMenuTypeExtension.create((id, inv, buf) -> new CrateMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<ReactorMenu>> REACTOR_MENU = MENUS.register("reactor", () -> IMenuTypeExtension.create((id, inv, buf) -> new ReactorMenu(id, inv)));
    public static final Supplier<MenuType<GeneratorMenu>> GENERATOR_MENU = MENUS.register("steam_generator", () -> IMenuTypeExtension.create((id, inv, buf) -> new GeneratorMenu(id, inv, buf.readBlockPos())));

    public static final Supplier<EntityType<ExoBolt>> BOLT = ENTITIES.register("bolt", () -> EntityType.Builder.<ExoBolt>of(ExoBolt::new, MobCategory.MISC).sized(.35f, .35f).clientTrackingRange(8).updateInterval(2).fireImmune().build("bolt"));
    public static final Supplier<EntityType<HarpoonEntity>> HARPOON = ENTITIES.register("harpoon", () -> EntityType.Builder.<HarpoonEntity>of(HarpoonEntity::new, MobCategory.MISC).sized(.4f, .4f).clientTrackingRange(8).updateInterval(2).fireImmune().build("harpoon"));
    public static final Supplier<EntityType<ZiplineEntity>> ZIPLINE = ENTITIES.register("zipline", () -> EntityType.Builder.<ZiplineEntity>of(ZiplineEntity::new, MobCategory.MISC).sized(.6f, 2).clientTrackingRange(10).updateInterval(20).fireImmune().build("zipline"));
    public static final Supplier<EntityType<BeeEntity>> BEE = ENTITIES.register("bee", () -> EntityType.Builder.<BeeEntity>of(BeeEntity::new, MobCategory.MISC).sized(.4f, .4f).clientTrackingRange(8).updateInterval(1).fireImmune().build("bee"));
    public static final Supplier<EntityType<SuitPieceEntity>> PIECE = ENTITIES.register("suit_piece", () -> EntityType.Builder.<SuitPieceEntity>of(SuitPieceEntity::new, MobCategory.MISC).sized(.6f, .6f).clientTrackingRange(10).updateInterval(1).fireImmune().build("suit_piece"));

    public static final Supplier<EntityType<OpenSuitEntity>> OPEN_SUIT = ENTITIES.register("open_suit", () -> EntityType.Builder.<OpenSuitEntity>of(OpenSuitEntity::new, MobCategory.MISC).sized(.9f, 2).clientTrackingRange(8).updateInterval(3).fireImmune().build("open_suit"));
    public static final Supplier<RecipeType<AssemblyRecipe>> ASSEMBLY = RECIPES.register("assembly", () -> RecipeType.simple(ExoArmors.id("assembly")));
    public static final Supplier<RecipeSerializer<AssemblyRecipe>> ASSEMBLY_SERIALIZER = SERIALIZERS.register("assembly", AssemblyRecipe.Serializer::new);
    public static final Supplier<RecipeSerializer<FacadeRecipe>> FACADE_RECIPE = SERIALIZERS.register("facade", () -> new SimpleCraftingRecipeSerializer<>(FacadeRecipe::new));

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.exoarmors"))
                .icon(() -> new ItemStack(SUITS.get(SuitType.MK2).get(Type.HELMET).get())).displayItems((p, out) -> {
                    out.accept(BENCH.get()); out.accept(SERVER.get()); out.accept(FAB.get()); out.accept(RACK.get()); out.accept(DOCK.get()); out.accept(NANO_DOCK.get()); out.accept(CABLE.get()); out.accept(FACADE.get()); GENERATORS.forEach(g -> out.accept(g.get()));
                    PARTS.forEach(i -> out.accept(i.get()));
                    MODULE.forEach((m, i) -> { if (m.available()) out.accept(i.get()); });
                    if (SuitType.MK25.enabled()) { out.accept(SUITCASE.get()); out.accept(dev.exoarmors.item.SuitcaseItem.charged()); } if (SuitType.MK4.enabled()) { out.accept(NANO_CORE.get()); out.accept(dev.exoarmors.item.NanoCoreItem.charged()); } out.accept(COOLANT_CELL.get().full()); out.accept(FUEL_CELL.get().full());
                    for (var a : armor()) {
                        if (a.get().suit == SuitType.MK4 || a.get().suit == SuitType.MK25 || !a.get().suit.enabled()) continue; // so existem dentro do nucleo e da maleta
                        out.accept(a.get());
                        ItemStack s = new ItemStack(a.get()); s.set(ENERGY.get(), a.get().capacity()); out.accept(s);
                    }
                }).build());
    }

    static void register(IEventBus bus) {
        List<DeferredRegister<?>> all = List.of(COMPONENTS, ATTACH, MATERIALS, BLOCKS, ITEMS, BES, ENTITIES, MENUS, RECIPES, SERIALIZERS, SOUNDS, TABS);
        Legacy.aliases(all); CONDITIONS.register(bus); for (var r : all) r.register(bus);
    }
    private Reg() {}
}

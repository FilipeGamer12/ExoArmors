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
    public static final Supplier<AttachmentType<PlayerData>> PLAYER_DATA = ATTACH.register("player_data",
            () -> AttachmentType.builder(() -> new PlayerData()).serialize(PlayerData.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<SuitState>> SUIT_STATE = ATTACH.register("suit_state",
            () -> AttachmentType.builder(() -> new SuitState()).serialize(Codec.INT.xmap(SuitState::new, s -> s.flags)).build());

    // ---- Sons (sintetizados por tools/gen_sounds.py) ----
    public static final Supplier<SoundEvent> LASER_ION = sound("laser_ion"), LASER_PLASMA = sound("laser_plasma"), BEAM_CHARGE = sound("beam_charge"), BEAM_READY = sound("beam_ready"), BEAM_FIRE = sound("beam_fire"),
            SHIELD_UP = sound("shield_up"), SHIELD_DOWN = sound("shield_down"), SHIELD_HIT = sound("shield_hit"), SHIELD_BREAK = sound("shield_break"), LOCK = sound("lock"), SERVO_SOUND = sound("servo"), HATCH = sound("hatch");
    private static Supplier<SoundEvent> sound(String n) { return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(ExoArmors.id(n))); }

    // ---- Componentes ----
    public static final List<DeferredItem<? extends Item>> PARTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static final DeferredItem<Item> REINFORCED_PLATE = part("reinforced_plate"), SERVO = part("servo_motor"), PRESSURE_CORE = part("pressure_core"),
            CIRCUIT = part("control_circuit"), CERAMIC = part("ceramic_plate"), THRUSTER = part("ion_thruster"), ION_CELL = part("ion_cell"),
            HEXALLOY = part("hexalloy_scale"), ION_CIRCUIT = part("ion_circuit"), SWARM_CIRCUIT = part("swarm_circuit"), NANO_LINK = part("nano_link"), SWARM_CORE = part("swarm_core"), KIT = tip("dock_kit"), BAY = tip("dock_bay");
    public static final DeferredItem<Item> COUPLER = ITEMS.registerItem("net_coupler", dev.exoarmors.item.CouplerItem::new);
    static { PARTS.add(COUPLER); }
    public static final Map<SuitModule, DeferredItem<dev.exoarmors.item.ModuleItem>> MODULE = Collections.synchronizedMap(new TreeMap<>());
    static { for (SuitModule m : SuitModule.own()) module(m, ITEMS); }
    static void module(SuitModule m, DeferredRegister.Items to) { MODULE.put(m, to.registerItem("module_" + m.id, p -> new dev.exoarmors.item.ModuleItem(m, p.stacksTo(16)))); }
    private static DeferredItem<Item> tip(String n) {
        DeferredItem<Item> i = ITEMS.registerItem(n, p -> new Item(p) { @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors." + n).withStyle(net.minecraft.ChatFormatting.GRAY)); } });
        PARTS.add(i); return i;
    }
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
            var it = items.register(t.id + "_" + p.getName(), () -> new ExoArmorItem(t, mat, p, new Item.Properties().durability(p.getDurability(v.durability)).rarity(t.tier == 3 ? Rarity.EPIC : t.tier == 2 ? Rarity.RARE : Rarity.UNCOMMON).component(ENERGY.get(), 0)));
            m.put(p, it); l.add(it);
        }
        SUITS.put(t, m); PIECES.put(t, l);
    }

    // ---- Blocos ----
    private static BlockBehaviour.Properties metal() { return BlockBehaviour.Properties.of().strength(4, 8).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().noOcclusion(); }
    public static final DeferredBlock<BenchBlock> BENCH = BLOCKS.register("exo_bench", () -> new BenchBlock(metal().lightLevel(s -> 7)));
    public static final DeferredBlock<DockBlock> DOCK = BLOCKS.register("suit_dock", () -> new DockBlock(metal().lightLevel(s -> 5).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<DockPartBlock> DOCK_PART = BLOCKS.register("suit_dock_part", () -> new DockPartBlock(metal().lightLevel(s -> 5).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<GeneratorBlock> GENERATOR = BLOCKS.register("steam_generator", () -> new GeneratorBlock(metal().lightLevel(s -> s.getValue(GeneratorBlock.LIT) ? 13 : 0)));
    public static final DeferredBlock<RackBlock> RACK = BLOCKS.register("suit_rack", () -> new RackBlock(metal().lightLevel(s -> s.getValue(RackBlock.PART) == 2 ? 6 : 0).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<CableBlock> CABLE = BLOCKS.register("exo_cable", () -> new CableBlock(BlockBehaviour.Properties.of().strength(1, 4).sound(SoundType.COPPER).noOcclusion()));
    static {
        for (var b : List.of(RACK, DOCK, GENERATOR)) ITEMS.registerSimpleBlockItem(b);
        for (var b : List.of(BENCH, CABLE)) ITEMS.registerItem(b.getId().getPath(), p -> new BlockItem(b.get(), p) { @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors." + b.getId().getPath()).withStyle(net.minecraft.ChatFormatting.GRAY)); } });
    }

    public static final Supplier<BlockEntityType<BenchBlockEntity>> BENCH_BE = BES.register("exo_bench", () -> BlockEntityType.Builder.of(BenchBlockEntity::new, BENCH.get()).build(null));
    public static final Supplier<BlockEntityType<DockBlockEntity>> DOCK_BE = BES.register("suit_dock", () -> BlockEntityType.Builder.of(DockBlockEntity::new, DOCK.get()).build(null));
    public static final Supplier<BlockEntityType<RackBlockEntity>> RACK_BE = BES.register("suit_rack", () -> BlockEntityType.Builder.of(RackBlockEntity::new, RACK.get()).build(null));
    public static final Supplier<BlockEntityType<GeneratorBlockEntity>> GENERATOR_BE = BES.register("steam_generator", () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, GENERATOR.get()).build(null));

    public static final Supplier<MenuType<BenchMenu>> BENCH_MENU = MENUS.register("exo_bench", () -> IMenuTypeExtension.create((id, inv, buf) -> new BenchMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<DockMenu>> DOCK_MENU = MENUS.register("suit_dock", () -> IMenuTypeExtension.create((id, inv, buf) -> new DockMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<CrateMenu>> CRATE_MENU = MENUS.register("suit_crate", () -> IMenuTypeExtension.create((id, inv, buf) -> new CrateMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<GeneratorMenu>> GENERATOR_MENU = MENUS.register("steam_generator", () -> IMenuTypeExtension.create((id, inv, buf) -> new GeneratorMenu(id, inv, buf.readBlockPos())));

    public static final Supplier<EntityType<ExoBolt>> BOLT = ENTITIES.register("bolt", () -> EntityType.Builder.<ExoBolt>of(ExoBolt::new, MobCategory.MISC).sized(.35f, .35f).clientTrackingRange(8).updateInterval(2).fireImmune().build("bolt"));
    public static final Supplier<EntityType<SuitPieceEntity>> PIECE = ENTITIES.register("suit_piece", () -> EntityType.Builder.<SuitPieceEntity>of(SuitPieceEntity::new, MobCategory.MISC).sized(.6f, .6f).clientTrackingRange(10).updateInterval(1).fireImmune().build("suit_piece"));

    public static final Supplier<RecipeType<AssemblyRecipe>> ASSEMBLY = RECIPES.register("assembly", () -> RecipeType.simple(ExoArmors.id("assembly")));
    public static final Supplier<RecipeSerializer<AssemblyRecipe>> ASSEMBLY_SERIALIZER = SERIALIZERS.register("assembly", AssemblyRecipe.Serializer::new);

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.exoarmors"))
                .icon(() -> new ItemStack(SUITS.get(SuitType.MK2).get(Type.HELMET).get())).displayItems((p, out) -> {
                    out.accept(BENCH.get()); out.accept(RACK.get()); out.accept(DOCK.get()); out.accept(CABLE.get()); out.accept(GENERATOR.get());
                    PARTS.forEach(i -> out.accept(i.get()));
                    MODULE.forEach((m, i) -> { if (m.available()) out.accept(i.get()); });
                    for (var a : armor()) {
                        out.accept(a.get());
                        ItemStack s = new ItemStack(a.get()); s.set(ENERGY.get(), a.get().capacity()); out.accept(s);
                    }
                }).build());
    }

    static void register(IEventBus bus) {
        List<DeferredRegister<?>> all = List.of(COMPONENTS, ATTACH, MATERIALS, BLOCKS, ITEMS, BES, ENTITIES, MENUS, RECIPES, SERIALIZERS, SOUNDS, TABS);
        Legacy.aliases(all); for (var r : all) r.register(bus);
    }
    private Reg() {}
}

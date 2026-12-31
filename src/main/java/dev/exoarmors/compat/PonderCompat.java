package dev.exoarmors.compat;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Cenas do Ponder (vem com o Create). Os textos estao nos arquivos de idioma: exoarmors.ponder.CENA.text_N, na ordem das falas. */
public final class PonderCompat implements PonderPlugin {
    public static void setup() { PonderIndex.addPlugin(new PonderCompat()); }
    @Override public String getModId() { return ExoArmors.ID; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> h) {
        h.forComponents(ExoArmors.id("exo_bench")).addStoryBoard("bench", PonderCompat::bench);
        h.forComponents(ExoArmors.id("steam_generator"), ExoArmors.id("generator_mk2"), ExoArmors.id("generator_mk3"), ExoArmors.id("generator_mk4"), ExoArmors.id("exo_cable"), ExoArmors.id("exo_bench")).addStoryBoard("energy", PonderCompat::energy);
        h.forComponents(ExoArmors.id("suit_rack")).addStoryBoard("rack", PonderCompat::rack);
        h.forComponents(ExoArmors.id("suit_dock"), ExoArmors.id("dock_kit"), ExoArmors.id("suit_rack")).addStoryBoard("dock", PonderCompat::kit);
        h.forComponents(ExoArmors.id("suit_dock"), ExoArmors.id("dock_bay")).addStoryBoard("dock", PonderCompat::dock);
        h.forComponents(ExoArmors.id("suitcase")).addStoryBoard("dock", PonderCompat::suitcase);
        h.forComponents(ExoArmors.id("nano_dock"), ExoArmors.id("nano_kit"), ExoArmors.id("suit_dock"), ExoArmors.id("nano_core")).addStoryBoard("nanodock", PonderCompat::nanodock);
        h.forComponents(ExoArmors.id("nano_dock"), ExoArmors.id("nano_core")).addStoryBoard("editor", PonderCompat::editor);
        h.forComponents(ExoArmors.id("net_coupler"), ExoArmors.id("exo_cable")).addStoryBoard("network", PonderCompat::network);
        h.forComponents(ExoArmors.id("fab_station"), ExoArmors.id("fab_kit"), ExoArmors.id("exo_bench")).addStoryBoard("fab", PonderCompat::fab);
        h.forComponents(ExoArmors.id("jervis_server"), ExoArmors.id("communicator")).addStoryBoard("server", PonderCompat::server);
        h.forComponents(ExoArmors.id("range_booster"), ExoArmors.id("jervis_server")).addStoryBoard("server", PonderCompat::booster);
        h.forComponents(ExoArmors.id("facade"), ExoArmors.id("exo_cable"), ExoArmors.id("exo_wrench")).addStoryBoard("network", PonderCompat::facade);
    }
    @Override public void registerTags(PonderTagRegistrationHelper<ResourceLocation> h) {
        ResourceLocation tag = ExoArmors.id("machines");
        h.registerTag(tag).addToIndex().item(Reg.BENCH.get(), true, false).title("ExoArmors").description("Suits, docks and power").register();
        var t = h.addToTag(tag);
        for (String s : new String[]{"exo_bench", "steam_generator", "generator_mk2", "generator_mk3", "generator_mk4", "exo_cable", "net_coupler", "suit_rack", "dock_kit", "suit_dock", "nano_kit", "nano_dock", "fab_station", "fab_kit", "jervis_server", "range_booster", "communicator", "facade", "suitcase"}) t.add(ExoArmors.id(s));
    }

    // ---- auxiliares
    /** Mostra a proxima fala apontando para um ponto e espera ela terminar. */
    private static void say(SceneBuilder s, Vec3 at, int ticks) { s.overlay().showText(ticks).text("").pointAt(at).placeNearTarget().attachKeyFrame(); s.idle(ticks + 12); }
    private static void click(SceneBuilder s, Vec3 at, ItemStack with) { s.overlay().showControls(at, Pointing.DOWN, 40).rightClick().withItem(with); s.idle(20); }
    private static ItemStack piece(SuitType t, int i) { return new ItemStack(Reg.SUITS.get(t).get(new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}[i]).get()); }
    private static ItemStack charged(SuitType t, int i) { ItemStack s = piece(t, i); s.set(Reg.ENERGY.get(), ((dev.exoarmors.item.ExoArmorItem) s.getItem()).capacity()); return s; }
    /** O Ponder pausa o jogo: as docas de demonstracao seguem o relogio real (SuitAnim.now). */
    private static long now() { return net.minecraft.Util.getMillis() / 50; }
    private static void sparks(SceneBuilder s, SceneBuildingUtil u, BlockPos p) { s.effects().emitParticles(u.vector().topOf(p), s.effects().particleEmitterWithinBlockSpace(ParticleTypes.ELECTRIC_SPARK, new Vec3(0, .05, 0)), 3, 14); }
    /** Troca a plataforma 3x3 (ar ou doca) em volta de c. */
    private static void platform(SceneBuilder s, SceneBuildingUtil u, BlockPos c, boolean on) {
        for (int i = 0; i < 9; i++) if (i != 4) s.world().setBlock(c.offset(i % 3 - 1, 0, i / 3 - 1), on ? Reg.DOCK_PART.get().defaultBlockState().setValue(DockPartBlock.CELL, i).setValue(DockPartBlock.CONSOLE, i == 3) : Blocks.AIR.defaultBlockState(), false);
    }

    // ---- cenas
    private static void bench(SceneBuilder s, SceneBuildingUtil u) {
        s.title("bench", ""); s.configureBasePlate(0, 0, 5); s.showBasePlate(); s.idle(10);
        BlockPos b = u.grid().at(2, 1, 2), chest = u.grid().at(3, 1, 2);
        s.world().showSection(u.select().fromTo(1, 1, 2, 2, 1, 2), Direction.DOWN); s.idle(15);
        say(s, u.vector().topOf(b), 70);
        say(s, u.vector().blockSurface(b.west(), Direction.WEST), 80);
        s.world().showSection(u.select().position(chest), Direction.WEST); s.idle(10);
        say(s, u.vector().topOf(chest), 80);
        sparks(s, u, b); say(s, u.vector().topOf(b), 90);
        click(s, u.vector().topOf(b), new ItemStack(Items.AIR)); say(s, u.vector().topOf(b), 70);
        s.markAsFinished();
    }
    private static void energy(SceneBuilder s, SceneBuildingUtil u) {
        s.title("energy", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        BlockPos gen = u.grid().at(1, 1, 3), b = u.grid().at(3, 1, 3), rack = u.grid().at(5, 1, 3);
        s.world().showSection(u.select().position(gen), Direction.DOWN); s.idle(10);
        click(s, u.vector().topOf(gen), new ItemStack(Items.COAL));
        s.world().modifyBlock(gen, q -> q.setValue(GeneratorBlock.LIT, true), false); say(s, u.vector().topOf(gen), 70);
        s.world().showSection(u.select().fromTo(2, 1, 3, 3, 1, 3), Direction.WEST); s.idle(10); sparks(s, u, b); say(s, u.vector().topOf(b), 70);
        s.world().showSection(u.select().position(4, 1, 3), Direction.DOWN); s.idle(5);
        s.world().showSection(u.select().fromTo(5, 1, 3, 5, 3, 3), Direction.DOWN); s.idle(10);
        say(s, u.vector().topOf(4, 1, 3), 80);
        s.world().modifyBlockEntity(rack, RackBlockEntity.class, r -> { r.linked = true; r.energy.set(48_000); for (int i = 0; i < 4; i++) r.items.setStackInSlot(i, charged(SuitType.MK1, i)); });
        sparks(s, u, u.grid().at(4, 1, 3)); say(s, u.vector().centerOf(5, 2, 3), 80);
        s.markAsFinished();
    }
    private static void rack(SceneBuilder s, SceneBuildingUtil u) {
        s.title("rack", ""); s.configureBasePlate(0, 0, 5); s.showBasePlate(); s.idle(10);
        BlockPos r = u.grid().at(2, 1, 2); Vec3 body = u.vector().centerOf(2, 2, 2);
        s.world().showSection(u.select().fromTo(2, 1, 2, 2, 3, 2), Direction.DOWN); s.world().modifyBlockEntity(r, RackBlockEntity.class, q -> { q.linked = true; q.energy.set(50_000); }); s.idle(10);
        say(s, body, 60);
        s.overlay().showControls(body, Pointing.RIGHT, 60).rightClick().withItem(piece(SuitType.MK1, 1));
        for (int i = 3; i >= 0; i--) { int k = i; s.idle(9); s.world().modifyBlockEntity(r, RackBlockEntity.class, q -> q.items.setStackInSlot(k, charged(SuitType.MK1, k))); }
        s.idle(12); say(s, body, 70);
        click(s, body, ItemStack.EMPTY);
        s.world().modifyBlockEntity(r, RackBlockEntity.class, q -> { q.mode = RackBlockEntity.OPENED; q.begun = now(); }); s.idle(26);
        say(s, body, 70); // fica aberta enquanto se le
        s.world().modifyBlockEntity(r, RackBlockEntity.class, q -> { q.mode = RackBlockEntity.CLOSING; q.begun = now(); }); s.idle(28); s.world().modifyBlockEntity(r, RackBlockEntity.class, q -> q.mode = 0);
        s.overlay().showControls(body, Pointing.DOWN, 50).rightClick().whileSneaking(); s.idle(15); say(s, body, 80);
        s.markAsFinished();
    }
    private static void kit(SceneBuilder s, SceneBuildingUtil u) {
        s.title("kit", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f);
        BlockPos c = u.grid().at(3, 1, 3); platform(s, u, c, false);
        for (int i = 0; i < 3; i++) s.world().setBlock(c.above(i), Reg.RACK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH).setValue(RackBlock.PART, i), false);
        s.showBasePlate(); s.idle(10); s.world().showSection(u.select().layersFrom(1), Direction.DOWN); s.idle(15);
        say(s, u.vector().centerOf(3, 2, 3), 70);
        click(s, u.vector().centerOf(3, 2, 3), new ItemStack(Reg.KIT.get()));
        for (int i = 1; i < 3; i++) s.world().setBlock(c.above(i), Blocks.AIR.defaultBlockState(), false);
        s.world().setBlock(c, Reg.DOCK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH), false); platform(s, u, c, true);
        s.effects().indicateSuccess(c); s.idle(10); say(s, u.vector().topOf(c), 80);
        s.markAsFinished();
    }
    private static void dock(SceneBuilder s, SceneBuildingUtil u) {
        s.title("dock", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        BlockPos c = u.grid().at(3, 1, 3), console = c.west(); Vec3 up = u.vector().centerOf(3, 2, 3);
        s.world().showSection(u.select().layersFrom(1), Direction.DOWN); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.linked = true; d.energy.set(800_000); }); s.idle(15);
        say(s, u.vector().centerOf(console).add(0, .6, 0), 70);
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { for (int i = 0; i < 4; i++) d.items.setStackInSlot(i, charged(SuitType.MK2, i)); d.display = true; }); s.idle(40);
        say(s, up, 80);
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.mode = DockBlockEntity.PAINT; d.begun = now(); d.paint = new Paint(0x2F5D50, 0xE8DCC0, 0x5AFFA0); }); s.idle(DockBlockEntity.PAINT_AT);
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { for (int i = 0; i < 4; i++) { ItemStack q = d.items.getStackInSlot(i).copy(); q.set(Reg.PAINT.get(), new Paint(0x2F5D50, 0xE8DCC0, 0x5AFFA0)); d.items.setStackInSlot(i, q); } }); s.idle(DockBlockEntity.PAINT_END - DockBlockEntity.PAINT_AT);
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> d.mode = 0); say(s, up, 70);
        click(s, u.vector().topOf(c), new ItemStack(Reg.BAY.get())); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> d.bays = 4); s.effects().indicateSuccess(c); say(s, u.vector().topOf(c), 60);
        s.overlay().showControls(u.vector().topOf(c), Pointing.DOWN, 50).rightClick().whileSneaking(); s.idle(15); say(s, u.vector().topOf(c), 80);
        say(s, u.vector().centerOf(console).add(0, .6, 0), 70);
        s.markAsFinished();
    }
    private static void suitcase(SceneBuilder s, SceneBuildingUtil u) {
        s.title("suitcase", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10); BlockPos c = u.grid().at(3, 1, 3), console = c.west(); Vec3 at = u.vector().topOf(3, 0, 3); ItemStack bag = dev.exoarmors.item.SuitcaseItem.charged();
        var stand = s.world().createEntity(l -> { var a = new net.minecraft.world.entity.decoration.ArmorStand(l, at.x, at.y, at.z); a.setYRot(180); a.yBodyRot = a.yBodyRotO = a.yHeadRot = a.yHeadRotO = a.yRotO = 180; a.setNoBasePlate(true); a.setShowArms(true); return a; }); s.idle(15);
        click(s, at.add(0, 1.9, 0), bag); s.world().modifyEntity(stand, e -> { for (int i = 0; i < 4; i++) ((net.minecraft.world.entity.decoration.ArmorStand) e).setItemSlot(dev.exoarmors.Suit.SLOTS[i], charged(SuitType.MK25, i)); }); s.effects().emitParticles(at.add(0, 1, 0), s.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, new Vec3(0, .05, 0)), 6, 8);
        say(s, at.add(0, 1.4, 0), 80);
        s.world().modifyEntity(stand, e -> { for (int i = 0; i < 4; i++) ((net.minecraft.world.entity.decoration.ArmorStand) e).setItemSlot(dev.exoarmors.Suit.SLOTS[i], ItemStack.EMPTY); ((net.minecraft.world.entity.decoration.ArmorStand) e).setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, bag); }); say(s, at.add(0, 1.2, 0), 70); s.world().modifyEntity(stand, net.minecraft.world.entity.Entity::discard); s.idle(5);
        s.world().showSection(u.select().layersFrom(1), Direction.DOWN); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.linked = true; d.energy.set(800_000); }); s.idle(15);
        click(s, u.vector().topOf(c), bag); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { for (int i = 0; i < 4; i++) d.items.setStackInSlot(i, charged(SuitType.MK25, i)); d.display = true; }); s.idle(30); sparks(s, u, c); say(s, u.vector().centerOf(3, 2, 3), 80);
        say(s, u.vector().centerOf(console).add(0, .6, 0), 70); s.markAsFinished();
    }
    private static void nanodock(SceneBuilder s, SceneBuildingUtil u) {
        s.title("nanodock", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        BlockPos c = u.grid().at(3, 1, 3); Vec3 up = u.vector().centerOf(3, 2, 3); s.world().showSection(u.select().layersFrom(1), Direction.DOWN); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.linked = true; d.energy.set(800_000); }); s.idle(15);
        say(s, u.vector().topOf(c), 60);
        click(s, u.vector().topOf(c), new ItemStack(Reg.NANO_KIT.get())); nano(s, c); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.linked = true; d.energy.set(8_000_000); for (int i = 0; i < 4; i++) d.items.setStackInSlot(i, charged(SuitType.MK3, i)); d.display = true; }); s.effects().indicateSuccess(c); s.idle(25);
        say(s, up, 70);
        Paint p = new Paint(0x2F5D50, 0xE8DCC0, 0xFFC23C); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.mode = DockBlockEntity.PAINT; d.begun = now(); d.paint = p; }); s.idle(DockBlockEntity.PAINT_AT);
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { for (int i = 0; i < 4; i++) { ItemStack q = d.items.getStackInSlot(i).copy(); q.set(Reg.PAINT.get(), p); d.items.setStackInSlot(i, q); } }); s.idle(DockBlockEntity.PAINT_END - DockBlockEntity.PAINT_AT); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> d.mode = 0);
        say(s, up, 70);
        click(s, u.vector().topOf(c), new ItemStack(Reg.NANO_CORE.get())); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.selected = 1; for (int i = 0; i < 4; i++) d.items.setStackInSlot(4 + i, charged(SuitType.MK4, i)); }); s.idle(40);
        say(s, up, 60);
        morph(s, c, Paint.standard(SuitType.MK4)); say(s, up, 70);
        s.markAsFinished();
    }
    /** Troca a Doca MK2 da cena pela MK3. */
    private static void nano(SceneBuilder s, BlockPos c) {
        s.world().setBlock(c, Reg.NANO_DOCK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH), false); for (int i = 0; i < 9; i++) if (i != 4) s.world().setBlock(c.offset(i % 3 - 1, 0, i / 3 - 1), Reg.NANO_DOCK_PART.get().defaultBlockState().setValue(DockPartBlock.CELL, i).setValue(DockPartBlock.CONSOLE, i == 3), false);
    }
    /** Os nanobos refazem a MK4 da vaga selecionada com esta pintura e forma. */
    private static void morph(SceneBuilder s, BlockPos c, Paint p) {
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.bots = true; d.mode = DockBlockEntity.PAINT; d.begun = now(); d.paint = p; }); s.idle(DockBlockEntity.PAINT_AT);
        s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { for (int i = 0; i < 4; i++) { ItemStack q = d.cur(i).copy(); q.set(Reg.PAINT.get(), p.as("")); q.set(Reg.DESIGN.get(), p.design()); d.items.setStackInSlot(d.selected * 4 + i, q); } }); s.idle(DockBlockEntity.PAINT_END - DockBlockEntity.PAINT_AT); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.mode = 0; d.bots = false; });
    }
    private static void editor(SceneBuilder s, SceneBuildingUtil u) {
        s.title("editor", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        BlockPos c = u.grid().at(3, 1, 3), console = c.west(); Vec3 up = u.vector().centerOf(3, 2, 3); s.world().showSection(u.select().layersFrom(1), Direction.DOWN); s.world().modifyBlockEntity(c, DockBlockEntity.class, d -> { d.linked = true; d.energy.set(8_000_000); for (int i = 0; i < 4; i++) d.items.setStackInSlot(i, charged(SuitType.MK4, i)); d.display = true; }); s.idle(45);
        click(s, u.vector().centerOf(console).add(0, .6, 0), ItemStack.EMPTY); say(s, u.vector().centerOf(console).add(0, .6, 0), 70);
        morph(s, c, new Paint(0x7A1C2A, 0xC9CED8, 0xFFC23C, dev.exoarmors.client.NanoModel.demo(1))); say(s, up, 70);
        morph(s, c, new Paint(0x2F5D50, 0xE8DCC0, 0x54E8FF, dev.exoarmors.client.NanoModel.demo(2))); say(s, up, 70);
        s.effects().indicateSuccess(c); say(s, u.vector().centerOf(console).add(0, .6, 0), 70);
        s.markAsFinished();
    }
    private static void fab(SceneBuilder s, SceneBuildingUtil u) {
        s.title("fab", ""); s.configureBasePlate(0, 0, 9); s.scaleSceneView(.72f); s.showBasePlate(); s.idle(10);
        BlockPos b = u.grid().at(2, 1, 4), c = u.grid().at(6, 1, 4); Vec3 up = u.vector().centerOf(6, 3, 4);
        s.world().showSection(u.select().fromTo(5, 1, 3, 7, 4, 5), Direction.DOWN); s.idle(20); say(s, up, 80);
        s.world().showSection(u.select().fromTo(1, 1, 4, 2, 1, 4), Direction.DOWN); s.idle(8); for (int x = 3; x < 5; x++) { s.world().showSection(u.select().position(x, 1, 4), Direction.DOWN); s.idle(5); }
        say(s, u.vector().topOf(4, 1, 4), 80);
        sparks(s, u, b); s.world().modifyBlockEntity(c, FabBlockEntity.class, f -> { f.on = true; f.fill = .8f; }); sparks(s, u, u.grid().at(4, 1, 4)); s.idle(10); say(s, up, 80);
        click(s, u.vector().topOf(b), piece(SuitType.MK2, 1)); s.world().modifyBlockEntity(c, FabBlockEntity.class, f -> { f.job = piece(SuitType.MK2, 1); f.time = 160; f.done = 0; }); s.overlay().showText(90).text("").pointAt(up).placeNearTarget().attachKeyFrame();
        for (int i = 1; i <= 40; i++) { float q = i / 40f; s.world().modifyBlockEntity(c, FabBlockEntity.class, f -> f.done = q); s.idle(4); } s.world().modifyBlockEntity(c, FabBlockEntity.class, f -> { f.job = ItemStack.EMPTY; f.done = 0; }); s.effects().indicateSuccess(b); s.idle(25);
        click(s, up, new ItemStack(Reg.FAB_KIT.get())); s.world().modifyBlock(c, q -> q.setValue(FabBlock.TIER, 2), false); s.effects().indicateSuccess(c); say(s, up, 90);
        s.markAsFinished();
    }
    /** Abre ou fecha a porta das duas metades. */
    private static void door(SceneBuilder s, BlockPos r, boolean open) { for (int i = 0; i < 2; i++) s.world().modifyBlock(r.above(i), q -> q.setValue(ServerBlock.OPEN, open), false); }
    private static void server(SceneBuilder s, SceneBuildingUtil u) {
        s.title("server", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        BlockPos r = u.grid().at(1, 1, 3); Vec3 face = u.vector().blockSurface(r.above(), Direction.NORTH);
        s.world().showSection(u.select().fromTo(1, 1, 3, 1, 2, 3), Direction.DOWN); s.idle(10); s.world().showSection(u.select().fromTo(2, 1, 3, 5, 1, 3), Direction.DOWN); s.idle(12); sparks(s, u, u.grid().at(3, 1, 3)); s.world().modifyBlockEntity(r, ServerBlockEntity.class, b -> { b.on = true; b.nodes = 2; b.energy.set(400_000); }); say(s, face, 80);
        s.overlay().showControls(face, Pointing.DOWN, 40).rightClick().whileSneaking(); s.idle(15); door(s, r, true); s.idle(15); say(s, face, 70);
        click(s, face, ItemStack.EMPTY); s.world().modifyBlockEntity(r, ServerBlockEntity.class, b -> b.fns = 1); say(s, face, 90);
        click(s, face, new ItemStack(Reg.COMMUNICATOR.get())); s.effects().indicateSuccess(r.above()); say(s, face, 90);
        say(s, u.vector().topOf(5, 1, 3), 80);
        s.markAsFinished();
    }
    private static void booster(SceneBuilder s, SceneBuildingUtil u) {
        s.title("booster", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        BlockPos r = u.grid().at(1, 1, 3); Vec3 face = u.vector().blockSurface(r.above(), Direction.NORTH), top = u.vector().topOf(r.above());
        s.world().modifyBlockEntity(r, ServerBlockEntity.class, b -> { b.on = true; b.nodes = 2; b.fns = 1; b.energy.set(400_000); }); s.world().showSection(u.select().fromTo(1, 1, 3, 5, 2, 3), Direction.DOWN); s.idle(15); say(s, face, 70);
        click(s, face, new ItemStack(Reg.BOOSTER.get())); s.effects().indicateSuccess(r.above()); say(s, top, 80);
        click(s, face, new ItemStack(Reg.BOOSTER.get())); s.effects().indicateSuccess(r.above()); say(s, top, 80);
        click(s, face, new ItemStack(Reg.BOOSTER.get())); s.effects().indicateSuccess(r.above()); say(s, top, 80);
        sparks(s, u, u.grid().at(2, 1, 3)); say(s, u.vector().topOf(2, 1, 3), 100);
        s.markAsFinished();
    }
    private static void facade(SceneBuilder s, SceneBuildingUtil u) {
        s.title("facade", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f); s.showBasePlate(); s.idle(10);
        s.world().showSection(u.select().layersFrom(1), Direction.DOWN); s.idle(12); Vec3 mid = u.vector().topOf(3, 1, 3); say(s, mid, 60);
        s.overlay().showControls(mid, Pointing.DOWN, 60).withItem(new ItemStack(Items.BRICKS)); say(s, mid, 90);
        BlockState[] was = new BlockState[1]; s.world().modifyBlock(u.grid().at(3, 1, 3), q -> { was[0] = q; return q; }, false); ItemStack f = new ItemStack(Reg.FACADE.get()); f.set(Reg.COVER.get(), Blocks.BRICKS.defaultBlockState());
        for (int x = 2; x < 5; x++) { click(s, u.vector().topOf(x, 1, 3), f); s.world().setBlock(u.grid().at(x, 1, 3), Blocks.BRICKS.defaultBlockState(), true); } say(s, mid, 80);
        s.overlay().showControls(mid, Pointing.DOWN, 60).withItem(new ItemStack(Reg.WRENCH.get())); for (int x = 2; x < 5; x++) s.world().modifyBlock(u.grid().at(x, 1, 3), q -> was[0] == null ? q : was[0], false); say(s, mid, 80);
        for (int x = 2; x < 5; x++) s.world().setBlock(u.grid().at(x, 1, 3), Blocks.BRICKS.defaultBlockState(), false); s.idle(20);
        s.markAsFinished();
    }
    private static void network(SceneBuilder s, SceneBuildingUtil u) {
        s.title("network", ""); s.configureBasePlate(0, 0, 7); s.scaleSceneView(.85f);
        // Cabos de redes so desenham as ligacoes no mundo de verdade: aqui vale o miolo do cabo (ou uma corrente) com a linha da rede por cima.
        ResourceLocation rs = ResourceLocation.parse("refinedstorage:cable");
        BlockState wire = BuiltInRegistries.BLOCK.containsKey(rs) ? BuiltInRegistries.BLOCK.get(rs).defaultBlockState() : Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X);
        for (int x = 2; x < 5; x++) s.world().setBlock(u.grid().at(x, 1, 3), wire, false);
        s.showBasePlate(); s.idle(10);
        s.world().showSection(u.select().fromTo(0, 1, 3, 1, 1, 3), Direction.DOWN); s.world().showSection(u.select().fromTo(5, 1, 3, 5, 3, 3), Direction.DOWN); s.idle(10);
        for (int x = 2; x < 5; x++) { s.world().showSection(u.select().position(x, 1, 3), Direction.DOWN); s.idle(4); }
        s.overlay().showBigLine(PonderPalette.WHITE, u.vector().of(2, 1.5, 3.5), u.vector().of(5, 1.5, 3.5), 178); // antes dos acopladores
        say(s, u.vector().topOf(3, 1, 3), 80);
        for (int x : new int[]{2, 4}) { Vec3 at = u.vector().topOf(x, 1, 3); click(s, at, new ItemStack(Reg.COUPLER.get())); s.effects().indicateSuccess(u.grid().at(x, 1, 3)); s.idle(15); }
        s.overlay().showBigLine(PonderPalette.GREEN, u.vector().of(2, 1.5, 3.5), u.vector().of(5, 1.5, 3.5), 200); // rede ligada
        say(s, u.vector().topOf(2, 1, 3), 80);
        s.world().modifyBlockEntity(u.grid().at(5, 1, 3), RackBlockEntity.class, r -> { r.linked = true; r.energy.set(48_000); }); say(s, u.vector().centerOf(5, 2, 3), 70);
        s.markAsFinished();
    }
}

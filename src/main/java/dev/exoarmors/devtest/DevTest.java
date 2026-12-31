package dev.exoarmors.devtest;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Roteiro automatico: joga o mod e registra PASS/FAIL. So roda com -Pdevtest=1 e nao entra no jar. */
@EventBusSubscriber(modid = ExoArmors.ID, value = Dist.CLIENT)
public final class DevTest {
    static final String PART = System.getProperty("exoarmors.devtest", ""); private static final boolean ON = !PART.isEmpty();
    private static final TreeMap<Integer, Runnable> STEPS = new TreeMap<>();
    private static int t = -1, cursor; private static boolean creating;
    static final Minecraft mc = Minecraft.getInstance();
    static final BlockPos BENCH = new BlockPos(0, -60, 6), DOCK = new BlockPos(6, -60, 4);
    private static float hp; private static Zombie dummy;

    static void at(int gap, Runnable r) { cursor += gap; STEPS.put(cursor, r); }
    static void server(int gap, Consumer<ServerPlayer> c) { at(gap, () -> mc.getSingleplayerServer().execute(() -> { try { c.accept(sp()); } catch (Throwable e) { ExoArmors.LOG.error("[DEVTEST] FAIL excecao", e); } })); }
    static ServerPlayer sp() { return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0); }
    static void check(String n, boolean ok) { ExoArmors.LOG.info("[DEVTEST] {} {}", ok ? "PASS" : "FAIL", n); }
    static void shot(int gap, String n) { at(gap, () -> Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> {})); }
    static ItemStack full(SuitType s, ArmorItem.Type a) { ItemStack i = new ItemStack(Reg.SUITS.get(s).get(a).get()); i.set(Reg.ENERGY.get(), Reg.SUITS.get(s).get(a).get().capacity()); return i; }
    static void wear(LivingEntity e, SuitType s) { for (ArmorItem.Type a : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) e.setItemSlot(a.getSlot(), s == null ? ItemStack.EMPTY : full(s, a)); }
    static void look(ServerPlayer p, double x, double y, double z, float yaw, float pitch) { p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch); }
    static void set(ServerPlayer p, BlockPos b, String id) { p.serverLevel().setBlockAndUpdate(b, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState()); }
    static void side(Vec3 at, float yaw) { ArmorStand a = new ArmorStand(mc.level, at.x, at.y - 1.6, at.z); a.setYRot(yaw); a.yRotO = yaw; a.setYHeadRot(yaw); a.yHeadRotO = yaw; a.xo = a.xOld = a.getX(); a.yo = a.yOld = a.getY(); a.zo = a.zOld = a.getZ(); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.setCameraEntity(a); }
    private static void menu() { KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_V)); }
    static DockBlockEntity dock(ServerPlayer p, BlockPos b) { return (DockBlockEntity) p.server.overworld().getBlockEntity(b); }
    static RackBlockEntity rack(ServerPlayer p, BlockPos b) { return p.level().getBlockEntity(b) instanceof RackBlockEntity r ? r : null; }
    private static void cable(ServerPlayer p, BlockPos b) { p.level().setBlock(b, Reg.CABLE.get().defaultBlockState(), 3); p.level().neighborChanged(b, Blocks.AIR, b); }
    static void store(ServerPlayer p, BlockPos b, int bay, SuitType s) { int i = 0; for (ArmorItem.Type a : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) dock(p, b).items.setStackInSlot(bay * 4 + i++, full(s, a)); }
    static void store(ServerPlayer p, BlockPos b, SuitType s, int n) { int i = 0; for (ArmorItem.Type a : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) dock(p, b).items.setStackInSlot(i++, full(s, a)); }
    static BenchBlockEntity bench(ServerPlayer p) { return (BenchBlockEntity) p.serverLevel().getBlockEntity(BENCH); }

    static { BenchScreen.small = ON && !List.of("205", "206", "207", "210", "211", "212", "213").contains(PART); if (PART.equals("21")) DevNext.legacy(); else if (PART.equals("198")) DevGen.old(); else if (List.of("210", "211", "212", "213").contains(PART)) DevShow.run(); else all(); }
    private static void all() {
        if (PART.length() < 2 || PART.compareTo("60") < 0) at(1, () -> { ExoConfig.NEED_STATION.set(false); ExoConfig.JERVIS_SERVER.set(false); ExoConfig.MK4_SERVER.set(false); }); // provas de antes da 1.2
        server(60, p -> {
            var rm = p.server.getRecipeManager();
            check("montagens carregadas: " + rm.getAllRecipesFor(Reg.ASSEMBLY.get()).size(), rm.getAllRecipesFor(Reg.ASSEMBLY.get()).stream().filter(h -> h.id().getNamespace().equals("exoarmors")).count() == 80 + (ModList.get().isLoaded("ad_astra") ? 1 : 0) + (ModList.get().isLoaded("avaritia") ? 1 : 0));
            check("pesquisas", p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet().stream().filter(k -> k.getNamespace().equals("exoarmors")).count() == (ModList.get().isLoaded("avaritia") ? 29 : 28));
            for (String[] m : new String[][]{{"create", "create_plate"}, {"create", "create_servo"}, {"ae2", "ae2_circuit"}, {"ae2", "ae2_nano_link"}, {"refinedstorage", "rs_circuit"}, {"mekanism", "mek_circuit"}, {"mekanism", "mek_scale"}, {"mekanism", "mek_cell"}})
                check("receita " + m[1] + " (" + (ModList.get().isLoaded(m[0]) ? "mod presente" : "mod ausente") + ")", rm.byKey(ExoArmors.id("compat/" + m[1])).isPresent() == ModList.get().isLoaded(m[0]));
        });
        server(2, p -> {
            p.setGameMode(GameType.SURVIVAL); p.server.setDifficulty(Difficulty.NORMAL, true); p.serverLevel().setDayTime(5000);
            p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server); p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
            p.getAbilities().invulnerable = true; p.onUpdateAbilities();
            set(p, BENCH, "exoarmors:exo_bench"); set(p, DOCK, "exoarmors:suit_dock"); set(p, BENCH.west(), "minecraft:chest"); set(p, BENCH.east(2), "exoarmors:steam_generator");
            look(p, .5, -60, 3.5, 0, 25);
        });
        if (PART.equals("1")) {
        server(2, p -> {
            check("pesquisa bloqueada no inicio", !Research.feature(p, Research.MINING));
            bench(p).energy.set(200_000);
            var c = (ChestBlockEntity) p.serverLevel().getBlockEntity(BENCH.west());
            Object[][] items = {{Items.REDSTONE, 64}, {Items.COPPER_INGOT, 64}, {Items.IRON_INGOT, 64}, {Reg.REINFORCED_PLATE.get(), 64}, {Reg.PRESSURE_CORE.get(), 4}, {Reg.SERVO.get(), 16}, {Items.LEATHER, 32}, {Items.PISTON, 8}, {Reg.CIRCUIT.get(), 8}};
            for (int i = 0; i < items.length; i++) c.setItem(i, new ItemStack((Item) items[i][0], (int) items[i][1]));
            bench(p).research(p, ExoArmors.id("mk1_frame")); check("nao pula a arvore", !Research.unlocked(p, ExoArmors.id("mk1_frame")));
            bench(p).research(p, ExoArmors.id("foundations")); check("sem dados nao pesquisa", !Research.unlocked(p, ExoArmors.id("foundations")));
            Research.add(p, 0, 100, "kill"); Research.add(p, 0, 2, "ore");
            bench(p).research(p, ExoArmors.id("foundations")); check("pesquisa com itens do bau vizinho", Research.unlocked(p, ExoArmors.id("foundations")) && c.getItem(0).getCount() == 56);
            bench(p).research(p, ExoArmors.id("mk1_frame")); check("mk1 liberada", Research.unlocked(p, ExoArmors.id("mk1_frame")));
            bench(p).craft(p, ExoArmors.id("assembly/mk1_chestplate"), 1);
        });
        shot(12, "00_avisos");
        server(2, p -> p.openMenu(bench(p), BENCH));
        shot(40, "01_pesquisa"); at(1, () -> click(20, 152)); shot(6, "01b_ajuda"); at(1, () -> click(20, 152));
        at(2, () -> click(20, 45)); shot(20, "02_montagem"); at(2, () -> click(20, 63)); shot(15, "03_estoque");
        server(200, p -> { check("peitoral MK1 montado", bench(p).items.getStackInSlot(18).is(Reg.SUITS.get(SuitType.MK1).get(ArmorItem.Type.CHESTPLATE).get())); p.closeContainer(); });
        // vitrine
        server(5, p -> {
            for (SuitType s : SuitType.values()) { ArmorStand a = new ArmorStand(p.serverLevel(), -6.5 + s.index() * 2.4, -60, 12.5); a.setYRot(180); a.setNoGravity(true); wear(a, s); p.serverLevel().addFreshEntity(a); }
            look(p, -4.1, -60, 8.3, 0, 4);
        });
        at(1, () -> mc.options.fov().set(38)); shot(40, "04_vitrine"); at(1, () -> mc.options.fov().set(70));
        // MK1
        server(5, p -> { wear(p, SuitType.MK1); look(p, .5, -60, -8.5, 180, 0); });
        shot(20, "05_mk1_boot"); at(40, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)); shot(20, "06_mk1");
        server(2, p -> { dummy = new Zombie(p.level()); dummy.setPos(.5, -60, -12.5); dummy.setNoAi(true); dummy.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); p.serverLevel().addFreshEntity(dummy); hp = dummy.getHealth(); SuitServer.input(p, Net.Key.PRIMARY, true); });
        at(6, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)); shot(8, "07_mk1_vapor");
        server(2, p -> { SuitServer.input(p, Net.Key.PRIMARY, false); check("lanca-vapor causa dano", dummy.getHealth() < hp || !dummy.isAlive()); if (!dummy.isAlive()) check("telemetria MK1 por abate", Research.of(p).data[1] > 0); dummy.discard(); });
        // agachar + pular, com as teclas de verdade
        at(5, () -> { hp = (float) mc.player.getY(); mc.options.keyJump.setDown(true); }); at(3, () -> mc.options.keyJump.setDown(false));
        at(5, () -> check("pulo comum nao solta vapor: subiu " + (mc.player.getY() - hp), mc.player.getY() - hp < 1.5));
        at(25, () -> mc.options.keyShift.setDown(true)); at(6, () -> mc.options.keyJump.setDown(true)); at(3, () -> { mc.options.keyJump.setDown(false); mc.options.keyShift.setDown(false); });
        at(7, () -> check("agachar + pular solta o vapor: subiu " + (mc.player.getY() - hp), mc.player.getY() - hp > 3));
        server(1, p -> { for (ResourceLocation n : p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()) Research.of(p).unlocked.add(n); Net.syncData(p); SuitServer.input(p, Net.Key.NIGHT_VISION, true); check("MK1 sem visao noturna", !Suit.state(p).has(SuitState.NIGHT_VISION)); });
        at(50, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)); at(1, () -> menu()); shot(10, "07b_radial_mk1"); at(1, () -> mc.setScreen(null)); shot(6, "07c_hud_mk1");
        }
        if (PART.equals("2")) {
        // mineracao
        server(60, p -> {
            for (BlockPos b : BlockPos.betweenClosed(-3, -60, -14, 3, -56, -12)) p.serverLevel().setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
            var st = Blocks.IRON_ORE.defaultBlockState(); float base = p.getDigSpeed(st, new BlockPos(0, -58, -12));
            check("sem ferramenta nao colhe", !p.hasCorrectToolForDrops(st, p.level(), new BlockPos(0, -58, -12)));
            for (String n : new String[]{"mk1_piston", "mk1_overpressure", "ion_theory", "mk2_frame", "mk2_afterburner", "mk2_optics", "mk2_excavation"}) Research.of(p).unlocked.add(ExoArmors.id(n));
            Net.syncData(p); wear(p, SuitType.MK2); SuitServer.input(p, Net.Key.MINING, true);
            check("mineracao rapida " + base + " -> " + p.getDigSpeed(st, new BlockPos(0, -58, -12)), p.getDigSpeed(st, new BlockPos(0, -58, -12)) > base * 5);
            check("colhe sem ferramenta", p.hasCorrectToolForDrops(st, p.level(), new BlockPos(0, -58, -12)));
            SuitServer.input(p, Net.Key.MINING, true); look(p, .5, -60, -9.5, 180, 0);
        });
        server(10, p -> { p.gameMode.destroyBlock(new BlockPos(0, -58, -12)); int n = 0; for (BlockPos b : BlockPos.betweenClosed(-1, -59, -12, 1, -57, -12)) if (p.level().getBlockState(b).isAir()) n++; check("area 3x3 quebrou " + n, n == 9); check("nao atravessou a parede", !p.level().getBlockState(new BlockPos(0, -58, -13)).isAir()); });
        at(5, () -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // HUD com scanner numa maquina
        server(5, p -> { ((DockBlockEntity) p.serverLevel().getBlockEntity(DOCK)).energy.set(640_000); look(p, 6.5, -60, 0.5, 0, 22); for (int i = 0; i < 2; i++) { Zombie z = new Zombie(p.level()); z.setPos(3.5 + i * 5, -60, 9.5); z.setNoAi(true); z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); z.setPersistenceRequired(); p.serverLevel().addFreshEntity(z); } });
        shot(60, "08_hud_scanner");
        // voo
        server(5, p -> { for (BlockPos b : BlockPos.betweenClosed(-3, -60, -14, 3, -56, -12)) p.serverLevel().setBlockAndUpdate(b, Blocks.AIR.defaultBlockState()); look(p, .5, -56, -30.5, 180, 0); SuitServer.input(p, Net.Key.FLIGHT, true); });
        at(10, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)); at(1, () -> mc.options.fov().set(35)); shot(20, "09_mk2_pairando"); at(1, () -> mc.options.fov().set(70));
        server(1, p -> check("voando", p.getAbilities().flying && Suit.state(p).has(SuitState.FLIGHT)));
        at(5, () -> { hp = (float) mc.player.getZ(); mc.options.keySprint.setDown(true); mc.options.keyUp.setDown(true); }); shot(25, "10_mk2_impulso");
        at(15, () -> { check("impulso percorreu " + (int) (hp - mc.player.getZ()) + " blocos", hp - mc.player.getZ() > 20); mc.options.setCameraType(CameraType.FIRST_PERSON); }); shot(6, "11_mk2_cabine");
        at(2, () -> { mc.options.keySprint.setDown(false); mc.options.keyUp.setDown(false); });
        // decolagem do chao com pulo duplo, e pouso desligando o voo
        server(20, p -> { SuitServer.input(p, Net.Key.FLIGHT, true); check("voo desligado", !p.getAbilities().flying); look(p, .5, -60, -20.5, 0, 0); });
        at(25, () -> { hp = (float) mc.player.getY(); mc.options.keyJump.setDown(true); }); at(2, () -> mc.options.keyJump.setDown(false)); at(2, () -> mc.options.keyJump.setDown(true)); at(2, () -> mc.options.keyJump.setDown(false));
        at(25, () -> check("pulo duplo decola do chao: y +" + (mc.player.getY() - hp), mc.player.getAbilities().flying && Suit.state(mc.player).has(SuitState.FLIGHT) && mc.player.getY() - hp > .5));
        at(1, () -> mc.options.keyShift.setDown(true)); at(40, () -> { mc.options.keyShift.setDown(false); check("pousar desliga o voo", !Suit.state(mc.player).has(SuitState.FLIGHT)); });
        // pulso e feixe carregado, pelo menu radial e pela tecla de uso
        server(5, p -> {
            look(p, .5, -60, -20.5, 0, 0); dummy = new Zombie(p.level()); dummy.setPos(.5, -60, -12.5); dummy.setNoAi(true); dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); dummy.setHealth(200); dummy.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); p.serverLevel().addFreshEntity(dummy);
        });
        at(10, () -> dev.exoarmors.client.ClientEvents.USE.setDown(true)); shot(20, "12_mk2_pulso"); at(1, () -> side(new Vec3(5, -58.5, -17), 90)); shot(6, "12_mk2_pulso_lado"); at(1, () -> mc.setCameraEntity(mc.player)); at(1, () -> dev.exoarmors.client.ClientEvents.USE.setDown(false));
        server(12, p -> { check("pulso ionico causa dano " + dummy.getHealth(), dummy.getHealth() < 190); hp = dummy.getHealth();
            for (BlockPos b : BlockPos.betweenClosed(-3, -60, -10, 3, -55, -7)) p.serverLevel().setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
            p.serverLevel().setBlockAndUpdate(new BlockPos(1, -59, -8), Blocks.CHEST.defaultBlockState()); });
        at(5, () -> menu()); shot(12, "12b_radial_mk2");
        at(1, () -> { if (mc.screen instanceof RadialScreen q) { q.point(1); q.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_V, 0, 0); } else check("menu radial abriu", false); });
        shot(5, "12c_hud_selecionado"); at(1, () -> dev.exoarmors.client.ClientEvents.USE.setDown(true)); at(15, () -> dev.exoarmors.client.ClientEvents.USE.setDown(false));
        server(6, p -> check("soltar cedo cancela: vida " + hp + " -> " + dummy.getHealth() + ", bloco " + p.level().getBlockState(new BlockPos(0, -59, -9)).getBlock() + ", recarga " + p.getCooldowns().isOnCooldown(Reg.SUITS.get(SuitType.MK2).get(ArmorItem.Type.CHESTPLATE).get()) + ", fogo " + dummy.getRemainingFireTicks() + ", ultimo dano " + dummy.getLastDamageSource(), dummy.getHealth() == hp && p.level().getBlockState(new BlockPos(0, -59, -9)).is(Blocks.STONE) && !p.getCooldowns().isOnCooldown(Reg.SUITS.get(SuitType.MK2).get(ArmorItem.Type.CHESTPLATE).get())));
        at(5, () -> dev.exoarmors.client.ClientEvents.USE.setDown(true)); shot(25, "13_carga"); at(5, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)); shot(16, "13b_carga_fora"); at(1, () -> dev.exoarmors.client.ClientEvents.USE.setDown(false)); at(1, () -> side(new Vec3(8, -58, -15.5), 90)); shot(2, "13c_feixe"); shot(4, "13c_feixe2"); at(1, () -> { mc.setCameraEntity(mc.player); mc.options.setCameraType(CameraType.FIRST_PERSON); });
        server(5, p -> {
            int n = 0; for (BlockPos b : BlockPos.betweenClosed(-3, -60, -10, 3, -55, -7)) if (p.level().getBlockState(b).isAir()) n++;
            check("feixe causa dano " + dummy.getHealth(), dummy.getHealth() < hp - 40); check("feixe quebrou " + n + " blocos", n >= 12); check("feixe preservou o bau", p.level().getBlockState(new BlockPos(1, -59, -8)).is(Blocks.CHEST));
            check("feixe em recarga", p.getCooldowns().isOnCooldown(Reg.SUITS.get(SuitType.MK2).get(ArmorItem.Type.CHESTPLATE).get()));
        });
        shot(10, "13d_tunel");
        at(5, () -> mc.setScreen(new HudScreen())); shot(10, "20_editor_hud"); at(2, () -> mc.setScreen(null));
        }
        if (PART.equals("4")) {
        BlockPos D2 = new BlockPos(-8, -60, 2);
        server(20, p -> {
            for (ResourceLocation n : p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()) Research.of(p).unlocked.add(n); Net.syncData(p);
            int n = 0; for (BlockPos b : BlockPos.betweenClosed(DOCK.offset(-1, 0, -1), DOCK.offset(1, 0, 1))) if (p.level().getBlockState(b).is(Reg.DOCK_PART.get())) n++;
            check("doca completa o 3x3: " + n + " bordas", n == 8);
            check("borda repassa energia", p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, DOCK.offset(1, 0, 1), Direction.DOWN) == dock(p, DOCK).energy);
            dock(p, DOCK).energy.set(640_000); dock(p, DOCK).display = true; DockBlock.link(p, DOCK, false);
            // colocar de verdade, com o item
            look(p, D2.getX() + .5, -60, D2.getZ() - 2.5, 0, 40); ItemStack it = new ItemStack(Reg.DOCK.get()); p.setItemInHand(InteractionHand.MAIN_HAND, it);
            p.gameMode.useItemOn(p, p.level(), it, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(D2.below()).add(0, .5, 0), Direction.UP, D2.below(), false));
            check("doca colocada e vinculada", p.level().getBlockState(D2).is(Reg.DOCK.get()) && Research.of(p).docks.size() == 2);
            // espaco ocupado
            it = new ItemStack(Reg.DOCK.get()); p.setItemInHand(InteractionHand.MAIN_HAND, it); BlockPos bad = D2.offset(2, 0, 0);
            p.gameMode.useItemOn(p, p.level(), it, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(bad.below()).add(0, .5, 0), Direction.UP, bad.below(), false));
            check("recusa area ocupada", !p.level().getBlockState(bad).is(Reg.DOCK.get()) && it.getCount() == 1); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // MK2 so pela doca
            ItemStack c = full(SuitType.MK2, ArmorItem.Type.CHESTPLATE); p.setItemInHand(InteractionHand.MAIN_HAND, c); c.use(p.level(), p, InteractionHand.MAIN_HAND);
            check("MK2 nao veste com a mao", p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !p.inventoryMenu.getSlot(6).mayPlace(c)); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            dock(p, D2).energy.set(500_000); store(p, DOCK, SuitType.MK2, 4); look(p, 6.5, -60, -.5, 0, 18);
        });
        shot(8, "14_piso_abre"); shot(12, "14b_sobe"); shot(40, "14c_exibicao"); at(1, () -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        server(1, p -> { dock(p, DOCK).start(p); check("exige subir na plataforma", dock(p, DOCK).mode == 0); look(p, 6.5, -59.6, 4.5, 180, 0); });
        server(30, p -> { dock(p, DOCK).start(p); check("sequencia iniciada", dock(p, DOCK).mode == DockBlockEntity.DRESS); });
        for (int i = 0; i < 7; i++) shot(i == 0 ? 12 : 18, "15_veste_" + i);
        server(6, p -> check("preso na doca durante a montagem", Suit.state(p).has(SuitState.DOCKED)));
        server(30, p -> { check("MK2 vestida pela doca", Suit.full(p) && Suit.core(p) == SuitType.MK2 && !Suit.state(p).has(SuitState.DOCKED)); check("camera restaurada", mc.options.getCameraType() == CameraType.FIRST_PERSON);
        });
        server(2, p -> { float a = (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK)); check("soco com a MK2 = " + a, a >= 10); });
        server(3, p -> { double a = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE); check("com item na mao o bonus e menor = " + a, a == 5.5); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); });
        server(2, p -> dock(p, DOCK).start(p)); for (int i = 0; i < 16; i++) shot(i == 0 ? 22 : 9, "17_retira_" + (char) ('a' + i)); server(30, p -> { check("MK2 guardada na doca", Suit.core(p) == null && dock(p, DOCK).pieces(0) == 4); look(p, 6.5, -60, -.5, 0, 18); });
        // pintura pelos bracos
        server(60, p -> { dock(p, DOCK).paint(p, new Paint(0x2F5D50, 0xE8DCC0, 0xFFC23C)); check("pintura iniciada", dock(p, DOCK).mode == DockBlockEntity.PAINT); });
        shot(62, "16_pintando"); shot(12, "16b_pintando"); shot(32, "16c_pintada");
        server(16, p -> check("pintura aplicada na doca", Paint.of(dock(p, DOCK).cur(1)).light() == 0xFFC23C && dock(p, DOCK).mode == 0));
        // tela, bau e vagas
        server(2, p -> { store(p, DOCK, 1, SuitType.MK3); dock(p, DOCK).energy.set(640_000); ItemStack m = new ItemStack(Reg.BAY.get(), 5); p.setItemInHand(InteractionHand.MAIN_HAND, m); for (int i = 0; i < 5; i++) p.gameMode.useItemOn(p, p.level(), m, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(DOCK.north()), Direction.UP, DOCK.north(), false)); check("vagas: " + dock(p, DOCK).bays + ", modulos restantes " + m.getCount(), dock(p, DOCK).bays == 10 && m.getCount() == 1); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); store(p, DOCK, 4, SuitType.MK1); dock(p, DOCK).openScreen(p); });
        shot(12, "16d_tela"); at(1, () -> { if (mc.screen instanceof DockScreen q) q.tab(1); else check("tela da doca abriu", false); }); shot(6, "16e_tela_pintura"); at(1, () -> { if (mc.screen instanceof DockScreen q) q.tab(0); });
        server(2, p -> { SuitServer.dock(p, dock(p, DOCK), new Net.DockAction(Net.DockAction.SELECT, 1)); SuitServer.dock(p, dock(p, DOCK), new Net.DockAction(Net.DockAction.PACK, 0)); p.closeContainer(); check("bau subindo", dock(p, DOCK).mode == DockBlockEntity.PACK && dock(p, DOCK).selected == 1); });
        shot(44, "16f_bau_sobe"); shot(30, "16g_bau");
        server(2, p -> { var st = p.level().getBlockState(DOCK); check("bau erguido e inquebravel", dock(p, DOCK).crate && st.getValue(DockBlock.CRATE) && st.getDestroyProgress(p, p.level(), DOCK) == 0 && p.level().getBlockState(DOCK.north()).getDestroyProgress(p, p.level(), DOCK.north()) == 0);
            p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(DOCK).add(0, .5, 0), Direction.UP, DOCK, false)); check("menu do bau", p.containerMenu instanceof CrateMenu); for (int i = 0; i < 4; i++) p.containerMenu.quickMoveStack(p, i); });
        shot(4, "16h_bau_menu");
        server(4, p -> { p.closeContainer(); int n = 0; for (ItemStack q : p.getInventory().items) if (Suit.type(q) == SuitType.MK3) n++; check("pecas empacotadas no inventario: " + n + ", bau recolhido", n == 4 && !dock(p, DOCK).crate && !p.level().getBlockState(DOCK).getValue(DockBlock.CRATE)); dock(p, DOCK).deposit(p); check("guardar do inventario", dock(p, DOCK).pieces(1) == 4); });
        // sem energia nada funciona
        server(4, p -> { dock(p, DOCK).energy.set(0); dock(p, DOCK).pack(p); check("doca sem energia recusa", dock(p, DOCK).mode == 0); dock(p, DOCK).energy.set(640_000); for (int b = 0; b < 10; b++) for (int i = 0; i < 4; i++) dock(p, DOCK).items.setStackInSlot(b * 4 + i, ItemStack.EMPTY); dock(p, DOCK).select(0); });
        // roda de armaduras: duas docas com MK3
        server(5, p -> { store(p, DOCK, SuitType.MK3, 4); store(p, D2, SuitType.MK3, 4); for (int i = 0; i < 4; i++) { ItemStack q = dock(p, D2).items.getStackInSlot(i).copy(); q.set(Reg.PAINT.get(), new Paint(0x8C3A66, 0xE8DCC0, 0x5AFFA0)); dock(p, D2).items.setStackInSlot(i, q); } look(p, 0.5, -60, -6.5, 0, 0); });
        at(20, () -> dev.exoarmors.client.ClientEvents.CALL.setDown(true)); at(0 + 1, () -> KeyMapping.click(dev.exoarmors.client.ClientEvents.CALL.getKey())); shot(20, "18_roda");
        at(1, () -> { if (mc.screen instanceof RadialScreen q) q.point(1); else check("roda abriu", false); }); shot(5, "18b_roda_alvo");
        at(1, () -> { if (mc.screen instanceof RadialScreen q) q.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_H, 0, 0); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(45); });
        for (int i = 0; i < 9; i++) shot(i == 0 ? 14 : 7, "19_chegada_" + i);
        server(40, p -> { check("uma das duas armaduras chegou completa", Suit.full(p) && Suit.core(p) == SuitType.MK3); check("so uma doca esvaziou", dock(p, DOCK).items.getStackInSlot(1).isEmpty() != dock(p, D2).items.getStackInSlot(1).isEmpty()); });
        shot(5, "20_mk3");
        // escudo
        server(2, p -> { look(p, .5, -60, -20.5, 0, 0); dummy = new Zombie(p.level()); dummy.setPos(.5, -60, -12.5); dummy.setNoAi(true); dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); dummy.setHealth(200); dummy.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); p.serverLevel().addFreshEntity(dummy); });
        server(20, p -> SuitServer.input(p, Net.Key.SHIELD, true)); shot(9, "21_escudo_sobe"); shot(20, "21b_escudo");
        server(2, p -> { p.getAbilities().invulnerable = false; float h = p.getHealth(); p.hurt(p.damageSources().mobAttack(dummy), 8); check("escudo bloqueia", p.getHealth() == h); }); shot(5, "21c_impacto"); shot(5, "21d_impacto");
        at(1, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)); shot(6, "21e_escudo_dentro");
        server(2, p -> { SuitServer.input(p, Net.Key.SHIELD, true); p.invulnerableTime = 0; float h = p.getHealth(); p.hurt(p.damageSources().generic(), 8); check("reducao de dano " + (h - p.getHealth()), h - p.getHealth() < 4 && h > p.getHealth()); });
        at(2, () -> menu()); shot(12, "22_radial_mk3"); at(1, () -> { mc.setScreen(null); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.options.fov().set(70); });
        server(5, p -> SuitServer.input(p, Net.Key.PRIMARY, true)); shot(12, "23_plasma"); at(1, () -> side(new Vec3(5, -58.5, -17), 90)); shot(6, "23b_plasma_lado"); at(1, () -> mc.setCameraEntity(mc.player)); server(1, p -> { SuitServer.input(p, Net.Key.PRIMARY, false); check("plasma causa dano " + dummy.getHealth(), dummy.getHealth() < 195); dummy.setHealth(200); SuitServer.input(p, Net.Key.SECONDARY, true); }); shot(14, "24_zangoes");
        server(40, p -> { check("zangoes causam dano " + dummy.getHealth(), dummy.getHealth() < 175); SuitServer.input(p, Net.Key.CALL, true); });
        server(90, p -> check("armadura voltou para uma doca", Suit.core(p) == null && !dock(p, DOCK).items.getStackInSlot(1).isEmpty() && !dock(p, D2).items.getStackInSlot(1).isEmpty()));
        // desvincular, quebrar pela borda, outra dimensao
        server(5, p -> {
            DockBlock.link(p, D2, true); check("desvincular", Research.of(p).docks.size() == 1);
            dock(p, D2).items.setStackInSlot(0, ItemStack.EMPTY); look(p, -8, -60, -1, 0, 0); p.gameMode.destroyBlock(D2.offset(1, 0, 0));
            int n = 0; for (BlockPos b : BlockPos.betweenClosed(D2.offset(-1, 0, -1), D2.offset(1, 0, 1))) if (!p.level().getBlockState(b).isAir()) n++;
            var drops = p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(D2).inflate(4)); 
            check("quebrar a borda remove tudo: sobraram " + n + ", itens " + drops.stream().map(q -> q.getItem().toString()).toList(), n == 0 && drops.stream().filter(q -> q.getItem().is(Reg.DOCK.get().asItem())).count() == 1 && drops.stream().filter(q -> Suit.type(q.getItem()) == SuitType.MK3).count() == 3);
            ResourceKey_.nether(p);
        });
        at(1, () -> ExoConfig.CALL_SURFACE.set(false)); server(60, p -> SuitServer.input(p, Net.Key.CALL, true)); server(140, p -> check("chamada entre dimensoes, com a regra da superficie desligada", Suit.full(p)));
        }
        if (PART.equals("5")) {
        BlockPos RACK = new BlockPos(-5, -60, 6);
        server(20, p -> {
            for (ResourceLocation n : p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()) if (!n.getPath().equals("ion_theory")) Research.of(p).unlocked.add(n); Net.syncData(p);
            { // doca gravada pela versao 0.2.0: 4 slots, sem vagas nem modo exibicao
                var h = new net.neoforged.neoforge.items.ItemStackHandler(4); h.setStackInSlot(1, full(SuitType.MK3, ArmorItem.Type.CHESTPLATE)); var tag = new net.minecraft.nbt.CompoundTag(); tag.putInt("energy", 777); tag.put("items", h.serializeNBT(p.registryAccess()));
                dock(p, DOCK).loadCustomOnly(tag, p.registryAccess()); check("doca da 0.2.0 carrega", dock(p, DOCK).items.getSlots() == 40 && Suit.type(dock(p, DOCK).get(0, 1)) == SuitType.MK3 && dock(p, DOCK).bays == 2 && dock(p, DOCK).display && dock(p, DOCK).energy.getEnergyStored() == 777);
                dock(p, DOCK).items.setStackInSlot(1, ItemStack.EMPTY); dock(p, DOCK).energy.set(0);
            }
            check("doca longe da bancada nao tem ligacao", !dock(p, DOCK).linked); bench(p).energy.set(200_000);
            look(p, -4.5, -60, 2.5, 0, 0); ItemStack it = new ItemStack(Reg.RACK.get()); p.setItemInHand(InteractionHand.MAIN_HAND, it);
            p.gameMode.useItemOn(p, p.level(), it, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(RACK.below()).add(0, .5, 0), Direction.UP, RACK.below(), false)); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check("doca MK1 colocada, 3 blocos", rack(p, RACK) != null && p.level().getBlockState(RACK.above(2)).is(Reg.RACK.get()));
            rack(p, RACK).use(p); check("doca MK1 vazia nao abre", rack(p, RACK).mode == 0);
            int i = 0; for (ArmorItem.Type a : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) { ItemStack s = full(SuitType.MK1, a); s.set(Reg.ENERGY.get(), 40_000); rack(p, RACK).items.setStackInSlot(i++, s); }
            rack(p, RACK).use(p); check("sem energia nao abre", rack(p, RACK).mode == 0);
            // cabo: do gerador/bancada ate a doca MK1 e ate a doca MK2
            for (BlockPos b : BlockPos.betweenClosed(-4, -60, 7, 0, -60, 7)) cable(p, b); cable(p, new BlockPos(-4, -60, 6));
            for (BlockPos b : BlockPos.betweenClosed(1, -60, 7, 6, -60, 7)) cable(p, b); cable(p, new BlockPos(6, -60, 6));
            look(p, -4.5, -60, 2.2, 0, 0);
        });
        server(45, p -> { check("cabo liga a bancada as docas", dock(p, DOCK).linked && rack(p, RACK).linked); check("energia passou da bancada: doca " + dock(p, DOCK).energy.getEnergyStored() + ", suporte " + rack(p, RACK).energy.getEnergyStored(), dock(p, DOCK).energy.getEnergyStored() > 10_000 && rack(p, RACK).energy.getEnergyStored() > 1000);
            var c = p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, new BlockPos(3, -60, 7), Direction.UP); int before = bench(p).energy.getEnergyStored(); check("cabo aceita FE", c != null && c.receiveEnergy(1000, false) == 1000 && bench(p).energy.getEnergyStored() >= before - 4000); });
        at(1, () -> { for (var t : List.of(Reg.RACK_BE.get(), Reg.DOCK_BE.get())) { var c = mc.getBlockEntityRenderDispatcher().getRenderer(t.create(BlockPos.ZERO, t == Reg.RACK_BE.get() ? Reg.RACK.get().defaultBlockState() : Reg.DOCK.get().defaultBlockState())).getClass(); check(c.getSimpleName() + " e publico (mods de desempenho leem a caixa por reflexao)", java.lang.reflect.Modifier.isPublic(c.getModifiers())); } });
        shot(5, "40_doca_mk1"); at(1, () -> mc.options.fov().set(45)); shot(5, "40b_painel"); at(1, () -> mc.options.fov().set(70));
        server(2, p -> { look(p, -4.5, -60, 3.5, 0, 0); rack(p, RACK).use(p); check("armadura abrindo", rack(p, RACK).mode == RackBlockEntity.OPENED); });
        server(30, p -> look(p, -4.5, -59.875, 6.4, 0, 0)); for (int k = 0; k < 4; k++) shot(k == 0 ? 8 : 9, "41_entra_" + k);
        server(25, p -> { check("MK1 vestida pela doca", Suit.full(p) && Suit.core(p) == SuitType.MK1 && rack(p, RACK).mode == 0 && !Suit.state(p).has(SuitState.DOCKED)); check("vestiu em cima da base: " + p.position(), rack(p, RACK).over(p)); check("soco com a MK1 = " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == 7); });
        server(5, p -> rack(p, RACK).use(p)); for (int k = 0; k < 9; k++) shot(k == 0 ? 10 : 10, "42_sai_" + k);
        server(25, p -> { check("MK1 devolvida a doca", Suit.core(p) == null && !rack(p, RACK).items.getStackInSlot(1).isEmpty() && rack(p, RACK).mode == 0); check("doca MK1 recarrega", ExoArmorItem.energy(rack(p, RACK).items.getStackInSlot(1)) > 30_000);
            ItemStack k = new ItemStack(Reg.KIT.get()); p.setItemInHand(InteractionHand.MAIN_HAND, k); var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(RACK), Direction.NORTH, RACK, false);
            p.gameMode.useItemOn(p, p.level(), k, InteractionHand.MAIN_HAND, hit); check("kit exige Teoria Ionica", rack(p, RACK) != null);
            Research.of(p).unlocked.add(ExoArmors.id("ion_theory")); p.level().removeBlock(new BlockPos(-4, -60, 7), false); p.level().removeBlock(new BlockPos(-4, -60, 6), false);
            p.gameMode.useItemOn(p, p.level(), k, InteractionHand.MAIN_HAND, hit); check("kit converte em doca MK2", rack(p, RACK) == null && dock(p, RACK) != null && dock(p, RACK).pieces(0) == 4 && k.isEmpty() && p.level().getBlockState(RACK.above(2)).isAir()); });
        shot(70, "43_convertida"); server(1, p -> check("doca convertida segue ligada pelo cabo", dock(p, RACK).linked));
        server(2, p -> { set(p, new BlockPos(4, -60, 9), "exoarmors:steam_generator"); look(p, 4.5, -60, 7.6, 0, 50); }); shot(12, "44_gerador"); server(1, p -> look(p, 7.4, -60, 1.6, 20, 35)); shot(12, "45_doca_borda"); server(1, p -> look(p, 2.5, -60, 9.5, 150, 40)); shot(12, "46_cabo");
        }
        if (PART.equals("6")) {
        // docas com a base no topo de uma secao de 16 blocos: olhando para cima a secao da base sai da tela
        server(2, p -> {
            BlockPos hi = new BlockPos(20, -49, 20); for (BlockPos b : BlockPos.betweenClosed(16, -50, 14, 32, -50, 24)) p.level().setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
            p.level().setBlockAndUpdate(hi, Reg.RACK.get().defaultBlockState()); for (int i = 1; i < 3; i++) p.level().setBlockAndUpdate(hi.above(i), Reg.RACK.get().defaultBlockState().setValue(RackBlock.PART, i));
            int i = 0; for (ArmorItem.Type a : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) rack(p, hi).items.setStackInSlot(i++, full(SuitType.MK1, a)); rack(p, hi).energy.set(50_000);
            p.getAbilities().flying = false; look(p, 20.5, -49, 18.2, 0, 0);
        });
        at(1, () -> mc.options.hideGui = true); shot(40, "47_reto");
        for (int a : new int[]{20, 32, 44}) { server(1, p -> look(p, 20.5, -49, 17.6, 0, -a)); shot(12, "47_cima" + a); }
        server(1, p -> { BlockPos d = new BlockPos(28, -49, 20); p.level().setBlockAndUpdate(d, Reg.DOCK.get().defaultBlockState()); p.level().setBlockAndUpdate(new BlockPos(20, -46, 16), Blocks.AIR.defaultBlockState()); store(p, d, SuitType.MK2, 4); dock(p, d).energy.set(500_000); dock(p, d).display = true; look(p, 28.5, -49, 17.2, 0, 0); });
        shot(90, "49_mk2_reto"); for (int a : new int[]{20, 32}) { server(1, p -> look(p, 28.5, -49, 17.2, 0, -a)); shot(12, "49_mk2_cima" + a); }
        // costas da MK1 parada e andando
        server(1, p -> { for (EquipmentSlot e : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) p.setItemSlot(e, full(SuitType.MK1, ((ArmorItem) Reg.SUITS.get(SuitType.MK1).get(e == EquipmentSlot.HEAD ? ArmorItem.Type.HELMET : e == EquipmentSlot.CHEST ? ArmorItem.Type.CHESTPLATE : e == EquipmentSlot.LEGS ? ArmorItem.Type.LEGGINGS : ArmorItem.Type.BOOTS).get()).getType())); look(p, 24.5, -49, 23, 180, 8); });
        at(70, () -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.options.fov().set(40); }); shot(6, "48_mk1_costas"); at(1, () -> mc.options.keyUp.setDown(true)); shot(7, "48b_mk1_andando"); shot(3, "48c_mk1_andando"); at(1, () -> { mc.options.keyUp.setDown(false); mc.options.fov().set(70); mc.options.setCameraType(CameraType.FIRST_PERSON); });
        }
        if (PART.equals("3")) {
        at(1, () -> mc.setScreen(null));
        server(1, p -> { wear(p, SuitType.MK2); Research.of(p).unlocked.add(ExoArmors.id("mk2_optics")); Net.syncData(p); });
        server(5, p -> {
            var g = (GeneratorBlockEntity) p.serverLevel().getBlockEntity(BENCH.east(2)); g.items.setStackInSlot(0, new ItemStack(Items.COAL, 8)); bench(p).energy.set(0); set(p, BENCH.east(), "exoarmors:steam_generator"); ((GeneratorBlockEntity) p.serverLevel().getBlockEntity(BENCH.east())).items.setStackInSlot(0, new ItemStack(Items.COAL, 8));
            var e = full(SuitType.MK2, ArmorItem.Type.HELMET); e.set(Reg.ENERGY.get(), 0); check("item aceita FE", e.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(1000, false) == 1000 && ExoArmorItem.energy(e) == 1000);
            check("bancada expoe itens e FE", p.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, BENCH, Direction.UP) != null && p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, BENCH, Direction.UP) != null);
            DevCompat.build(p, BENCH);
        });
        server(100, p -> { check("gerador alimentou a bancada: " + bench(p).energy.getEnergyStored(), bench(p).energy.getEnergyStored() > 1000); DevCompat.fill(p, BENCH); });
        server(20, p -> DevCompat.verify(p, BENCH, bench(p), DevTest::check)); shot(40, "30_redes");
        BiConsumer<String, Boolean> ck = DevTest::check;
        server(2, p -> { DevCompat.cables(p); dock(p, DOCK).energy.set(0); bench(p).energy.set(200_000); });
        server(60, p -> { check("cabo do Refined sem acoplador nao liga", !dock(p, DOCK).linked); DevCompat.couple(p, DevCompat.RS, ck); });
        server(50, p -> { check("Refined Storage liga bancada e doca, energia " + dock(p, DOCK).energy.getEnergyStored(), dock(p, DOCK).linked && dock(p, DOCK).energy.getEnergyStored() > 10_000); look(p, 5.5, -60, 1, 0, 35); }); shot(20, "31_acoplador_rs");
        server(2, p -> p.level().removeBlock(DevCompat.RS[1], false));
        server(60, p -> { check("quebrar o cabo devolve o acoplador e desliga", !dock(p, DOCK).linked && (p.getInventory().countItem(Reg.COUPLER.get()) > 0 || p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(DevCompat.RS[1]).inflate(5)).stream().anyMatch(q -> q.getItem().is(Reg.COUPLER.get())))); DevCompat.aeCables(p); });
        server(60, p -> { check("cabo do AE2 sem acoplador nao liga", !dock(p, DOCK).linked); dock(p, DOCK).energy.set(0); bench(p).energy.set(200_000); DevCompat.couple(p, DevCompat.AE, ck); });
        server(50, p -> check("AE2 liga bancada e doca, energia " + dock(p, DOCK).energy.getEnergyStored(), dock(p, DOCK).linked && dock(p, DOCK).energy.getEnergyStored() > 10_000)); shot(10, "32_acoplador_ae2");
        }
        if (PART.equals("7")) DevNew.features();
        if (PART.equals("10")) DevNew.combat();
        if (PART.equals("12")) DevMore.docks();
        if (PART.equals("15")) DevMore.couplers();
        if (PART.equals("13")) DevMore.landing();
        if (PART.equals("25")) DevNano.suit();
        if (PART.equals("26")) DevNano.docks();
        if (PART.equals("27")) DevNano.jervis();
        if (PART.equals("30")) DevNano.screens();
        if (PART.equals("31")) DevNano.beta();
        if (PART.equals("32")) DevNano.aide();
        if (PART.equals("33")) DevNano.maps();
        if (PART.equals("36")) DevNano.reactorOpen();
        if (PART.equals("71")) DevBeta.flight(); if (PART.equals("72")) DevBeta.walk(); if (PART.equals("73")) DevBeta.base(); if (PART.equals("89")) DevBeta.flow(); if (PART.equals("79")) DevBeta.cables(); if (PART.equals("85") || PART.equals("86") || PART.equals("87") || PART.equals("88")) DevBeta.glass(); if (PART.equals("80") || PART.equals("81") || PART.equals("84")) DevBeta.same(); if (PART.equals("78")) DevBeta.jade(); if (PART.equals("76") || PART.equals("77")) DevBeta.power();
        if (PART.equals("45")) DevFour.sounds(); if (PART.equals("46")) DevFour.drones(); if (PART.equals("47")) DevFour.screens(); if (PART.equals("48")) DevFour.fusion(); if (PART.equals("50")) DevFour.shaders(); if (PART.equals("51")) DevFour.last(); if (PART.equals("52")) DevFive.guns(false); if (PART.equals("55")) DevFive.guns(true); if (PART.equals("53")) DevFive.pipes(); if (PART.equals("54")) DevFive.nets(); if (PART.equals("56")) DevThree.undocked(); if (PART.equals("60")) DevSix.facade(); if (PART.equals("61")) DevSix.rackServer(); if (PART.equals("62")) DevSix.station(); if (PART.equals("63")) DevSix.misc(); if (PART.equals("64")) DevSix.jetpack(); if (PART.equals("65")) DevSix.core(); if (PART.equals("66")) DevSix.blocks(); if (PART.equals("70")) DevPerf.run(); if (PART.equals("82") || PART.equals("83")) DevPerf.versus(); if (PART.equals("180") || PART.equals("181")) DevPerf.fresh(); if (PART.equals("182") || PART.equals("183")) DevPerf.lamps(); if (PART.equals("67")) DevSix.flight(); if (PART.equals("68")) DevSix.punches();
        if (PART.equals("40")) DevThree.docks();
        if (PART.equals("41")) DevThree.power();
        if (PART.equals("42")) DevThree.body();
        if (PART.equals("43")) DevThree.pilot();
        if (PART.equals("44")) DevThree.battery();
        if (PART.equals("28") || PART.equals("29")) DevNano.compat(PART.equals("28"));
        if (PART.equals("16")) DevNext.base();
        if (PART.equals("17")) DevNext.swarm();
        if (PART.equals("22")) DevAddon.run();
        if (PART.equals("23") || PART.equals("24")) DevAuto.run(PART.equals("23"));
        if (List.of("16", "18", "19", "20").contains(PART) || PART.equals("3")) DevNext.recipes();
        if (PART.equals("14")) DevMore.teams();
        if (PART.equals("8")) DevNew.space();
        if (PART.equals("9")) DevNew.ponder(0, 3);
        if (PART.equals("11")) DevNew.ponder(3, 6);
        if (PART.equals("74")) DevNew.ponder(8, 10); if (PART.equals("75")) DevNew.ponder(10, 12);
        if (PART.equals("34")) DevNew.ponder(6, 7);
        if (PART.equals("35")) DevNew.ponder(7, 8);
        if (PART.equals("90")) DevCase.scene(); if (PART.equals("94")) DevCase.docks(); if (PART.equals("96")) DevCase.reach(); if (PART.equals("105")) DevCase.recipes(); if (PART.equals("103") || PART.equals("104")) DevCase.stands(); if (PART.equals("102")) DevCase.size(); if (PART.equals("101")) DevCase.route(); if (PART.equals("100")) DevCase.hollow(); if (PART.equals("99")) DevCase.under(); if (PART.equals("98")) DevCase.screens(); if (PART.equals("97") || PART.equals("92")) DevCase.eyes(); if (PART.equals("91") || PART.equals("95")) { DevCase.recipe(); DevCase.rules(PART.equals("91")); } if (PART.equals("93")) DevNew.ponder(12, 13);
        if (PART.equals("190")) DevCable.weight(); if (PART.equals("191")) DevCable.rules(); if (PART.equals("192")) DevCable.mekanism(); if (PART.equals("193")) DevGen.shots(); if (PART.equals("194")) DevGen.rules(); if (PART.equals("195") || PART.equals("197")) DevGen.looks(); if (PART.equals("196")) DevGen.tiers(); if (PART.equals("199")) DevGen.cables(); if (PART.equals("202")) DevPerf.fab(); if (PART.equals("205")) DevVar.screens(); if (PART.equals("206")) DevVar.recipes(); if (PART.equals("207")) DevVar.storage(); if (PART.equals("208")) DevGen.fronts(); if (PART.equals("203") || PART.equals("204")) DevSeam.run(); if (PART.equals("200") || PART.equals("201")) DevGen.gallery();
        if (PART.equals("170") || PART.equals("177")) DevSpecial.mole(); if (PART.equals("176")) DevSpecial.zip(); if (PART.equals("171") || PART.equals("174")) DevSpecial.deep(); if (PART.equals("178") || PART.equals("179")) DevSpecial.deep2(); if (PART.equals("172") || PART.equals("175")) DevSpecial.hive(); if (PART.equals("173")) DevSpecial.looks();
        if (PART.equals("160")) DevField.run(); if (PART.equals("161")) DevField.metals();
        if (PART.equals("110")) DevPack.balance(); if (PART.equals("140")) DevPack.pack(); if (PART.equals("141")) DevPack.file(); if (List.of("150", "151", "152", "153").contains(PART)) DevLang.screens(); if (PART.equals("111")) DevPack.screens(); if (PART.equals("120")) DevShip.explore(); if (PART.equals("121") || PART.equals("123")) DevShip.aboard(PART.equals("123")); if (PART.equals("125")) DevShip.tremor(); if (PART.equals("126")) DevShip.scenes(); if (PART.equals("129")) DevShip.assembler(); if (PART.equals("130")) DevShip.carried(); if (PART.equals("131")) DevShip.reopen(); if (PART.equals("132") || PART.equals("133")) DevShip.shade(); if (PART.equals("127") || PART.equals("128")) DevShip.steer(PART.equals("128")); if (PART.equals("122") || PART.equals("124")) DevShip.moving(PART.equals("124")); if (List.of("116", "117", "118").contains(PART)) DevPack.combat(); if (List.of("112", "113", "114", "115").contains(PART)) DevNext.recipes(); if (PART.equals("114") || PART.equals("115")) DevPack.emi();
        at(20, () -> { ExoArmors.LOG.info("[DEVTEST] FIM"); mc.stop(); });
    }
    private static final class ResourceKey_ { static void nether(ServerPlayer p) { ServerLevel n = p.server.getLevel(Level.NETHER); for (BlockPos b : BlockPos.betweenClosed(-3, 99, -3, 3, 99, 3)) n.setBlockAndUpdate(b, Blocks.STONE.defaultBlockState()); for (BlockPos b : BlockPos.betweenClosed(-3, 100, -3, 3, 104, 3)) n.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState()); p.teleportTo(n, .5, 100, .5, 0, 0); } }

    static void click(int x, int y) { if (mc.screen instanceof BenchScreen s) s.mouseClicked((s.width - BenchMenu.WIDTH) / 2 + x, (s.height - BenchMenu.HEIGHT) / 2 + y, 0); else check("tela da bancada aberta", false); }

    @SubscribeEvent static void tick(ClientTickEvent.Post e) {
        if (!ON) return;
        if (!creating && mc.screen instanceof TitleScreen) {
            creating = true; if (PART.equals("21") || PART.equals("198")) { mc.createWorldOpenFlows().openWorld("velho", () -> ExoArmors.LOG.info("[DEVTEST] FAIL mundo antigo nao abriu")); return; }
            mc.createWorldOpenFlows().createFreshLevel("devtest_" + System.currentTimeMillis(), new LevelSettings("devtest", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(1, false, false),
                    r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || t < 0 && mc.screen != null) return;
        if (STEPS.isEmpty()) { mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE); return; } // a demonstracao tem o proprio relogio
        Runnable r = STEPS.get(++t); if (!STEPS.isEmpty() && t > STEPS.lastKey() + 30) { mc.stop(); return; } // acabou: fecha em vez de esperar o limite
        mc.options.pauseOnLostFocus = false; mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (r != null) try { r.run(); } catch (Throwable x) { ExoArmors.LOG.error("[DEVTEST] FAIL excecao cliente", x); }
    }
}

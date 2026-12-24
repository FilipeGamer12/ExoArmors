package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.*;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Provas da 0.6.0. */
final class DevNext {
    private static final BlockPos RACK = new BlockPos(-5, -60, 6), SIDE = BENCH.relative(Direction.WEST), B2 = new BlockPos(-3, -60, -12);
    private static void unlock(ServerPlayer p) { Research.of(p).unlocked.addAll(p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()); Net.syncData(p); }
    private static void only(ServerPlayer p, String... n) { Research.of(p).unlocked.clear(); for (String s : n) Research.of(p).unlocked.add(ExoArmors.id(s)); Net.syncData(p); }
    private static boolean done(ServerPlayer p, String n) { return p.getAdvancements().getOrStartProgress(p.server.getAdvancements().get(ExoArmors.id(n))).isDone(); }
    private static final List<Double> TRAIL = new ArrayList<>(); private static boolean track; private static int guard;
    private static void trail() { if (!track || guard++ > 4000) return; TRAIL.add(mc.player.getZ()); long now = mc.level.getGameTime(); class W implements Runnable { public void run() { if (mc.level.getGameTime() > now) trail(); else new Thread(() -> { try { Thread.sleep(6); } catch (InterruptedException e) { } mc.tell(this); }).start(); } } mc.tell(new W()); }

    /** Docas, bancada, conquista e modulos. */
    static void base() {
        server(5, p -> { unlock(p); for (BlockPos b : BlockPos.betweenClosed(-3, -60, 5, 3, -58, 7)) if (!b.equals(BENCH)) p.level().removeBlock(b, false); });
        // ---- bancada
        server(45, p -> { var s = p.level().getBlockState(BENCH); check("bancada antiga ganhou a segunda metade: lado " + BenchBlock.other(s, BENCH), BenchBlock.whole(p.level(), BENCH, s) && p.level().getBlockEntity(BenchBlock.other(s, BENCH)) instanceof PartBlockEntity); BlockPos o = BenchBlock.other(s, BENCH);
            bench(p).energy.set(0); var c = p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, o, Direction.UP); check("a outra metade recebe energia", c != null && c.receiveEnergy(3000, false) > 0 && bench(p).energy.getEnergyStored() > 0); check("e aceita itens de funis", p.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, o, Direction.UP) != null);
            bench(p).energy.set(200_000); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(o.getCenter(), Direction.UP, o, false)); check("clicar na outra metade abre a bancada", p.containerMenu instanceof BenchMenu m && m.bench() == bench(p)); p.closeContainer();
            set(p, o.west(), "chest"); ((net.minecraft.world.level.block.entity.ChestBlockEntity) p.level().getBlockEntity(o.west())).setItem(0, new ItemStack(Items.DIAMOND, 7)); check("bau encostado na segunda metade conta: " + bench(p).supply(p).getOrDefault(Items.DIAMOND, 0), bench(p).supply(p).getOrDefault(Items.DIAMOND, 0) == 7); set(p, o.west(), "air"); });
        String[][] stages = {{}, {"foundations", "mk1_frame", "mk1_piston"}, {"foundations", "mk1_frame", "mk1_piston", "mk1_overpressure", "ion_theory", "mk2_frame", "mk2_optics", "module_field"}};
        server(1, p -> { only(p); look(p, 0, -60, 3.4, 0, 8); }); shot(30, "a0_bancada_sem_pesquisa");
        server(1, p -> only(p, stages[1])); shot(30, "a1_bancada_mk1"); server(1, p -> only(p, stages[2])); shot(30, "a2_bancada_mk2"); server(1, DevNext::unlock); shot(30, "a3_bancada_tudo"); server(1, p -> look(p, 0, -60, 4.75, 0, 4)); shot(8, "a3a_perto"); server(1, p -> look(p, 0, -60, 3.4, 0, 8)); shot(60, "a3b_bancada_tudo"); shot(60, "a3c_bancada_tudo");
        server(1, p -> { p.getInventory().clearContent(); p.getInventory().add(new ItemStack(Items.IRON_INGOT, 64)); p.getInventory().add(new ItemStack(Items.COAL, 64)); bench(p).craft(p, ExoArmors.id("assembly/reinforced_plate"), 8); }); shot(35, "a4_montando"); server(0 + 1, p -> look(p, .9, -60, 4.4, 10, 25)); shot(15, "a5_impressora");
        server(1, p -> look(p, 0, -60, 9.5, 180, 20)); shot(15, "a6_costas"); server(1, p -> look(p, -2.6, -60, 3.2, -35, 20)); shot(15, "a7_lado");
        at(1, () -> check("cliente sabe o que esta sendo montado", mc.level.getBlockEntity(BENCH) instanceof BenchBlockEntity b && !b.shown.isEmpty() && b.fill > .5f)); server(1, p -> { p.getInventory().clearContent(); while (!bench(p).queue().isEmpty()) bench(p).cancel(p, 0); });
        server(5, p -> { // colocar, faltar espaco e quebrar por cada metade
            look(p, B2.getX() + .5, -60, B2.getZ() - 2.5, 0, 40); ItemStack it = new ItemStack(Reg.BENCH.get(), 4); p.setItemInHand(InteractionHand.MAIN_HAND, it); ItemStack pick = new ItemStack(Items.IRON_PICKAXE); var hit = new BlockHitResult(Vec3.atCenterOf(B2.below()).add(0, .5, 0), Direction.UP, B2.below(), false);
            p.gameMode.useItemOn(p, p.level(), it, InteractionHand.MAIN_HAND, hit); var s = p.level().getBlockState(B2); check("colocada com 2 blocos", s.is(Reg.BENCH.get()) && BenchBlock.whole(p.level(), B2, s)); BlockPos o = BenchBlock.other(s, B2);
            p.setItemInHand(InteractionHand.MAIN_HAND, pick); p.gameMode.destroyBlock(o); p.setItemInHand(InteractionHand.MAIN_HAND, it); check("quebrar uma metade leva as duas", p.level().getBlockState(B2).isAir() && p.level().getBlockState(o).isAir()); List<net.minecraft.world.entity.item.ItemEntity> d = p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(B2).inflate(4)); check("e larga um item so: " + d.stream().mapToInt(i -> i.getItem().getCount()).sum(), d.stream().filter(i -> i.getItem().is(Reg.BENCH.get().asItem())).mapToInt(i -> i.getItem().getCount()).sum() == 1); d.forEach(Entity::discard);
            p.gameMode.useItemOn(p, p.level(), it, InteractionHand.MAIN_HAND, hit); p.setItemInHand(InteractionHand.MAIN_HAND, pick); p.gameMode.destroyBlock(B2); p.setItemInHand(InteractionHand.MAIN_HAND, it); d = p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(B2).inflate(4)); check("quebrar a principal tambem", p.level().getBlockState(o).isAir() && d.stream().mapToInt(i -> i.getItem().getCount()).sum() == 1); d.forEach(Entity::discard);
            set(p, o, "stone"); int n = it.getCount(); p.gameMode.useItemOn(p, p.level(), it, InteractionHand.MAIN_HAND, hit); check("sem espaco nao coloca", p.level().getBlockState(B2).isAir() && it.getCount() == n); set(p, o, "air"); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // cabo encostado so na segunda metade liga a doca
            BlockPos w = BenchBlock.other(p.level().getBlockState(BENCH), BENCH); for (BlockPos b : BlockPos.betweenClosed(w.getX(), -60, 7, 6, -60, 7)) p.level().setBlock(b, Reg.CABLE.get().defaultBlockState(), 3); for (BlockPos b : List.of(new BlockPos(6, -60, 6))) p.level().setBlock(b, Reg.CABLE.get().defaultBlockState(), 3); p.level().removeBlock(BENCH.south(), false);
            for (int x = 1; x < 7; x++) p.level().setBlock(new BlockPos(x, -60, 8), Reg.CABLE.get().defaultBlockState(), 3); for (int x = w.getX(); x < 1; x++) p.level().setBlock(new BlockPos(x, -60, 8), Reg.CABLE.get().defaultBlockState(), 3);
            for (BlockPos b : BlockPos.betweenClosed(-3, -60, 5, 7, -60, 8)) if (p.level().getBlockState(b).is(Reg.CABLE.get())) p.level().neighborChanged(b, Blocks.AIR, b); dock(p, DevTest.DOCK).energy.set(0); });
        server(60, p -> { check("cabo pela segunda metade liga a doca", dock(p, DevTest.DOCK).linked && dock(p, DevTest.DOCK).energy.getEnergyStored() > 1000); });
        // ---- tela da doca MK2
        server(2, p -> { DockBlockEntity d = dock(p, DevTest.DOCK); d.energy.set(640_000); store(p, DevTest.DOCK, 0, SuitType.MK3); ItemStack q = d.items.getStackInSlot(1).copy(); q.setDamageValue(q.getMaxDamage() / 3); q.set(Reg.ENERGY.get(), Reg.SUITS.get(SuitType.MK3).get(ArmorItem.Type.CHESTPLATE).get().capacity() / 2); d.items.setStackInSlot(1, q); d.sync(); look(p, 7.4, -60, .6, 0, 12); });
        at(60, () -> check("tela parada voltada para a frente da doca", mc.level.getBlockEntity(DevTest.DOCK) instanceof DockBlockEntity d && d.turn > 5)); at(1, () -> side(new Vec3(6.5, -58.4, .6), 0)); shot(60, "b0_doca_frente"); at(1, () -> side(new Vec3(5.4, -58.75, 2.2), 0)); shot(8, "b1_tela_perto"); at(1, () -> { mc.setCameraEntity(mc.player); });
        server(1, p -> look(p, 5.6, -60, 1.9, -8, 28)); shot(40, "b1b_sem_energia"); server(1, p -> { dock(p, DevTest.DOCK).energy.set(900_000); look(p, 5.4, -60, 2.4, 0, 18); }); shot(20, "b2_tela_info"); server(1, p -> { dock(p, DevTest.DOCK).energy.set(900_000); dock(p, DevTest.DOCK).select(1); }); shot(60, "b3_tela_vazia"); server(1, p -> { DockBlockEntity d = dock(p, DevTest.DOCK); d.select(0); });
        server(60, p -> { dock(p, DevTest.DOCK).energy.set(900_000); dock(p, DevTest.DOCK).paint(p, new Paint(0x2F5D50, 0xE8DCC0, 0xFFC23C)); check("pintura comum comecou", dock(p, DevTest.DOCK).mode == DockBlockEntity.PAINT); }); shot(40, "b4_tela_pintando"); server(90, p -> check("pintura comum nao da a conquista secreta", done(p, "paint") && !done(p, "fan")));
        server(1, p -> { dock(p, DevTest.DOCK).energy.set(900_000); dock(p, DevTest.DOCK).paint(p, new Paint(0x9E1B22, 0xD8A52A, 0x6FD8FF)); }); server(125, p -> { check("vermelho, amarelo e azul da a conquista", done(p, "fan")); check("ela e secreta", p.server.getAdvancements().get(ExoArmors.id("fan")).value().display().get().isHidden()); }); shot(1, "b5_conquista");
        at(1, () -> { int[][] ok = {{0xFF0000, 0xFFFF00, 0x0000FF}, {0x7A1420, 0xC8962E, 0x3CC8F0}, {0xD23A2E, 0xE8C860, 0x54E8FF}}, no = {{0x264280, 0xFFD000, 0x0000FF}, {0xFF0000, 0x0000FF, 0xFFFF00}, {0xFF8000, 0xFFFF00, 0x0000FF}, {0x303030, 0xFFD000, 0x4080FF}, {0xFF0000, 0xFFFFFF, 0x4080FF}}; boolean y = true, n = true; for (int[] q : ok) y &= new Paint(q[0], q[1], q[2]).hero(); for (int[] q : no) n &= !new Paint(q[0], q[1], q[2]).hero(); check("tons parecidos valem", y); check("outras combinacoes nao", n); });
        // ---- saida da doca MK1
        server(5, p -> { for (int i = 0; i < 3; i++) p.level().setBlockAndUpdate(RACK.above(i), Reg.RACK.get().defaultBlockState().setValue(RackBlock.PART, i)); rack(p, RACK).energy.set(50_000); wear(p, SuitType.MK1); look(p, -4.5, -59.875, 6.3, 0, 0); });
        server(5, p -> { if (rack(p, RACK).mode == 0) rack(p, RACK).use(p); }); server(2, p -> check("MK1 comecou a sair", rack(p, RACK).mode == RackBlockEntity.UNDRESS)); at(12, () -> { TRAIL.clear(); track = true; trail(); }); for (int i = 0; i < 9; i++) shot(5, "c0_sai_" + i);
        at(10, () -> { track = false; double step = 0; int moves = 0; for (int i = 1; i < TRAIL.size(); i++) { double q = Math.abs(TRAIL.get(i) - TRAIL.get(i - 1)); if (q > .02) moves++; step = Math.max(step, q); } check("sai de uma vez, sem andar: " + moves + " deslocamento(s), o maior de " + String.format("%.2f", step), moves <= 2 && step > .5); });
        server(1, p -> { Vec3 f = rack(p, RACK).spot(1); check("ficou 1 bloco a frente: " + p.position(), p.position().distanceTo(f) < .15 && !Suit.state(p).has(SuitState.DOCKED) && Suit.core(p) == null && !rack(p, RACK).items.getStackInSlot(1).isEmpty()); }); shot(20, "c1_fechada"); server(1, p -> check("a doca fechou", rack(p, RACK).mode == 0));
        // ---- modulos que a MK1 nao aceita
        server(1, p -> { boolean ok = true; for (SuitModule m : List.of(SuitModule.NUTRITION, SuitModule.GYRO, SuitModule.HYDRO, SuitModule.MAGNET)) for (int i = 0; i < 4; i++) if (m.fits(i)) { ArmorItem.Type t = ArmorItem.Type.values()[i]; ok &= Modules.refusal(full(SuitType.MK1, t), i, m) != null && Modules.refusal(full(SuitType.MK2, t), i, m) == null; } check("nutricao, giro, hidro e ima: fora da MK1, dentro da MK2", ok); check("os outros seguem na MK1", Modules.refusal(full(SuitType.MK1, ArmorItem.Type.CHESTPLATE), 1, SuitModule.BATTERY) == null); });
        // ---- itens
        server(1, p -> { p.getInventory().clearContent(); p.setGameMode(GameType.CREATIVE); int i = 0; for (var it : List.of(Reg.CIRCUIT, Reg.ION_CIRCUIT, Reg.SWARM_CIRCUIT)) p.getInventory().setItem(i++, new ItemStack(it.get())); p.getInventory().setItem(3, new ItemStack(Reg.BENCH.get())); p.getInventory().setItem(4, new ItemStack(Reg.DOCK.get())); wear(p, null); look(p, .5, -60, -20, 180, 0); });
        at(5, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player))); shot(10, "d0_itens"); at(1, () -> mc.setScreen(null)); shot(10, "d1_barra");
    }

    private static void hero(String n, float pitch, boolean creative, double y) {
        server(5, p -> { p.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL); p.getAbilities().invulnerable = true; wear(p, SuitType.MK3); look(p, .5, y, -8.5, 180, 0); });
        if (creative) at(6, () -> { mc.player.getAbilities().flying = true; mc.player.onUpdateAbilities(); }); else { server(3, p -> SuitServer.input(p, Net.Key.FLIGHT, true)); at(3, () -> { mc.player.getAbilities().flying = true; mc.player.onUpdateAbilities(); }); }
        at(2, () -> { land = false; mc.player.setXRot(pitch); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); if (creative) mc.options.keyShift.setDown(true); await(0); });
        at(100, () -> { check(n + ": pouso de heroi", land); mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); mc.options.keyShift.setDown(false); mc.player.setXRot(0); }); server(1, p -> check(n + ": no chao e sem dano", p.onGround() && p.getHealth() == p.getMaxHealth()));
    }
    private static boolean land; private static void await(int k) { if (SuitAnim.of(mc.player).landAge >= 0) { land = true; mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); mc.options.keyShift.setDown(false); return; } if (k > 95) return; long now = mc.level.getGameTime(); class W implements Runnable { public void run() { if (mc.level.getGameTime() > now) await(k + 1); else new Thread(() -> { try { Thread.sleep(6); } catch (InterruptedException e) { } mc.tell(this); }).start(); } } mc.tell(new W()); }

    /** MK3: feixe, zangoes, chamada, volta, pouso e interface. Com o Jade instalado. */
    static void swarm() {
        server(5, p -> { unlock(p); p.serverLevel().setDayTime(6000); p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server); p.getAbilities().invulnerable = true; dock(p, DevTest.DOCK).energy.set(900_000); DockBlock.link(p, DevTest.DOCK, false); });
        server(2, p -> { if (Research.of(p).docks.isEmpty()) DockBlock.link(p, DevTest.DOCK, true); check("doca vinculada: " + Research.of(p).docks.size(), Research.of(p).docks.size() == 1); });
        at(1, () -> hero0()); hero("mergulho a 35 graus", 35, false, -50); hero("quase raso, 12 graus", 12, false, -57); hero("criativo", 40, true, -48);
        server(5, p -> { p.setGameMode(GameType.SURVIVAL); p.getAbilities().invulnerable = true; wear(p, SuitType.MK3); look(p, .5, -60, -6.5, 180, 0); });
        // ---- zangoes
        server(20, p -> { for (int i = 0; i < 6; i++) { Zombie z = EntityType.ZOMBIE.create(p.level()); z.moveTo(-4 + i * 1.8, -60, -16, 0, 0); z.setNoAi(true); z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); z.addTag("alvo"); p.level().addFreshEntity(z); } }); shot(8, "e0_hud_alvos");
        server(1, p -> { SuitServer.input(p, Net.Key.SECONDARY, true); SuitServer.input(p, Net.Key.SECONDARY, false); }); shot(10, "e1_hud_zangoes"); server(80, p -> { long n = p.level().getEntitiesOfClass(Zombie.class, new AABB(p.blockPosition()).inflate(40), e -> e.getTags().contains("alvo") && e.isAlive()).size(); check("seis zangoes, seis zumbis mortos; sobraram " + n, n == 0); });
        // ---- feixe
        server(5, p -> { IronGolem z = EntityType.IRON_GOLEM.create(p.level()); z.moveTo(.5, -60, -18, 0, 0); z.setNoAi(true); p.level().addFreshEntity(z); look(p, .5, -60, -6.5, 180, 0); e0 = Suit.energy(p); SuitServer.input(p, Net.Key.BEAM, true); check("carregando", Suit.state(p).has(SuitState.CHARGING)); });
        shot(10, "e2_carga"); server(17, p -> { check("carga completa em " + SuitServer.beamTicks(SuitType.MK3) + " ticks (MK2: " + SuitServer.beamTicks(SuitType.MK2) + ")", Suit.state(p).charge >= SuitServer.beamTicks(SuitType.MK3) && SuitServer.beamTicks(SuitType.MK3) < SuitServer.beamTicks(SuitType.MK2)); SuitServer.input(p, Net.Key.BEAM, false); });
        shot(2, "e3_feixe"); server(3, p -> { var g = p.level().getEntitiesOfClass(IronGolem.class, new AABB(p.blockPosition()).inflate(40)); float h = g.isEmpty() ? 0 : g.get(0).getHealth(); check("golem levou " + (100 - h) + " do feixe (MK2 faz 60)", 100 - h > 60); check("gastou energia: " + (e0 - Suit.energy(p)), e0 - Suit.energy(p) >= 15_000); check("feixe em espera, zangoes nao", p.getCooldowns().isOnCooldown(SuitServer.beamKey(SuitType.MK3)));
            SuitServer.input(p, Net.Key.BEAM, true); check("nao recarrega durante a espera", !Suit.state(p).has(SuitState.CHARGING)); g.forEach(Entity::discard); }); shot(20, "e4_hud_recarga");
        // ---- interface
        server(1, p -> { Creeper c = EntityType.CREEPER.create(p.level()); c.moveTo(1.5, -60, -11, 0, 0); c.setNoAi(true); p.level().addFreshEntity(c); Zombie z = EntityType.ZOMBIE.create(p.level()); z.moveTo(-5, -56, 2, 0, 0); z.setNoAi(true); z.setNoGravity(true); p.level().addFreshEntity(z); set(p, new BlockPos(1, -59, -16), "stone"); for (EquipmentSlot s : Suit.SLOTS) p.getItemBySlot(s).setDamageValue((int) (p.getItemBySlot(s).getMaxDamage() * (s == EquipmentSlot.LEGS ? .7 : .2))); SuitServer.input(p, Net.Key.SHIELD, true); look(p, .5, -60, -6.5, 185, 4); });
        shot(30, "f0_hud_mk3"); server(1, p -> { p.level().getEntitiesOfClass(Creeper.class, new AABB(p.blockPosition()).inflate(30)).forEach(Entity::discard); look(p, .5, -60, -6.5, 5, 6); }); shot(20, "f1_hud_bancada"); at(1, () -> check("painel do capacete cobre o Jade", Hud.covers()));
        server(1, p -> { set(p, new BlockPos(0, -60, -3), "iron_ore"); look(p, .5, -60, -5, 0, 35); }); shot(20, "f2_minerio"); server(1, p -> { set(p, new BlockPos(0, -61, -3), "farmland"); p.level().setBlockAndUpdate(new BlockPos(0, -60, -3), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 4)); }); shot(20, "f3_trigo");
        at(1, () -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_V))); at(8, () -> { if (mc.screen instanceof RadialScreen r) r.point(2); }); shot(8, "f4_roda"); at(1, () -> mc.setScreen(null)); at(1, () -> mc.setScreen(new ModuleScreen(null))); shot(10, "f5_modulos"); at(1, () -> mc.setScreen(null)); at(1, () -> mc.setScreen(new HudScreen())); shot(10, "f6_editor"); at(1, () -> mc.setScreen(null));
        server(1, p -> { for (EquipmentSlot s : Suit.SLOTS) p.getItemBySlot(s).set(Reg.ENERGY.get(), 5000); }); shot(30, "f7_aviso"); server(1, p -> { wear(p, SuitType.MK3); look(p, .5, -52, -6.5, 180, 5); SuitServer.input(p, Net.Key.FLIGHT, true); }); at(4, () -> { mc.player.getAbilities().flying = true; mc.player.onUpdateAbilities(); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); }); shot(25, "f8_voo"); at(1, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
        server(5, p -> { SuitServer.input(p, Net.Key.FLIGHT, true); wear(p, null); look(p, .5, -60, -6.5, 180, 5); }); server(10, p -> wear(p, SuitType.MK3)); shot(14, "f9_boot_a"); shot(8, "f9_boot_b"); shot(10, "f9_boot_c");
        // sem scanner: identificacao basica, e a MK1 a vapor
        server(1, p -> { only(p, "foundations", "mk1_frame"); wear(p, SuitType.MK1); look(p, .5, -60, 3.6, 0, 30); }); shot(60, "g0_mk1_basico"); server(1, p -> { wear(p, null); }); shot(20, "g1_sem_armadura"); at(1, () -> check("sem armadura o Jade volta", !Hud.covers()));
        // ---- chamada
        server(1, p -> { unlock(p); p.getInventory().clearContent(); store(p, DevTest.DOCK, 0, SuitType.MK3); wear(p, SuitType.MK1); look(p, .5, -60, -6.5, 0, 0); });
        server(5, p -> { SuitServer.input(p, Net.Key.CALL, true); check("com a MK1 ela se abre, sem chamar outra", dock(p, DevTest.DOCK).pieces(0) == 4 && !Suit.wearing(p)); }); shot(4, "h0_bloqueado"); server(40, p -> { p.level().getEntitiesOfClass(dev.exoarmors.entity.OpenSuitEntity.class, new AABB(p.blockPosition()).inflate(6)).forEach(Entity::discard); wear(p, null); p.setItemSlot(EquipmentSlot.FEET, full(SuitType.MK2, ArmorItem.Type.BOOTS)); SuitServer.input(p, Net.Key.CALL, true); check("nem com so as botas da MK2", dock(p, DevTest.DOCK).pieces(0) == 4); });
        server(2, p -> { wear(p, null); p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET)); p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS)); SuitServer.input(p, Net.Key.CALL, true); check("com armadura do jogo base chama", dock(p, DevTest.DOCK).pieces(0) == 0); });
        server(140, p -> { check("MK3 vestida", Suit.full(p) && Suit.core(p) == SuitType.MK3); check("pecas do jogo base no inventario", p.getInventory().countItem(Items.DIAMOND_HELMET) == 1 && p.getInventory().countItem(Items.IRON_CHESTPLATE) == 1 && p.getInventory().countItem(Items.LEATHER_BOOTS) == 1); });
        // ---- volta para doca distante
        server(2, p -> look(p, 6.5, -60, -260, 0, -12)); server(40, p -> { SuitServer.input(p, Net.Key.CALL, true); check("mandou embora: ja guardada na doca, a " + (int) Math.sqrt(p.blockPosition().distSqr(DevTest.DOCK)) + " blocos", Suit.core(p) == null && dock(p, DevTest.DOCK).pieces(0) == 4); });
        for (int i = 0; i < 4; i++) shot(i == 0 ? 8 : 8, "h1_parte_" + i); server(1, p -> { var l = p.level().getEntitiesOfClass(SuitPieceEntity.class, new AABB(p.blockPosition()).inflate(300)); boolean ok = l.size() == 4; for (var e : l) ok &= e.getZ() > p.getZ() + 5 && Math.abs(e.getX() - p.getX()) < e.getZ() - p.getZ(); check("4 pecas voando na direcao da doca: " + l.stream().map(e -> String.format("%.0f", e.getZ() - p.getZ())).toList(), ok); });
        server(60, p -> { check("e somem ao longe, sem duplicar", p.level().getEntitiesOfClass(SuitPieceEntity.class, new AABB(p.blockPosition()).inflate(400)).isEmpty() && dock(p, DevTest.DOCK).pieces(0) == 4); });
    }
    private static long e0; private static void hero0() { mc.options.setCameraType(CameraType.FIRST_PERSON); }

    /** Receitas conforme os mods presentes: nenhuma pode ficar com ingrediente vazio. */
    static void recipes() {
        server(5, p -> {
            var all = p.server.getRecipeManager().getAllRecipesFor(Reg.ASSEMBLY.get()); List<String> bad = new ArrayList<>(), mods = new ArrayList<>();
            for (var h : all) for (var i : h.value().ingredients()) {
                var it = i.ingredient().getItems(); if (it.length == 0 || it[0].is(Items.BARRIER)) bad.add(h.id().getPath());
                else { String n = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it[0].getItem()).toString(); if (!n.startsWith("minecraft:") && !n.startsWith("exoarmors:")) mods.add(h.id().getPath().replace("assembly/", "") + "=" + n + "x" + i.count()); }
            }
            check(all.size() + " montagens, sem ingrediente vazio " + bad, bad.isEmpty()); check("itens de outros mods: " + mods, true);
        });
    }

    /** Mundo salvo pela 0.6.0, quando o mod ainda era ExoForge. */
    static void legacy() {
        server(5, p -> {
            check("bancada do mundo antigo", p.level().getBlockState(BENCH).is(Reg.BENCH.get()) && bench(p) != null && BenchBlock.whole(p.level(), BENCH, p.level().getBlockState(BENCH)));
            DockBlockEntity d = dock(p, DevTest.DOCK); check("doca com a MK3 pintada, energia " + (d == null ? "?" : d.energy.getEnergyStored()), d != null && d.pieces(0) == 4 && Paint.of(d.get(0, 1)).equals(new Paint(0x9E1B22, 0xD8A52A, 0x6FD8FF)) && ExoArmorItem.energy(d.get(0, 1)) > 0);
            check("doca MK1 com a armadura", rack(p, RACK) != null && Suit.type(rack(p, RACK).items.getStackInSlot(1)) == SuitType.MK1); check("inventario: " + p.getInventory().getItem(0) + ", " + p.getInventory().getItem(2), p.getInventory().getItem(0).is(Reg.CIRCUIT.get()) && p.getInventory().getItem(2).is(Reg.SWARM_CIRCUIT.get()) && p.getInventory().getItem(3).is(Reg.BENCH.get().asItem()));
            var tree = p.registryAccess().registryOrThrow(ResearchNode.KEY); check("pesquisas: " + Research.of(p).unlocked.size(), Research.of(p).unlocked.size() == 17 && tree.keySet().containsAll(Research.of(p).unlocked)); check("conquistas mantidas", done(p, "fan") && done(p, "paint"));
            check("configuracao aproveitada: " + ExoConfig.get(ExoConfig.BENCH_CAPACITY), ExoConfig.get(ExoConfig.BENCH_CAPACITY) == 234567); check("mod se chama " + net.neoforged.fml.ModList.get().getModContainerById("exoarmors").get().getModInfo().getDisplayName(), true); look(p, 1, -60, 0, 0, 10); });
        shot(40, "z0_mundo_antigo");
    }
}

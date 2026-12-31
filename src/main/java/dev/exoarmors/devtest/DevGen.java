package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevCable.*;
import static dev.exoarmors.devtest.DevNano.*;
import static dev.exoarmors.devtest.DevSix.*;
import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.entity.ExoBolt;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 193: ritmo dos tiros. 194: regras do Gerador a Vapor. 195: fotos dele. */
final class DevGen {
    private static int mode, shot, held, t0; private static float hp; private static Mob mob;
    static void shots() {
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> { if (!e.getLevel().isClientSide && e.getEntity() instanceof ExoBolt) shot++; });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> { if (mode == 2) SuitServer.input(sp(), Net.Key.PRIMARY, e.getServer().getTickCount() % 2 == 0); if (mode == 3) { SuitServer.input(sp(), Net.Key.PRIMARY, true); SuitServer.input(sp(), Net.Key.PRIMARY, false); } });
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); look(p, .5, -60, -8.5, 180, -20); });
        for (SuitType k : List.of(SuitType.MK2, SuitType.MK25, SuitType.MK26, SuitType.MK3)) {
            server(2, p -> { wear(p, k); mode = 0; }); int cd = 0; server(12, p -> { shot = 0; mode = 1; SuitServer.input(p, Net.Key.PRIMARY, true); }); server(90, p -> { SuitServer.input(p, Net.Key.PRIMARY, false); mode = 0; held = shot; });
            server(15, p -> { shot = 0; mode = 2; }); server(90, p -> { mode = 0; SuitServer.input(p, Net.Key.PRIMARY, false); int c = ExoConfig.of(k).primaryCooldown.get(); check(k.id + " espera " + c + ": segurando " + held + ", clicando a cada tick " + shot, held >= 90 / c - 1 && shot <= held + 1 && shot >= held - 2); });
            server(15, p -> { shot = 0; mode = 3; }); server(90, p -> { mode = 0; check(k.id + " aperta e solta no mesmo tick: " + shot, shot <= held + 1 && shot >= held - 2); });
            server(15, p -> { shot = 0; SuitServer.input(p, Net.Key.PRIMARY, true); SuitServer.input(p, Net.Key.PRIMARY, false); }); server(4, p -> { check(k.id + " um clique, um tiro: " + shot, shot == 1); SuitServer.input(p, Net.Key.PRIMARY, true); SuitServer.input(p, Net.Key.PRIMARY, false); }); server(14, p -> check(k.id + " clique durante a espera sai em seguida: " + shot, shot == 2));
        }
        for (SuitType k : List.of(SuitType.MK1)) {
            server(2, p -> { wear(p, k); look(p, .5, -60, -8.5, 180, 0); mob = mob(p, EntityType.IRON_GOLEM, .5, -60, -11.5); mob.setNoAi(true); mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); }); server(12, p -> { hp = mob.getHealth(); SuitServer.input(p, Net.Key.PRIMARY, true); }); server(60, p -> { SuitServer.input(p, Net.Key.PRIMARY, false); held = Math.round(hp - mob.getHealth()); });
            server(12, p -> { hp = mob.getHealth(); mode = 2; }); server(60, p -> { mode = 0; SuitServer.input(p, Net.Key.PRIMARY, false); int d = Math.round(hp - mob.getHealth()); check(k.id + " chamas: dano segurando " + held + ", clicando " + d, held > 5 && d <= held + 3); mob.discard(); });
        }
    }

    // ------------------------------------------------------------------ 194
    private static final BlockPos G = new BlockPos(24, -60, 24);
    private static GeneratorBlockEntity gen(ServerPlayer p, BlockPos b) { return (GeneratorBlockEntity) p.level().getBlockEntity(b); }
    private static GeneratorBlockEntity put(ServerPlayer p, BlockPos b, Direction f) { p.level().setBlock(b, Blocks.AIR.defaultBlockState(), 3); p.level().setBlock(b, Reg.GENERATOR.get().defaultBlockState().setValue(MachineBlock.FACING, f), 3); return gen(p, b); }
    private static boolean lit(ServerPlayer p, BlockPos b) { return p.level().getBlockState(b).getValue(GeneratorBlock.LIT); }
    private static CompoundTag tag(ServerPlayer p) { return gen(p, G).saveWithoutMetadata(p.registryAccess()); }
    static void rules() {
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); look(p, 24.5, -59, 20.5, 0, 25); });
        // ---- queima e ritmo
        server(3, p -> put(p, G, Direction.NORTH).items.setStackInSlot(0, new ItemStack(Items.COAL, 3))); server(21, p -> { var g = gen(p, G); check("produz 60 por tick: " + g.energy.getEnergyStored(), g.energy.getEnergyStored() >= 1140 && g.energy.getEnergyStored() <= 1380 && lit(p, G)); check("comparador le o combustivel: " + p.level().getBlockState(G).getAnalogOutputSignal(p.level(), G), p.level().getBlockState(G).getAnalogOutputSignal(p.level(), G) == 1);
            g.energy.set(50_000); t0 = tag(p).getInt("burn"); });
        // ---- cheio: para de gastar, e o fogo so apaga depois de um tempo
        server(40, p -> { check("cheio nao gasta combustivel: " + t0 + " e " + tag(p).getInt("burn"), t0 == tag(p).getInt("burn") && gen(p, G).status() == GeneratorBlockEntity.FULL); check("e o fogo ainda nao piscou", lit(p, G)); }); server(60, p -> { check("depois apaga", !lit(p, G)); gen(p, G).energy.use(30_000); }); server(5, p -> { check("abriu espaco, volta a queimar", lit(p, G) && tag(p).getInt("burn") < t0); });
        // ---- divide por igual, atendendo primeiro quem pede pouco
        server(1, p -> { var g = gen(p, G); g.energy.set(50_000); cell(p, G.west(), Blocks.IRON_BLOCK, 0, 700); cell(p, G.south(), Blocks.IRON_BLOCK, 0, 10_000_000); cell(p, G.above(), Blocks.GOLD_BLOCK, 0, 10_000_000); }); server(10, p -> { long a = CELLS.get(G.west()).got, b = CELLS.get(G.south()).got, c = CELLS.get(G.above()).got; check("reparte: " + a + ", " + b + ", " + c, a == 700 && b > 5_000 && Math.abs(b - c) <= 20); p.level().removeBlock(G.above(), false); CELLS.remove(G.above()); p.level().setBlock(G.east(), Blocks.AIR.defaultBlockState(), 3); });
        server(2, p -> { cell(p, G.east(), Blocks.IRON_BLOCK, 0, 10_000_000); gen(p, G).energy.set(20_000); }); server(5, p -> { check("vizinho novo e percebido: " + CELLS.get(G.east()).got, CELLS.get(G.east()).got > 1_000); for (BlockPos b : List.of(G.west(), G.south(), G.east())) { p.level().removeBlock(b, false); CELLS.remove(b); } });
        // ---- vaga de carga, funis e balde
        server(1, p -> { var g = gen(p, G); g.energy.set(50_000); ItemStack s = full(SuitType.MK1, ArmorItem.Type.CHESTPLATE); s.set(Reg.ENERGY.get(), 0); check("tubo poe a peca na vaga de carga", g.port.insertItem(1, s, false).isEmpty() && g.port.insertItem(0, s, true).getCount() == 1); check("tubo nao tira a peca ainda vazia", g.port.extractItem(1, 1, true).isEmpty()); check("tubo nao tira o combustivel", !g.items.getStackInSlot(0).isEmpty() && g.port.extractItem(0, 1, true).isEmpty()); });
        server(20, p -> { var g = gen(p, G); int e = g.cell.getStackInSlot(0).getOrDefault(Reg.ENERGY.get(), 0); check("carrega a peca: " + e, e > 5_000); ItemStack s = g.cell.getStackInSlot(0); g.cell.setStackInSlot(0, ItemStack.EMPTY); s = full(SuitType.MK1, ArmorItem.Type.CHESTPLATE); g.cell.setStackInSlot(0, s); check("cheia, o tubo leva", g.port.extractItem(1, 1, true).getCount() == 1); g.cell.setStackInSlot(0, ItemStack.EMPTY); put(p, G, Direction.NORTH).items.setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET)); });
        server(3, p -> { var g = gen(p, G); check("balde de lava deixa o balde, e o tubo o leva", g.port.extractItem(0, 1, true).is(Items.BUCKET) && g.status() == GeneratorBlockEntity.BURNING); g.items.setStackInSlot(0, ItemStack.EMPTY); p.level().setBlock(G.above(), Blocks.HOPPER.defaultBlockState(), 3); ((net.minecraft.world.Container) p.level().getBlockEntity(G.above())).setItem(0, new ItemStack(Items.COAL, 5)); p.level().setBlock(G.below(), Blocks.HOPPER.defaultBlockState(), 3); });
        server(50, p -> { check("funil abastece: " + gen(p, G).items.getStackInSlot(0), gen(p, G).items.getStackInSlot(0).getCount() == 5); check("e o de baixo nao rouba", ((net.minecraft.world.Container) p.level().getBlockEntity(G.below())).isEmpty()); p.level().removeBlock(G.above(), false); p.level().removeBlock(G.below(), false); });
        // ---- mundo antigo, sem a vaga nova
        server(1, p -> { CompoundTag t = tag(p); t.remove("cell"); t.putInt("energy", 12_345); var g = put(p, G, Direction.NORTH); g.loadWithComponents(t, p.registryAccess()); check("mundo antigo: " + g.energy.getEnergyStored() + ", " + g.items.getStackInSlot(0) + ", vagas " + g.cell.getSlots(), g.energy.getEnergyStored() == 12_345 && g.items.getStackInSlot(0).getCount() == 5 && g.cell.getSlots() == 1); g.energy.set(31_000); });
        // ---- tela
        at(4, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(G.getCenter(), Direction.NORTH, G, false))); shot(25, "a_tela"); server(1, p -> { check("tela aberta: " + p.containerMenu, p.containerMenu instanceof GeneratorMenu); ItemStack s = full(SuitType.MK1, ArmorItem.Type.HELMET); s.set(Reg.ENERGY.get(), 10); p.getInventory().setItem(9, s); p.getInventory().setItem(10, new ItemStack(Items.OAK_PLANKS, 7)); p.getInventory().setItem(11, new ItemStack(Items.STICK, 2)); });
        server(2, p -> { var m = p.containerMenu; m.quickMoveStack(p, 2); m.quickMoveStack(p, 3); m.quickMoveStack(p, 4); check("shift: peca vai para a carga, graveto para a barra", gen(p, G).cell.getStackInSlot(0).getCount() == 1 && p.getInventory().getItem(10).isEmpty() && p.getInventory().getItem(11).isEmpty() && p.getInventory().getItem(0).is(Items.OAK_PLANKS)); });
        at(5, () -> { var m = (GeneratorMenu) mc.player.containerMenu; check("cliente le: " + m.energy() + "/" + m.capacity() + " fogo " + m.burn() + "/" + m.burnMax() + " " + m.rate() + " FE/t situacao " + m.status(), m.capacity() == 50_000 && m.energy() > 30_000 && m.burn() > 0 && m.status() == 1); }); shot(20, "b_tela_carga"); at(1, () -> mc.player.closeContainer());
        // ---- quebrar devolve tudo
        server(2, p -> { p.level().destroyBlock(G, true); }); server(2, p -> { int n = 0; for (var e : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(G).inflate(3))) n++; check("quebrado, solta bloco, combustivel e peca: " + n, n >= 2); });
        // ---- peso
        server(2, p -> { DevSix.wipe(p); for (int x = 0; x < 15; x++) for (int z = 0; z < 14; z++) { var g = put(p, G.offset(x, 0, z), Direction.SOUTH); g.items.setStackInSlot(0, new ItemStack(Items.COAL, 8)); } look(p, 31, -54, 16, 0, 45); }); server(60, p -> { long a = System.nanoTime(); for (int k = 0; k < 50; k++) for (int x = 0; x < 15; x++) for (int z = 0; z < 14; z++) p.level().getBlockState(G.offset(x, 0, z)).getTicker(p.level(), Reg.GENERATOR_BE.get()).tick(p.level(), G.offset(x, 0, z), p.level().getBlockState(G.offset(x, 0, z)), gen(p, G.offset(x, 0, z))); double us = (System.nanoTime() - a) / 1e3 / 50; ExoArmors.LOG.info("[DEVTEST] PERF 210 geradores: {} us por tick", Math.round(us)); check("leve", us < 1500); });
        at(1, () -> ExoArmors.LOG.info("[DEVTEST] PERF fps com 210: {}", mc.getFps())); shot(3, "c_muitos");
    }

    // ------------------------------------------------------------------ 198: mundo salvo pela 1.3.1, com o gerador aceso
    static void old() {
        BlockPos b = new BlockPos(2, -60, 6); server(3, p -> { CompoundTag t = gen(p, b).saveWithoutMetadata(p.registryAccess()); var g = gen(p, b); ExoArmors.LOG.info("[DEVTEST] mundo antigo: {} {}", p.level().getBlockState(b), t);
            check("gerador antigo veio inteiro: " + g.energy.getEnergyStored() + " FE, fogo " + t.getInt("burn") + ", " + g.items.getStackInSlot(0), g.tier == 1 && g.items.getStackInSlot(0).is(Items.COAL) && g.items.getStackInSlot(0).getCount() == 11 && t.getInt("burn") > 700 && t.getInt("burn") <= 900 && g.items.getSlots() == 1 && g.cell.getSlots() == 1);
            t0 = t.getInt("burn"); p.setGameMode(GameType.CREATIVE); look(p, 2.5, -60, 3.2, 0, 20); });
        server(20, p -> { check("e continua queimando", tag2(p, b) < t0 && gen(p, b).status() == GeneratorBlockEntity.BURNING);
            for (Direction d : Direction.Plane.HORIZONTAL) if (p.level().getBlockState(b.relative(d)).isAir()) p.level().setBlock(b.relative(d), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, d), 2); p.level().setBlock(b.above(), Blocks.TORCH.defaultBlockState(), 2);
            for (Direction d : Direction.values()) { BlockPos q = b.relative(d); if (p.level().getBlockState(q).getBlock() instanceof BaseTorchBlock) { p.level().setBlock(q, Block.updateFromNeighbourShapes(p.level().getBlockState(q), p.level(), q), 3); check("tocha presa em " + d, p.level().getBlockState(q).getBlock() instanceof BaseTorchBlock); } } });
        shot(8, "antigo"); server(1, p -> { ItemStack k = new ItemStack(Reg.GENERATOR_KIT2.get()); dev.exoarmors.data.Research.of(p).unlocked.add(ExoArmors.id("ion_theory")); p.setItemInHand(InteractionHand.MAIN_HAND, k); int e = gen(p, b).energy.getEnergyStored(); p.level().getBlockState(b).useItemOn(k, p.level(), p, InteractionHand.MAIN_HAND, new BlockHitResult(b.getCenter(), Direction.NORTH, b, false)); check("o antigo aceita o kit: MK" + gen(p, b).tier, gen(p, b).tier == 2 && gen(p, b).energy.getEnergyStored() == e && gen(p, b).items.getStackInSlot(0).is(Items.COAL)); });
        at(20, () -> { ExoArmors.LOG.info("[DEVTEST] FIM"); mc.stop(); });
    }
    private static int tag2(ServerPlayer p, BlockPos b) { return gen(p, b).saveWithoutMetadata(p.registryAccess()).getInt("burn"); }

    // ------------------------------------------------------------------ 196: niveis
    private static final int[] RATE = {60, 270, 720, 2160};
    private static void kit(ServerPlayer p, int t) { ItemStack k = new ItemStack(t == 2 ? Reg.GENERATOR_KIT2.get() : t == 3 ? Reg.GENERATOR_KIT3.get() : Reg.GENERATOR_KIT4.get()); p.setItemInHand(InteractionHand.MAIN_HAND, k); p.level().getBlockState(G).useItemOn(k, p.level(), p, InteractionHand.MAIN_HAND, new BlockHitResult(G.getCenter(), Direction.NORTH, G, false)); }
    static void tiers() {
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); look(p, 24.5, -59, 20.8, 0, 25); var g = put(p, G, Direction.WEST); g.items.setStackInSlot(0, new ItemStack(Items.COAL, 9)); g.energy.set(30_000); ItemStack s = full(SuitType.MK1, ArmorItem.Type.CHESTPLATE); g.cell.setStackInSlot(0, s); });
        server(5, p -> { kit(p, 3); check("nao pula nivel", gen(p, G).tier == 1 && !p.getMainHandItem().isEmpty()); var r = dev.exoarmors.data.Research.of(p).unlocked; r.remove(ExoArmors.id("ion_theory")); kit(p, 2); check("sem a pesquisa, nao aceita", gen(p, G).tier == 1); r.add(ExoArmors.id("ion_theory")); });
        for (int t = 2; t <= 4; t++) { int k = t;
            server(3, p -> { int e = gen(p, G).energy.getEnergyStored(), b = tag(p).getInt("burn"); p.openMenu(gen(p, G), G); var old = p.containerMenu; ItemStack f = gen(p, G).items.getStackInSlot(0).copy(); kit(p, k); var g = gen(p, G);
                check("vira MK" + k + ": energia " + g.energy.getEnergyStored() + " de " + e + ", fogo " + tag(p).getInt("burn") + " de " + b, g.tier == k && g.energy.getEnergyStored() == e && tag(p).getInt("burn") == b && g.items.getSlots() == k && ItemStack.matches(f, g.items.getStackInSlot(0)) && g.cell.getStackInSlot(0).getCount() == 1 && p.getMainHandItem().isEmpty() && p.level().getBlockState(G).getValue(MachineBlock.FACING) == Direction.WEST);
                check("tela antiga fecha", !old.stillValid(p)); p.closeContainer(); check("nada caiu no chao", p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(G).inflate(3)).isEmpty()); g.energy.set(0); });
            server(21, p -> { var g = gen(p, G); int e = g.energy.getEnergyStored(), r = RATE[k - 1]; check("MK" + k + " produz " + r + "/t: " + e + " em ~21 ticks", e >= r * 19 && e <= r * 23); for (int i = 0; i < k; i++) if (g.items.getStackInSlot(i).isEmpty()) g.items.setStackInSlot(i, new ItemStack(Items.CHARCOAL, 4 + i)); g.energy.set(g.energy.getMaxEnergyStored() * k / 5); });
            at(4, () -> { mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(G.getCenter(), Direction.NORTH, G, false)); }); shot(30, "tela_mk" + k); at(1, () -> mc.player.closeContainer());
        }
        // ---- abafador
        server(2, p -> { var g = gen(p, G); ItemStack m = new ItemStack(Reg.MODULE.get(dev.exoarmors.data.SuitModule.MUFFLER).get()); check("abafador so entra na vaga dele", g.mods.insertItem(0, m, true).isEmpty() && !g.mods.insertItem(0, new ItemStack(Items.COAL), true).isEmpty() && !put(p, G.east(3), Direction.NORTH).mods.insertItem(0, m, true).isEmpty()); p.getInventory().setItem(9, m.copy()); p.openMenu(g, G); p.containerMenu.quickMoveStack(p, 6); check("shift o instala", !g.mods.getStackInSlot(0).isEmpty()); });
        shot(12, "tela_abafador"); at(2, () -> { var c = (GeneratorBlockEntity) mc.level.getBlockEntity(G); try { var f = GeneratorBlockEntity.class.getDeclaredField("quiet"); f.setAccessible(true); check("o cliente sabe que esta calado", f.getBoolean(c)); } catch (ReflectiveOperationException x) { check("campo quiet", false); } mc.player.closeContainer(); });
        server(2, p -> { CompoundTag t = tag(p); var g = gen(p, G); g.mods.setStackInSlot(0, ItemStack.EMPTY); g.loadWithComponents(t, p.registryAccess()); check("salvo com o gerador", !g.mods.getStackInSlot(0).isEmpty()); p.level().destroyBlock(G, true); });
        server(2, p -> { check("quebrado, devolve o abafador", p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(G).inflate(3)).stream().anyMatch(e -> e.getItem().is(Reg.MODULE.get(dev.exoarmors.data.SuitModule.MUFFLER).get()))); p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(G).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard); });
        server(2, p -> { var g = put(p, G, Direction.NORTH); p.level().setBlock(G, Reg.GENERATORS.get(3).get().defaultBlockState(), 3); g = gen(p, G); g.items.setStackInSlot(2, new ItemStack(Items.STICK, 64)); }); server(20, p -> { var g = gen(p, G); int used = 64 - g.items.getStackInSlot(2).getCount(), burnt = used * 100 - tag(p).getInt("burn"); check("combustivel curto, sem perder nem ganhar: " + burnt + " ticks deram " + g.energy.getEnergyStored(), burnt > 200 && Math.abs(g.energy.getEnergyStored() - burnt * 180) <= 2160);
            CompoundTag t = tag(p); g.items.setStackInSlot(2, ItemStack.EMPTY); g.loadWithComponents(t, p.registryAccess()); check("salva e volta com 4 vagas", g.items.getSlots() == 4 && g.items.getStackInSlot(2).is(Items.STICK));
            for (String n : List.of("generator_mk2", "generator_mk3", "generator_mk4", "assembly/generator_kit_mk2", "assembly/generator_kit_mk3", "assembly/generator_kit_mk4")) check("receita " + n, p.server.getRecipeManager().byKey(ExoArmors.id(n)).isPresent()); p.level().destroyBlock(G, true); });
        server(2, p -> check("quebrado, devolve o MK4", p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(G).inflate(3)).stream().anyMatch(e -> e.getItem().is(Reg.GENERATORS.get(3).get().asItem()))));
        server(1, p -> { p.getInventory().clearContent(); for (int i = 0; i < 4; i++) p.getInventory().setItem(i, new ItemStack(Reg.GENERATORS.get(i).get())); p.getInventory().setItem(4, new ItemStack(Reg.GENERATOR_KIT2.get())); p.getInventory().setItem(5, new ItemStack(Reg.GENERATOR_KIT3.get())); p.getInventory().setItem(6, new ItemStack(Reg.GENERATOR_KIT4.get())); }); shot(10, "itens");
    }

    // ------------------------------------------------------------------ 200 e 201: todos os modelos parados, para comparar antes e depois
    static void gallery() {
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); p.serverLevel().setDayTime(6000); int i = 0; for (SuitType k : SuitType.values()) if (k != SuitType.MK4) for (int r = 0; r < 2; r++) { var a = new net.minecraft.world.entity.decoration.ArmorStand(p.level(), 25.5 + i * 1.6, -60, 24.5 + r * 2.2); a.setYRot(r == 0 ? 180 : 0); a.setYBodyRot(a.getYRot()); wear(a, k); p.level().addFreshEntity(a); if (r == 1) i++; }
            DevSix.put(p, new BlockPos(24, -60, 32), "exoarmors:suit_dock"); DevSix.put(p, new BlockPos(29, -60, 32), "exoarmors:nano_dock"); DevSix.put(p, new BlockPos(33, -60, 32), "exoarmors:jervis_server"); DevSix.put(p, new BlockPos(38, -60, 32), "exoarmors:fab_station"); look(p, 30.5, -59.2, 20.6, 0, 8); });
        shot(40, "a"); server(1, p -> look(p, 30.5, -58, 29.4, 180, 25)); shot(15, "b"); server(1, p -> look(p, 27, -58.4, 28.6, 0, 22)); shot(15, "c"); server(1, p -> look(p, 35.5, -58.6, 27.6, 0, 20)); shot(15, "d");
    }

    // ------------------------------------------------------------------ 208: cada armadura de frente e de perto
    static void fronts() {
        SuitType[] k = {SuitType.MK2, SuitType.MK25, SuitType.MK26, SuitType.MK3, SuitType.MK36, SuitType.MK4}; start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); p.serverLevel().setDayTime(6000); p.getAbilities().flying = true; p.onUpdateAbilities(); for (int i = 0; i < k.length; i++) { var a = new net.minecraft.world.entity.decoration.ArmorStand(p.level(), 26.5 + i * 3, -60, 26.5); a.setYRot(180); a.setYBodyRot(180); wear(a, k[i]); p.level().addFreshEntity(a); } }); at(2, () -> mc.options.hideGui = true);
        for (int i = 0; i < k.length; i++) { double x = 26.5 + i * 3; server(2, p -> look(p, x, -59.7, 23.9, 0, 14)); shot(i == 0 ? 40 : 12, k[i].id); if (i == 0) { server(1, p -> look(p, x + 1.6, -59.7, 24.2, 34, 14)); shot(12, "mk2_lado"); server(1, p -> look(p, x, -59.7, 29.1, 180, 14)); shot(12, "mk2_costas"); } }
    }

    // ------------------------------------------------------------------ 199: cabos
    static void cables() {
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); p.serverLevel().setDayTime(2000); int[] fe = {0, 4_000, 30_000, 100_000};
            for (int i = 0; i < 4; i++) { BlockPos a = new BlockPos(24, -60, 23 + i * 2); line(p, a, 6); if (fe[i] > 0) give(p, a, Direction.WEST, fe[i]); check("rede " + i + " guarda " + ExoGrid.held(p.serverLevel(), a), ExoGrid.held(p.serverLevel(), a) == fe[i]); }
            BlockPos c = new BlockPos(32, -60, 24); for (BlockPos b : List.of(c, c.east(), c.east(2), c.east().north(), c.east().south(), c.east().above(), c.east().above(2), c.east(2).above(2), c.east().above(2).south())) p.level().setBlock(b, Reg.CABLE.get().defaultBlockState(), 3); for (BlockPos b : BlockPos.betweenClosed(c.offset(-1, 0, -2), c.offset(4, 3, 3))) if (p.level().getBlockState(b).is(Reg.CABLE.get())) p.level().neighborChanged(b, Blocks.AIR, b); give(p, c, Direction.WEST, 60_000);
            look(p, 26.5, -57.6, 20.4, 0, 38); });
        shot(60, "a_cargas"); server(1, p -> look(p, 27, -59.3, 27.2, 20, 62)); shot(14, "b_emenda"); server(1, p -> look(p, 26, -59.2, 21.4, 10, 48)); shot(14, "c_emenda_vazia"); server(1, p -> look(p, 32.2, -58.8, 21.2, -20, 20)); shot(14, "d_cantos"); server(1, p -> look(p, 33.5, -56.5, 22, 0, 60)); shot(14, "e_cantos_cima"); server(1, p -> look(p, 26.5, -60, 26.2, 0, 41)); shot(40, "f_jade"); server(1, p -> look(p, 29.5, -60, 28.2, 0, 41)); shot(30, "f_jade_cheia");
        server(2, p -> { long[] v = ExoGrid.info(p.serverLevel(), new BlockPos(24, -60, 27)); check("mostrador por cabo: " + Arrays.toString(v), v[0] == 5_000 && v[1] == 100_000 / 6 && v[2] == 30_000); var e = p.serverLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, new BlockPos(24, -60, 27), null); check("sem lado, so a parte dele: " + e.getEnergyStored(), e.getEnergyStored() == 5_000); DevSix.wipe(p); });
        at(3, () -> { mc.options.enableVsync().set(false); mc.options.framerateLimit().set(260); }); server(3, DevCable::maze); server(5, p -> { for (var c : CELLS.values()) c.cap = c.have; p.getAbilities().flying = true; p.onUpdateAbilities(); look(p, 40, -46, 40, 0, 60); }); at(60, () -> ExoArmors.LOG.info("[DEVTEST] PERF 820 cabos vazios: {} fps", mc.getFps())); server(1, p -> { for (int i = 0; i < 20; i++) give(p, O.offset(0, 0, i * 2), Direction.UP, 100_000); }); at(60, () -> ExoArmors.LOG.info("[DEVTEST] PERF 820 cabos acesos: {} fps", mc.getFps())); server(1, p -> ExoArmors.LOG.info("[DEVTEST] guardado {}", ExoGrid.held(p.serverLevel(), O))); shot(3, "g_muitos");
    }

    // ------------------------------------------------------------------ 195
    static void looks() {
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); p.serverLevel().setDayTime(2000);
            for (int i = 0; i < 4; i++) for (int k = 0; k < 2; k++) { BlockPos b = G.offset(i * 2, 0, k * 5); p.level().setBlock(b, Reg.GENERATORS.get(i).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH), 3); var g = gen(p, b); if (k == 0) for (int f = 0; f <= i; f++) g.items.setStackInSlot(f, new ItemStack(Items.COAL_BLOCK, 64)); g.energy.set(k == 0 ? g.energy.getMaxEnergyStored() / 2 : 0); }
            for (int i = 0; i < 4; i++) { BlockPos b = G.offset(10, 0, i * 3); p.level().setBlock(b, Reg.GENERATORS.get(i).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.WEST), 3); for (int f = 0; f <= i; f++) gen(p, b).items.setStackInSlot(f, new ItemStack(Items.COAL_BLOCK, 64)); for (BlockPos c : List.of(b.north(), b.south(), b.east())) p.level().setBlock(c, Reg.CABLE.get().defaultBlockState(), 3); for (BlockPos c : List.of(b.north(), b.south(), b.east())) p.level().neighborChanged(c, Blocks.AIR, c); }
            look(p, 27.5, -60.2, 21, 0, 18); });
        shot(60, "a_todos"); server(1, p -> look(p, 25.3, -59.8, 22.9, -30, 28)); shot(12, "b_mk2"); server(1, p -> look(p, 27.2, -59.8, 22.6, -28, 26)); shot(12, "c_mk3"); server(1, p -> look(p, 29.3, -59.8, 22.6, -28, 26)); shot(12, "d_mk4"); shot(9, "e_mk4_depois");
        server(1, p -> look(p, 27.5, -59, 33, 180, 25)); shot(12, "f_costas"); server(1, p -> look(p, 27.5, -59.4, 26.4, 0, 28)); shot(12, "g_apagados"); server(1, p -> look(p, 31.6, -58.6, 29, -90, 25)); shot(12, "h_cabos"); server(1, p -> { p.serverLevel().setDayTime(18000); look(p, 27.5, -60.2, 21, 0, 18); }); shot(25, "i_noite"); server(1, p -> { p.serverLevel().setDayTime(2000); DevSix.wipe(p); for (int i = 0; i < 4; i++) p.level().setBlock(G.offset(i * 2, 3, 0), Reg.GENERATORS.get(i).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH), 3); look(p, 27.5, -60, 21.8, 0, -35); }); shot(20, "k_por_baixo"); server(1, p -> look(p, 28.5, -55.6, 23.9, 0, 70)); shot(12, "l_teto_mk3");
    }
}

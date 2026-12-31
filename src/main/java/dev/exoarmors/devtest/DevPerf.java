package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevNano.*;
import static dev.exoarmors.devtest.DevSix.*;
import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;

/** 70: quanto o mod pesa. Amostra as pilhas das duas threads principais e soma o que passa por dev.exoarmors. */
final class DevPerf {
    private static volatile boolean on; private static long f0, t0;
    private static final class Count { int all, ours; final Map<String, Integer> top = new HashMap<>(), leaf = new HashMap<>(); }
    private static final Count[] C = {new Count(), new Count()};
    private static void sampler(Thread render, Thread server) {
        Thread t = new Thread(() -> { while (true) { try { Thread.sleep(4); } catch (InterruptedException e) { return; } if (!on) continue; take(render, C[0]); take(server, C[1]); } }, "exo-perf"); t.setDaemon(true); t.start();
    }
    private static void take(Thread t, Count c) {
        StackTraceElement[] s = t.getStackTrace(); if (s.length == 0) return; for (StackTraceElement e : s) { String k = e.getMethodName(); if (k.equals("park") || k.equals("waitUntilNextTick") || k.contains("glfwSwapBuffers") || k.equals("limitDisplayFPS")) return; } synchronized (c) { c.all++; Set<String> seen = new HashSet<>(); for (StackTraceElement e : s) if (e.getClassName().startsWith("dev.exoarmors") && !e.getClassName().contains("devtest")) seen.add(e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1) + "." + e.getMethodName().replaceAll("lambda\\$(\\w+)\\$\\d+", "$1*")); if (!seen.isEmpty()) { c.ours++; seen.forEach(q -> c.top.merge(q, 1, Integer::sum));
            String in = seen.contains("Meshes.flush") ? "ENVIO" : seen.contains("Hud.paint") ? "HUD" : null; if (in != null) { String a = s[0].getClassName().replaceAll(".*[.]", "") + "." + s[0].getMethodName(), near = ""; for (StackTraceElement e : s) if (e.getClassName().startsWith("dev.exoarmors.client") && !e.getMethodName().matches("paint|render|module|small|text|right|fit|alpha")) { near = e.getMethodName().replaceAll("lambda\\$(\\w+)\\$\\d+", "$1*"); break; } c.leaf.merge(in + " " + near + " > " + a, 1, Integer::sum); if (in.equals("HUD")) c.leaf.merge("HUD " + near, 1, Integer::sum); else for (StackTraceElement e : s) if (e.getMethodName().matches("sortQuads|upload|_drawElements|setupRenderState|clearRenderState|draw|apply|build")) c.leaf.merge("ENVIO passa por " + e.getMethodName(), 1, Integer::sum); } } }
    }
    private static void begin() { at(1, () -> { for (Count c : C) synchronized (c) { c.all = c.ours = 0; c.top.clear(); c.leaf.clear(); } f0 = frames(); t0 = System.nanoTime(); on = true; }); }
    private static long count; private static long frames() { return count; }
    private static void end(String n) {
        at(120, () -> { on = false; double s = (System.nanoTime() - t0) / 1e9; ExoArmors.LOG.info("[DEVTEST] PERF {}: {} quadros/s; servidor {} ms por tick", n, Math.round((frames() - f0) / s), String.format(Locale.ROOT, "%.2f", mc.getSingleplayerServer().getAverageTickTimeNanos() / 1e6));
            for (int i = 0; i < 2; i++) { Count c = C[i]; synchronized (c) { StringBuilder b = new StringBuilder(); c.top.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(16).forEach(e -> b.append(String.format(Locale.ROOT, " %s %.1f%%;", e.getKey(), 100.0 * e.getValue() / Math.max(1, c.all)))); if (i == 0 && !c.leaf.isEmpty()) { StringBuilder d = new StringBuilder(); c.leaf.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(26).forEach(e -> d.append(String.format(Locale.ROOT, " %s %.1f%%;", e.getKey(), 100.0 * e.getValue() / Math.max(1, c.all)))); ExoArmors.LOG.info("[DEVTEST] PERF {} FOLHAS{}", n, d); } ExoArmors.LOG.info("[DEVTEST] PERF {} {}: mod em {}% das {} amostras:{}", n, i == 0 ? "tela" : "servidor", String.format(Locale.ROOT, "%.1f", 100.0 * c.ours / Math.max(1, c.all)), c.all, b); } } });
    }
    static void run() {
        base(true); server(1, p -> check("medicao completa", true));
    }
    /** Alterna com e sem as otimizacoes na mesma cena, para as duas pegarem o mesmo aquecimento. */
    private static final long[] F = new long[2], T = new long[2];
    private static void duel(String n) {
        at(1, () -> { F[0] = F[1] = T[0] = T[1] = 0; }); for (int i = 0; i < 6; i++) { int k = i % 2; at(6, () -> dev.exoarmors.client.Meshes.plain = k == 0); at(4, () -> { f0 = frames(); t0 = System.nanoTime(); }); at(34, () -> { F[k] += frames() - f0; T[k] += System.nanoTime() - t0; }); }
        at(1, () -> { dev.exoarmors.client.Meshes.plain = false; double a = F[0] * 1e9 / T[0], b = F[1] * 1e9 / T[1]; ExoArmors.LOG.info("[DEVTEST] DUELO {}: {} -> {} quadros/s ({}%)", n, Math.round(a), Math.round(b), Math.round(100 * b / a - 100)); });
    }
    static void versus() {
        base(false); at(40, () -> {}); duel("base"); server(1, p -> crowd(p)); at(40, () -> {}); duel("base e 16 armaduras"); server(1, p -> wear(p, SuitType.MK4)); at(110, () -> {}); duel("vestindo a MK4, com HUD");
        if (PART.equals("83")) { at(4, () -> DevFour.pack("bsl")); at(110, () -> check("shader ligado", dev.exoarmors.compat.ShaderSun.active())); duel("shader BSL"); shot(2, "bsl"); } server(1, p -> check("medicao completa", true));
    }
    private static void crowd(ServerPlayer p) { for (int i = 0; i < 16; i++) { ArmorStand a = new ArmorStand(p.level(), 26.5 + i * 1.5, -60, 21.5); a.setYRot(180); p.level().addFreshEntity(a); wear(a, new SuitType[]{SuitType.MK1, SuitType.MK2, SuitType.MK3, SuitType.MK4}[i % 4]); } }
    private static void base(boolean full) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> count++);
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); p.getAbilities().invulnerable = true; look(p, 37.5, -57, 14.5, 0, 14); }); at(20, () -> { mc.options.enableVsync().set(false); mc.options.framerateLimit().set(260); mc.getWindow().setFramerateLimit(260); sampler(Thread.currentThread(), mc.getSingleplayerServer().getRunningThread()); });
        if (full) { begin(); end("vazio"); }
        server(3, p -> { // base cheia: 3 linhas com bancada, estacao, servidor, doca MK3 e doca MK2, tudo por cabo
            for (int r = 0; r < 3; r++) { int z = 24 + r * 7; put(p, new BlockPos(24, -60, z), "exoarmors:exo_bench"); wire(p, new BlockPos(25, -60, z), new BlockPos(50, -60, z)); put(p, new BlockPos(28, -60, z + 1), "exoarmors:jervis_server"); put(p, new BlockPos(33, -60, z + 2), "exoarmors:fab_station"); put(p, new BlockPos(39, -60, z + 2), "exoarmors:nano_dock"); put(p, new BlockPos(45, -60, z + 2), "exoarmors:suit_dock"); put(p, new BlockPos(49, -60, z + 1), "exoarmors:suit_rack"); wire(p, new BlockPos(24, -60, z + 3), new BlockPos(26, -60, z + 3));
                var b = (BenchBlockEntity) p.level().getBlockEntity(new BlockPos(24, -60, z)); b.energy.set(200_000); p.setGameMode(GameType.CREATIVE); for (int i = 39; i <= 45; i += 6) { var d = (DockBlockEntity) p.level().getBlockEntity(new BlockPos(i, -60, z + 2)); d.display = true; d.energy.set(400_000); for (int k = 0; k < 4; k++) d.items.setStackInSlot(k, full(i == 39 ? SuitType.MK3 : SuitType.MK2, List.of(net.minecraft.world.item.ArmorItem.Type.HELMET, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS).get(k))); d.sync(); } p.setGameMode(GameType.SURVIVAL); }
            clean(p); });
        if (!full) return; at(40, () -> {}); begin(); end("base"); shot(2, "a_base");
        server(3, p -> { for (int i = 0; i < 16; i++) { ArmorStand a = new ArmorStand(p.level(), 26.5 + i * 1.5, -60, 21.5); a.setYRot(180); p.level().addFreshEntity(a); wear(a, new SuitType[]{SuitType.MK1, SuitType.MK2, SuitType.MK3, SuitType.MK4}[i % 4]); } }); at(40, () -> {}); begin(); end("base + 16 armaduras");
        server(3, p -> { wear(p, SuitType.MK4); }); at(40, () -> {}); begin(); end("vestindo a MK4, com HUD"); shot(2, "b_cheia"); server(1, p -> { SuitServer.input(p, Net.Key.THERMAL, true); }); at(20, () -> {}); begin(); end("visao termica"); server(1, p -> SuitServer.input(p, Net.Key.THERMAL, false));
    }
    // ------------------------------------------------------------------ 202: a Fabrica Exo, de perto e de longe
    private static boolean bare;
    static void fab() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> { count++; long t = System.nanoTime(); slow = Math.max(slow, t - mark); mark = t; });
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); put(p, new BlockPos(27, -60, 32), "exoarmors:fab_station"); put(p, new BlockPos(33, -60, 32), "exoarmors:fab_station"); p.level().setBlock(new BlockPos(33, -60, 32), p.level().getBlockState(new BlockPos(33, -60, 32)).setValue(FabBlock.TIER, 2), 3); put(p, new BlockPos(41, -60, 32), "exoarmors:suit_dock"); put(p, new BlockPos(47, -60, 32), "exoarmors:jervis_server"); put(p, new BlockPos(24, -60, 41), "exoarmors:nano_dock"); put(p, new BlockPos(30, -60, 41), "exoarmors:suit_rack"); put(p, new BlockPos(35, -60, 41), "exoarmors:exo_bench"); put(p, new BlockPos(40, -60, 41), "exoarmors:generator_mk4"); for (int x = 27; x < 34; x += 6) ((FabBlockEntity) p.level().getBlockEntity(new BlockPos(x, -60, 32))).energy.set(50_000); look(p, 30.5, -60, 21, 180, 0); });
        at(20, () -> { mc.getWindow().setWindowed(1600, 900); mc.options.enableVsync().set(false); mc.options.framerateLimit().set(260); mc.getWindow().setFramerateLimit(260); sampler(Thread.currentThread(), mc.getSingleplayerServer().getRunningThread()); }); at(50, () -> {}); gauge("de costas", 30, 0, true);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.client.event.RenderHighlightEvent.Block e) -> { if (bare) e.setCanceled(true); });
        Object[][] v = {{"fabrica MK1", 27.5, 27.5}, {"fabrica MK2", 33.5, 27.5}, {"doca MK1", 30.5, 38.}, {"bancada", 35.5, 38.}, {"gerador MK4", 40.5, 38.}}; server(1, p -> look(p, 27.5, -60, 27.5, 0, 12)); at(60, () -> {});
        for (Object[] k : v) { server(1, p -> look(p, (double) k[1], -60, (double) k[2], 0, 12)); at(8, () -> {}); for (int m = 0; m < 3; m++) { int n = m; at(1, () -> { bare = n == 1; mc.options.hideGui = n == 2; }); at(3, () -> {}); gauge(k[0] + new String[]{", completo", ", sem contorno", ", sem contorno nem Jade"}[m], 22, 0, false); } at(1, () -> bare = mc.options.hideGui = false); shot(2, ((String) k[0]).replace(' ', '_')); }
        server(1, p -> check("medicao completa", true));
    }
    // ------------------------------------------------------------------ 180 e 181: as novidades da 1.3, cada uma contra a mesma cena sem ela
    private static final List<String> ROWS = new ArrayList<>(); private static double before;
    /** Mede n ticks; spin gira a camera, como quem olha em volta. */
    private static void gauge(String n, int ticks, float spin, boolean ref) {
        at(1, () -> { for (Count c : C) synchronized (c) { c.all = c.ours = 0; c.top.clear(); c.leaf.clear(); } f0 = frames(); t0 = System.nanoTime(); slow = 0; mark = t0; on = true; }); for (int i = 0; i < ticks; i++) at(1, () -> { if (spin != 0) mc.player.setYRot(mc.player.getYRot() + spin); });
        at(1, () -> { on = false; double s = (System.nanoTime() - t0) / 1e9, fps = (frames() - f0) / s; if (ref) before = fps; String r = String.format(Locale.ROOT, "%-34s %4.0f q/s (%+.2f ms por quadro)  pior quadro %.0f ms  mod: tela %.1f%%, servidor %.1f%% de %.2f ms", n, fps, 1000 / fps - 1000 / before, slow / 1e6, 100. * C[0].ours / Math.max(1, C[0].all), 100. * C[1].ours / Math.max(1, C[1].all), mc.getSingleplayerServer().getAverageTickTimeNanos() / 1e6); ROWS.add(r); ExoArmors.LOG.info("[DEVTEST] PERF {}", r);
            for (int i = 0; i < 2; i++) { Count c = C[i]; synchronized (c) { StringBuilder b = new StringBuilder(); c.top.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(9).forEach(e -> b.append(String.format(Locale.ROOT, " %s %.1f%%;", e.getKey(), 100.0 * e.getValue() / Math.max(1, c.all)))); if (c.ours > 0) ExoArmors.LOG.info("[DEVTEST] PERF    {}:{}", i == 0 ? "tela" : "servidor", b); } } });
    }
    private static long slow, mark;
    private static void box(ServerPlayer p, int x0, int y0, int z0, int x1, int y1, int z1, net.minecraft.world.level.block.Block b) { for (BlockPos q : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) p.level().setBlock(q, b.defaultBlockState(), 2); }
    private static void key(boolean up, boolean sprint) { mc.options.keyUp.setDown(up); mc.options.keySprint.setDown(sprint); }
    static void fresh() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> { count++; long t = System.nanoTime(); slow = Math.max(slow, t - mark); mark = t; });
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); p.getAbilities().invulnerable = true; p.onUpdateAbilities(); wear(p, null); look(p, 37.5, -57, 14.5, 0, 14); }); at(20, () -> { mc.options.enableVsync().set(false); mc.options.framerateLimit().set(260); mc.getWindow().setFramerateLimit(260); sampler(Thread.currentThread(), mc.getSingleplayerServer().getRunningThread()); }); at(60, () -> {});
        // 16 armaduras especialistas paradas
        gauge("cena vazia", 50, 0, true); server(1, p -> { for (int i = 0; i < 16; i++) { ArmorStand a = new ArmorStand(p.level(), 26.5 + i * 1.5, -60, 21.5); a.setYRot(180); p.level().addFreshEntity(a); wear(a, new SuitType[]{SuitType.MK15, SuitType.MK26, SuitType.MK36, SuitType.MK25}[i % 4]); } }); at(30, () -> {}); gauge("16 especialistas em suportes", 50, 0, false); shot(1, "p0_especialistas"); server(1, p -> { int i = 0; for (ArmorStand a : p.level().getEntitiesOfClass(ArmorStand.class, p.getBoundingBox().inflate(60))) wear(a, new SuitType[]{SuitType.MK1, SuitType.MK2, SuitType.MK3, SuitType.MK4}[i++ % 4]); }); at(30, () -> {}); gauge("16 das antigas, para comparar", 50, 0, false); server(1, p -> p.level().getEntitiesOfClass(ArmorStand.class, p.getBoundingBox().inflate(60)).forEach(Entity::discard));
        // lanterna da Toupeira num tunel, girando
        server(2, p -> { p.serverLevel().setDayTime(18000); box(p, 20, -60, 30, 54, -48, 64, net.minecraft.world.level.block.Blocks.STONE); box(p, 24, -58, 34, 50, -51, 60, net.minecraft.world.level.block.Blocks.CAVE_AIR); wear(p, SuitType.MK15); look(p, 37.5, -58, 47.5, 0, 4); }); at(110, () -> {}); gauge("MK1.5 na caverna", 50, 7, true); server(1, p -> SuitServer.input(p, Net.Key.LAMP, true)); at(10, () -> {}); gauge("MK1.5, lanterna girando", 50, 7, false); shot(1, "p1_lanterna"); server(1, p -> SuitServer.input(p, Net.Key.LAMP, true)); at(6, () -> {});
        server(2, p -> { wear(p, SuitType.MK26); }); at(60, () -> {}); gauge("MK2.6 na caverna", 50, 7, true); server(1, p -> SuitServer.input(p, Net.Key.LAMP, true)); at(10, () -> {}); gauge("MK2.6, lanterna girando", 50, 7, false); shot(1, "p2_lanterna_azul"); server(1, p -> { SuitServer.input(p, Net.Key.LAMP, true); p.serverLevel().setDayTime(6000); });
        // DeepSea nadando com sonar
        server(2, p -> { box(p, 20, -60, 30, 54, -48, 64, net.minecraft.world.level.block.Blocks.WATER); for (int i = 0; i < 24; i++) { double x = 24.5 + i % 6 * 4, y = -56 + i % 3 * 2, z = 36.5 + i / 6 * 6; if (i % 2 == 0) mob(p, EntityType.COD, x, y, z).setNoAi(true); else mob(p, EntityType.DROWNED, x, y, z).setNoAi(true); } look(p, 37.5, -55, 31.5, 0, 0); }); at(40, () -> {}); gauge("MK2.6 parada na agua, 24 seres", 40, 0, true); at(1, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); key(true, true); }); gauge("MK2.6 nadando, com bolhas", 40, 3, false); at(1, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); key(false, false); }); server(1, p -> { SuitServer.input(p, Net.Key.SONAR, true); look(p, 37.5, -55, 31.5, 0, 0); }); gauge("MK2.6, sonar intermitente", 60, 0, false); shot(1, "p3_sonar"); server(1, p -> { SuitServer.input(p, Net.Key.SONAR, true); p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(60)).forEach(Entity::discard); box(p, 20, -60, 30, 54, -48, 64, net.minecraft.world.level.block.Blocks.AIR); });
        // Operaria: previa grande e abelhas
        server(2, p -> { wear(p, SuitType.MK36); p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 64)); for (int i = 1; i < 9; i++) p.getInventory().setItem(i, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 64)); p.getInventory().selected = 0; look(p, 37.5, -60, 34.5, 0, 6); }); at(70, () -> { dev.exoarmors.client.HiveClient.mode = Hive.COPY; }); gauge("MK3.6, com HUD", 50, 0, true); server(1, p -> { box(p, 34, -60, 44, 41, -57, 51, net.minecraft.world.level.block.Blocks.STONE_BRICKS); });
        at(4, () -> plan(new BlockPos(34, -60, 44), new BlockPos(41, -57, 51))); at(6, () -> {}); gauge("MK3.6, previa de 256 blocos", 50, 0, false); shot(1, "p4_previa"); at(1, () -> { dev.exoarmors.client.HiveClient.mode = Hive.BUILD; }); server(1, p -> { box(p, 34, -60, 44, 41, -57, 51, net.minecraft.world.level.block.Blocks.AIR); Hive.ask(p, Hive.BUILD, new BlockPos(30, -60, 44), new BlockPos(45, -60, 51), 0, false); }); at(6, () -> {}); gauge("MK3.6, quatro abelhas na obra", 50, 0, false); shot(1, "p5_abelhas");
        // tirolesas
        server(2, p -> { Hive.ask(p, Hive.STOP, BlockPos.ZERO, BlockPos.ZERO, 0, false); wear(p, SuitType.MK15); box(p, 30, -60, 60, 45, -54, 60, net.minecraft.world.level.block.Blocks.STONE); look(p, 37.5, -60, 34.5, 0, -2); }); at(70, () -> {}); gauge("MK1.5 a ceu aberto", 40, 0, true); server(1, p -> { for (int i = -1; i <= 1; i++) { look(p, 37.5 + i * 3, -60, 36.5, 0, -8); p.setOnGround(true); dev.exoarmors.entity.ZiplineEntity.fire(p); } look(p, 37.5, -60, 32.5, 0, -2); }); at(20, () -> {}); gauge("tres tirolesas", 40, 0, false); shot(1, "p6_tirolesas");
        server(1, p -> check("medicao completa", true)); at(1, () -> ROWS.forEach(r -> ExoArmors.LOG.info("[DEVTEST] QUADRO {}", r)));
    }
    /** Copia como o jogador faria e entra no modo de colar. */
    private static void plan(BlockPos a, BlockPos b) { try { Class<?> k = dev.exoarmors.client.HiveClient.class; var f = k.getDeclaredField("print"); f.setAccessible(true); f.set(null, Hive.read(mc.level, a, b)); dev.exoarmors.client.HiveClient.mode = Hive.PASTE; net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Net.Build(Hive.COPY, a, b, 0, false)); } catch (Exception e) { ExoArmors.LOG.error("[DEVTEST] FAIL previa", e); } }

    /** 182 e 183: as duas lanternas em cada pacote de shaders. */
    static void lamps() {
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); p.getAbilities().invulnerable = true; p.onUpdateAbilities(); p.serverLevel().setDayTime(18000); box(p, 20, -60, 30, 54, -48, 64, net.minecraft.world.level.block.Blocks.STONE); box(p, 30, -58, 34, 44, -52, 60, net.minecraft.world.level.block.Blocks.CAVE_AIR); box(p, 20, -60, 0, 54, -48, 22, net.minecraft.world.level.block.Blocks.STONE); box(p, 24, -58, 2, 50, -50, 20, net.minecraft.world.level.block.Blocks.WATER); });
        String[] packs = PART.equals("182") ? new String[]{"photon", "bsl", "reimagined"} : new String[]{"unbound", "solas", "bliss"};
        for (String n : packs) { at(2, () -> DevFour.pack(n)); server(4, p -> { wear(p, SuitType.MK15); if (!Suit.state(p).has(dev.exoarmors.data.SuitState.LAMP)) SuitServer.input(p, Net.Key.LAMP, true); look(p, 37.5, -58, 38.5, 0, 6); }); shot(100, n + "_a_mk15"); at(1, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); DevTest.side(mc.player.position().add(5, 1.4, 4), 90); }); shot(6, n + "_b_mk15_fora"); at(1, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.setCameraEntity(mc.player); });
            server(1, p -> { wear(p, SuitType.MK26); if (!Suit.state(p).has(dev.exoarmors.data.SuitState.LAMP)) SuitServer.input(p, Net.Key.LAMP, true); look(p, 37.5, -58, 38.5, 0, 6); }); shot(60, n + "_c_mk26"); at(1, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); DevTest.side(mc.player.position().add(5, 1.4, 4), 90); }); shot(6, n + "_d_mk26_fora"); at(1, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.setCameraEntity(mc.player); }); server(1, p -> look(p, 37.5, -56, 5.5, 0, 8)); shot(30, n + "_e_mk26_agua"); }
        server(1, p -> check("fotos feitas", true));
    }
    private DevPerf() {}
}

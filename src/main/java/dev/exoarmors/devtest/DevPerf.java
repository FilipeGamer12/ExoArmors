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
    private DevPerf() {}
}

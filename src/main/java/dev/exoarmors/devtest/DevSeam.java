package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevNano.*;
import static dev.exoarmors.devtest.DevSix.*;
import static dev.exoarmors.devtest.DevTest.*;

import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** 203: procura faces do Cabo Exo no mesmo plano de outra (as que piscam), com cabos em volta de cada maquina. */
final class DevSeam {
    /** Uma face reta: eixo, sentido, plano e retangulo nos outros dois eixos, em pixels. */
    private record Flat(int axis, boolean up, float at, float a0, float a1, float b0, float b1, String who) {}
    /** Algum ponto da parte comum fica fora dos blocos do proprio cabo? O que esta enterrado nao aparece. */
    private static boolean seen(Flat a, Flat b, List<float[]> solid) { float a0 = Math.max(a.a0, b.a0), a1 = Math.min(a.a1, b.a1), b0 = Math.max(a.b0, b.b0), b1 = Math.min(a.b1, b.b1); int x = a.axis, u = (x + 1) % 3, w = (x + 2) % 3; for (int i = 0; i < 9; i++) for (int j = 0; j < 9; j++) { float[] p = new float[3]; p[x] = a.at + (a.up ? .04f : -.04f); p[u] = a0 + (a1 - a0) * (i + .5f) / 9; p[w] = b0 + (b1 - b0) * (j + .5f) / 9; if (solid.stream().noneMatch(k -> p[0] > k[0] && p[1] > k[1] && p[2] > k[2] && p[0] < k[3] && p[1] < k[4] && p[2] < k[5])) return true; } return false; }
    private static final String[] IDS = {"suit_rack", "suit_dock", "nano_dock", "exo_bench", "jervis_server", "fab_station", "steam_generator", "generator_mk2", "generator_mk3", "generator_mk4", "cell"};
    private static void add(List<Flat> l, float[] v, String who) {
        float ux = v[3] - v[0], uy = v[4] - v[1], uz = v[5] - v[2], wx = v[6] - v[3], wy = v[7] - v[4], wz = v[8] - v[5]; float[] n = {uy * wz - uz * wy, uz * wx - ux * wz, ux * wy - uy * wx}; float len = (float) Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]); if (len < 1e-6) return;
        for (int x = 0; x < 3; x++) if (Math.abs(n[x]) / len > .9999f) { int a = (x + 1) % 3, b = (x + 2) % 3; float[] r = {99999, -99999, 99999, -99999}; for (int i = 0; i < 4; i++) { r[0] = Math.min(r[0], v[i * 3 + a]); r[1] = Math.max(r[1], v[i * 3 + a]); r[2] = Math.min(r[2], v[i * 3 + b]); r[3] = Math.max(r[3], v[i * 3 + b]); } l.add(new Flat(x, n[x] > 0, v[x], r[0], r[1], r[2], r[3], who)); }
    }
    private static List<Flat> model(BlockPos p, BlockPos o) {
        List<Flat> l = new ArrayList<>(); BlockState s = mc.level.getBlockState(p); if (s.isAir() || s.getRenderShape() != RenderShape.MODEL) return l; var m = mc.getBlockRenderer().getBlockModel(s); var d = m.getModelData(mc.level, p, s, mc.level.getModelData(p)); List<BakedQuad> q = new ArrayList<>(); for (Direction f : Direction.values()) q.addAll(m.getQuads(s, f, RandomSource.create(42), d, null)); q.addAll(m.getQuads(s, null, RandomSource.create(42), d, null));
        for (BakedQuad b : q) { float[] v = new float[12]; int[] k = b.getVertices(); int w = k.length / 4; for (int i = 0; i < 4; i++) { v[i * 3] = Float.intBitsToFloat(k[i * w]) * 16 + (p.getX() - o.getX()) * 16; v[i * 3 + 1] = Float.intBitsToFloat(k[i * w + 1]) * 16 + (p.getY() - o.getY()) * 16; v[i * 3 + 2] = Float.intBitsToFloat(k[i * w + 2]) * 16 + (p.getZ() - o.getZ()) * 16; } add(l, v, s.getBlock().getDescriptionId().replaceAll(".*[.]", "") + ":" + b.getSprite().contents().name().getPath().replace("block/", "")); }
        return l;
    }
    /** As faces que o desenhista da maquina manda. */
    private static List<Flat> drawn(net.minecraft.world.level.block.entity.BlockEntity be, BlockPos o) {
        List<Flat> l = new ArrayList<>(); var r = mc.getBlockEntityRenderDispatcher().getRenderer(be); if (r == null) return l; PoseStack ps = new PoseStack(); ps.scale(16, 16, 16); BlockPos p = be.getBlockPos().subtract(o); ps.translate(p.getX(), p.getY(), p.getZ());
        MultiBufferSource buf = t -> new VertexConsumer() {
            private int n; private float[] v = new float[12];
            @Override public VertexConsumer addVertex(float x, float y, float z) { v[n * 3] = x; v[n * 3 + 1] = y; v[n * 3 + 2] = z; if (++n == 4) { n = 0; if (t.mode() == VertexFormat.Mode.QUADS && !t.toString().contains("eyes")) add(l, v, "maquina " + be.getClass().getSimpleName()); } return this; }
            @Override public VertexConsumer setColor(int a, int b, int c, int d) { return this; } @Override public VertexConsumer setUv(float u, float w) { return this; } @Override public VertexConsumer setUv1(int u, int w) { return this; } @Override public VertexConsumer setUv2(int u, int w) { return this; } @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        };
        try { r.render(be, 0, ps, buf, 0, 0); } catch (RuntimeException e) { ExoArmors.LOG.info("[DEVTEST] sem desenho {}: {}", be, e.toString()); } return l;
    }
    private static void scan(String id, BlockPos c) {
        Map<String, Integer> bad = new TreeMap<>(); int cables = 0; List<Flat> machine = new ArrayList<>(); for (BlockPos b : BlockPos.betweenClosed(c.offset(-1, 0, -1), c.offset(1, 4, 1))) { var be = mc.level.getBlockEntity(b); if (be != null && !(be instanceof CableBlockEntity) && !(be instanceof PartBlockEntity)) machine.addAll(drawn(be, BlockPos.ZERO)); } for (BlockPos q : BlockPos.betweenClosed(c.offset(-4, -3, -4), c.offset(4, 6, 4))) {
            BlockPos p = q.immutable(); if (!(mc.level.getBlockState(p).getBlock() instanceof CableBlock)) continue; cables++; List<Flat> own = model(p, p), all = new ArrayList<>(own); for (Direction d : Direction.values()) all.addAll(model(p.relative(d), p)); float[] o = {p.getX() * 16, p.getY() * 16, p.getZ() * 16}; for (Flat f : machine) { int x = f.axis, a = (x + 1) % 3, b = (x + 2) % 3; Flat g = new Flat(x, f.up, f.at - o[x], f.a0 - o[a], f.a1 - o[a], f.b0 - o[b], f.b1 - o[b], f.who); if (g.at > -20 && g.at < 36 && g.a1 > -20 && g.a0 < 36 && g.b1 > -20 && g.b0 < 36) all.add(g); }
            List<float[]> solid = new ArrayList<>(); List<Flat> ex = own.stream().filter(f -> !f.who.endsWith("exo_cable") && !f.who.endsWith(":cable") && !f.who.endsWith(":cable_core")).toList(); for (int i = 0; i + 5 < ex.size(); i += 6) { float[] k = {99, 99, 99, -99, -99, -99}; for (int j = i; j < i + 6; j++) { int x = ex.get(j).axis; k[x] = Math.min(k[x], ex.get(j).at); k[x + 3] = Math.max(k[x + 3], ex.get(j).at); } solid.add(k); } solid.add(new float[]{5.1f, 5.1f, 5.1f, 10.9f, 10.9f, 10.9f});
            for (int i = 0; i < own.size(); i++) for (int j = i + 1; j < all.size(); j++) { Flat a = own.get(i), b = all.get(j); if (a.axis != b.axis || a.up != b.up || Math.abs(a.at - b.at) > .03f) continue; float x = Math.min(a.a1, b.a1) - Math.max(a.a0, b.a0), y = Math.min(a.b1, b.b1) - Math.max(a.b0, b.b0); if (x < .05f || y < .05f || !seen(a, b, solid)) continue; bad.merge(a.who + " x " + b.who + " " + "xyz".charAt(a.axis) + (a.up ? "+" : "-") + String.format(Locale.ROOT, " plano %.2f/%.2f area %.1fx%.1f", a.at, b.at, x, y), 1, Integer::sum); }
        }
        int k = cables; check(id + ": " + k + " cabos, " + bad.values().stream().mapToInt(i -> i).sum() + " faces no mesmo plano", k > 0 && bad.isEmpty()); bad.entrySet().stream().limit(14).forEach(e -> ExoArmors.LOG.info("[DEVTEST]    {}x {}", e.getValue(), e.getKey()));
    }
    static void run() {
        BlockPos c = new BlockPos(34, -57, 32); start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities(); look(p, 34.5, -56, 26, 0, 20); });
        for (String id : List.of(IDS).subList(PART.equals("203") ? 0 : 5, PART.equals("203") ? 5 : IDS.length)) for (Direction f : id.equals("suit_rack") || id.equals("exo_bench") || id.equals("fab_station") ? List.of(Direction.NORTH, Direction.EAST) : List.of(Direction.NORTH)) {
            server(1, p -> { DevSix.wipe(p); if (id.equals("cell")) DevCable.cell(p, c, Blocks.IRON_BLOCK, 0, 1000); else { put(p, c, "exoarmors:" + id); if (f != Direction.NORTH) { DevSix.wipe(p); Block k = Reg.CABLE.get(); for (var b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString().equals("exoarmors:" + id)) k = b; BlockState s = k.defaultBlockState().setValue(MachineBlock.FACING, f); p.level().setBlock(c, s, 3); k.setPlacedBy(p.level(), c, s, p, new net.minecraft.world.item.ItemStack(k)); } }
                Set<BlockPos> body = new HashSet<>(); for (BlockPos b : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(3, 4, 3))) if (!p.level().getBlockState(b).isAir()) body.add(b.immutable()); List<BlockPos> put = new ArrayList<>(); for (BlockPos b : body) for (Direction d : Direction.values()) if (p.level().getBlockState(b.relative(d)).isAir()) { p.level().setBlock(b.relative(d), Reg.CABLE.get().defaultBlockState(), 3); put.add(b.relative(d)); } for (BlockPos b : put) p.level().neighborChanged(b, Blocks.AIR, b); });
            at(7, () -> scan(id + " " + f, c)); shot(4, id + "_" + f.getName());
        }
        if (!PART.equals("204")) return; // de perto, os dois casos relatados
        server(2, p -> { DevSix.wipe(p); put(p, new BlockPos(26, -60, 30), "exoarmors:suit_rack"); put(p, new BlockPos(32, -60, 30), "exoarmors:exo_bench"); put(p, new BlockPos(38, -60, 30), "exoarmors:suit_dock"); put(p, new BlockPos(44, -60, 30), "exoarmors:generator_mk2"); mc.execute(() -> mc.options.hideGui = true); for (int x : new int[]{26, 32, 38, 44}) { int w = x == 38 ? 2 : 1; for (BlockPos b : List.of(new BlockPos(x - w, -60, 30), new BlockPos(x, -60, 30 + w))) p.level().setBlock(b, Reg.CABLE.get().defaultBlockState(), 3); for (BlockPos b : List.of(new BlockPos(x - w, -60, 30), new BlockPos(x, -60, 30 + w))) p.level().neighborChanged(b, Blocks.AIR, b); } });
        for (int x : new int[]{26, 32, 38, 44}) { int w = x == 38 ? 1 : 0; server(2, p -> look(p, x - .3 - w, -61, 28.9, 25, 28)); shot(12, "p_frente_" + x); server(1, p -> look(p, x - 1.2 - w, -60.6, 32.4 + w, 205, 25)); shot(12, "p_costas_" + x); }
        at(3, () -> { });
    }
}

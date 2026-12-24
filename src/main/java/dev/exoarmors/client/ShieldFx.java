package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Casulo de energia: malha geodesica de hexagonos que se ergue dos pes e ondula onde leva impacto. */
final class ShieldFx {
    /** Para desenhar, use Energy.to: com shaders o destino e outro. */
    static final RenderType ENERGY = RenderType.create("exoarmors_energy", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true,
            RenderType.CompositeState.builder().setShaderState(RenderStateShard.POSITION_COLOR_SHADER).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL).setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(false));

    record Tile(Vec3 n, Vec3[] c, float phase) {}
    record Hit(Vec3 dir, float age) {}
    private static final List<Tile> TILES = build();

    /** Dual de um icosaedro subdividido: 150 hexagonos e 12 pentagonos. */
    private static List<Tile> build() {
        double g = (1 + Math.sqrt(5)) / 2;
        List<Vec3> v = new ArrayList<>();
        for (double[] p : new double[][]{{-1, g, 0}, {1, g, 0}, {-1, -g, 0}, {1, -g, 0}, {0, -1, g}, {0, 1, g}, {0, -1, -g}, {0, 1, -g}, {g, 0, -1}, {g, 0, 1}, {-g, 0, -1}, {-g, 0, 1}}) v.add(new Vec3(p[0], p[1], p[2]).normalize());
        List<int[]> f = new ArrayList<>(List.of(new int[][]{{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8}, {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}}));
        for (int k = 0; k < 2; k++) {
            Map<Long, Integer> mid = new HashMap<>(); List<int[]> n = new ArrayList<>();
            for (int[] t : f) {
                int[] m = new int[3];
                for (int i = 0; i < 3; i++) {
                    int a = Math.min(t[i], t[(i + 1) % 3]), b = Math.max(t[i], t[(i + 1) % 3]);
                    m[i] = mid.computeIfAbsent((long) a << 32 | b, q -> { v.add(v.get(a).add(v.get(b)).normalize()); return v.size() - 1; });
                }
                n.add(new int[]{t[0], m[0], m[2]}); n.add(new int[]{t[1], m[1], m[0]}); n.add(new int[]{t[2], m[2], m[1]}); n.add(m);
            }
            f = n;
        }
        List<Tile> out = new ArrayList<>();
        for (int i = 0; i < v.size(); i++) {
            Vec3 n = v.get(i), up = Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), x = up.cross(n).normalize(), y = n.cross(x);
            List<Vec3> c = new ArrayList<>();
            for (int[] t : f) if (t[0] == i || t[1] == i || t[2] == i) c.add(v.get(t[0]).add(v.get(t[1])).add(v.get(t[2])).normalize());
            c.sort(Comparator.comparingDouble(q -> Math.atan2(q.dot(y), q.dot(x))));
            out.add(new Tile(n, c.toArray(Vec3[]::new), (i * 137) % 97));
        }
        return out;
    }

    static void render(PoseStack ps, MultiBufferSource buf, Vec3 eyeDir, float power, float age, int rgb, List<Hit> hits, float strength, float burst) {
        VertexConsumer vc = Energy.to(buf);
        var m = ps.last().pose();
        float rx = 1.02f, ry = 1.32f;
        for (Tile t : TILES) {
            float h = (float) (t.n.y * .5 + .5), on = Mth.clamp((power * 1.35f - h) / .3f, 0, 1);
            if (on <= 0) continue;
            float front = on < 1 ? 1 - Math.abs(on * 2 - 1) : 0; // linha brilhante subindo durante a ativacao
            float fres = 1 - (float) Math.abs(t.n.dot(eyeDir)), wave = 0;
            for (Hit k : hits) {
                float ang = (float) Math.acos(Mth.clamp(t.n.dot(k.dir), -1, 1)), d = ang - k.age * .16f;
                wave += (float) Math.exp(-d * d / .035) * Math.max(0, 1 - k.age / 18) + (float) Math.exp(-ang * ang / .1) * Math.max(0, 1 - k.age / 9);
            }
            wave = Math.min(1.4f, wave);
            float breathe = .5f + .5f * Mth.sin(age * .07f + t.phase);
            float edge = on * strength * (.13f + .55f * fres * fres + .05f * breathe) + wave * .85f + front * .7f * strength;
            float fill = on * strength * (.015f + .13f * fres * fres * fres + .025f * breathe * breathe) + wave * .3f + front * .25f * strength;
            int col = mixWhite(rgb, Math.min(1, wave * .6f + front * .4f));
            float r = 1 + .05f * wave + .12f * (1 - on), keep = 1;
            if (burst > 0) { // quebrado: cada placa voa para fora, encolhe e se apaga
                float own = Mth.clamp(burst * (1 + (t.phase % 7) / 9f), 0, 1); r += own * (.35f + (t.phase % 5) * .16f); keep = 1 - own;
                edge = Math.min(1, .9f * keep); fill = .3f * keep * keep; col = mixWhite(rgb, keep * .7f);
            }
            int n = t.c.length;
            for (int i = 0; i < n; i++) {
                Vec3 a = keep < 1 ? lerp(t.n, t.c[i], keep) : t.c[i], b = keep < 1 ? lerp(t.n, t.c[(i + 1) % n], keep) : t.c[(i + 1) % n];
                quad(vc, m, lerp(t.n, a, .97), lerp(t.n, b, .97), lerp(t.n, b, .87), lerp(t.n, a, .87), rx * r, ry * r, col, edge);
                quad(vc, m, lerp(t.n, a, .87), lerp(t.n, b, .87), t.n, t.n, rx * r, ry * r, col, fill);
            }
        }
    }
    private static Vec3 lerp(Vec3 n, Vec3 c, double k) { return n.lerp(c, k); }
    static int mixWhite(int c, float k) { return (int) Mth.lerp(k, c >> 16 & 255, 255) << 16 | (int) Mth.lerp(k, c >> 8 & 255, 255) << 8 | (int) Mth.lerp(k, c & 255, 255); }
    private static void quad(VertexConsumer v, org.joml.Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float rx, float ry, int rgb, float al) {
        int col = (int) (255 * Mth.clamp(al, 0, 1)) << 24 | rgb;
        for (Vec3 p : new Vec3[]{a, b, c, d}) v.addVertex(m, (float) p.x * rx, (float) p.y * ry, (float) p.z * rx).setColor(col);
    }
    // ---- luz suave: faixas e discos virados para a camera, com borda que some
    // A origem do espaco e a camera, entao "para a camera" e simplesmente -posicao.
    private static final org.joml.Matrix4f ID = new org.joml.Matrix4f();
    private static Vec3 at(PoseStack ps) { var m = ps.last().pose(); return new Vec3(m.m30(), m.m31(), m.m32()); }
    private static void v(VertexConsumer b, Vec3 p, int rgb, float a) { b.addVertex(ID, (float) p.x, (float) p.y, (float) p.z).setColor((int) (255 * Mth.clamp(a, 0, 1)) << 24 | rgb); }
    static void ribbon(VertexConsumer b, Vec3 from, Vec3 to, float w0, float w1, int rgb, float a0, float a1) {
        Vec3 d = to.subtract(from); int n = Math.max(1, (int) (d.length() / 3)); Vec3 prev = null, ps = null; float pa = 0;
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n; Vec3 c = from.add(d.scale(k)), s = d.cross(c).normalize().scale(Mth.lerp(k, w0, w1)); float a = Mth.lerp(k, a0, a1);
            if (prev != null) { if (s.dot(ps) < 0) s = s.scale(-1);
                v(b, prev.subtract(ps), rgb, 0); v(b, prev, rgb, pa); v(b, c, rgb, a); v(b, c.subtract(s), rgb, 0);
                v(b, prev, rgb, pa); v(b, prev.add(ps), rgb, 0); v(b, c.add(s), rgb, 0); v(b, c, rgb, a); }
            prev = c; ps = s; pa = a;
        }
    }
    static void disc(VertexConsumer b, Vec3 c, float r, int rgb, float a) {
        Vec3 n = c.normalize(), x = (Math.abs(n.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(n).normalize().scale(r), y = n.cross(x);
        for (int i = 0; i < 16; i += 2) { v(b, c, rgb, a); for (int j = 0; j < 3; j++) { double t = (i + j) * Math.PI / 8; v(b, c.add(x.scale(Math.cos(t))).add(y.scale(Math.sin(t))), rgb, 0); } }
    }
    /** Esfera de luz na posicao atual do PoseStack: halo colorido e nucleo branco. */
    static void orb(PoseStack ps, MultiBufferSource buf, float r, int rgb, float a) {
        VertexConsumer b = Energy.to(buf); Vec3 c = at(ps);
        disc(b, c, r * 2.8f, rgb, a * .55f); disc(b, c, r * 1.7f, mixWhite(rgb, .35f), a * .8f); disc(b, c, r, 0xFFFFFF, a); disc(b, c, r * .7f, 0xFFFFFF, a);
    }
    /** Traco de laser centrado na posicao atual, ao longo de dir. */
    static void bolt(PoseStack ps, MultiBufferSource buf, Vec3 dir, float half, float w, int rgb) {
        VertexConsumer b = Energy.to(buf); Vec3 c = at(ps), d = dir.scale(half), a = c.subtract(d), z = c.add(d), a2 = c.subtract(d.scale(1.25)), z2 = c.add(d.scale(1.12));
        ribbon(b, a2, c, w * 2, w * 4.5f, rgb, 0, .6f); ribbon(b, c, z2, w * 4.5f, w * 3, rgb, .6f, .3f);
        ribbon(b, a, z, w * 1.8f, w * 2, mixWhite(rgb, .25f), 0, 1); ribbon(b, a, z, w * .8f, w, 0xFFFFFF, 0, 1); ribbon(b, a, z, w * .6f, w * .8f, 0xFFFFFF, 0, 1);
    }
    /** Luz subindo de uma abertura no piso (coordenadas do modelo da doca, em unidades). */
    static void glowWell(PoseStack ps, MultiBufferSource buf, float x, float z, float hx, float hz, float h, int rgb, float a) {
        VertexConsumer b = Energy.to(buf); var m = ps.last().pose(); int c0 = (int) (255 * Mth.clamp(a, 0, 1)) << 24 | rgb;
        float[][] e = {{-hx, -hz, hx, -hz}, {hx, -hz, hx, hz}, {hx, hz, -hx, hz}, {-hx, hz, -hx, -hz}};
        for (float[] q : e) {
            b.addVertex(m, (x + q[0]) / 16, .2f, (z + q[1]) / 16).setColor(c0); b.addVertex(m, (x + q[2]) / 16, .2f, (z + q[3]) / 16).setColor(c0);
            b.addVertex(m, (x + q[2] * 1.12f) / 16, -h / 16, (z + q[3] * 1.12f) / 16).setColor(rgb); b.addVertex(m, (x + q[0] * 1.12f) / 16, -h / 16, (z + q[1] * 1.12f) / 16).setColor(rgb);
        }
    }
    /** Rastro que se desfaz atras de algo em movimento. */
    static void trail(PoseStack ps, MultiBufferSource buf, Vec3 back, float w, int rgb, float a) {
        VertexConsumer b = Energy.to(buf); Vec3 c = at(ps); ribbon(b, c, c.add(back), w * 2.4f, w * .5f, rgb, a * .6f, 0); ribbon(b, c, c.add(back.scale(.6)), w, w * .2f, mixWhite(rgb, .6f), a, 0);
    }
    private ShieldFx() {}
}

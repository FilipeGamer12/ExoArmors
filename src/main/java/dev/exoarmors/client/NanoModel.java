package dev.exoarmors.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.data.*;
import dev.exoarmors.data.NanoDesign.Box;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.*;
import java.lang.Math;

/** Um desenho da MK4 pronto para a tela: cantos calculados e a textura pintada na hora, com o mesmo acabamento das outras armaduras. */
public final class NanoModel {
    private static final int S = 4; // pixels de textura por unidade, como em tools/exomodel.py
    /** Junta de cada parte do corpo e altura do bloco no corpo em pe, para a ordem de montagem. */
    private static final float[][] PIVOT = {{0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9f, 12, 0}, {1.9f, 12, 0}, {-1.9f, 12, 0}, {1.9f, 12, 0}};

    /** corners: 8 cantos ja girados. rank: quando se forma, de 0 (perto do peito) a 1. luck: sorteio fixo do bloco. */
    private static final class Piece { final Vector3f[] corner = new Vector3f[8]; final Vector3f center = new Vector3f(); final Vector3f[] normal = new Vector3f[6]; float rank, luck, spread; Box box; int u, v, pw, ph, pd, seed; /** 0 como esta, 1 espelho do par, 2 dobrada ao meio. */ int fold; }
    private final List<Piece>[] regions; private final Skin skin; public final NanoDesign design;

    /** Texturas, que so mudam quando muda tamanho, material ou cor de algum bloco. */
    private static final class Skin {
        final int size; final ResourceLocation base, glow; final int key; private static int count; int users;
        Skin(int size, int key, NativeImage a, NativeImage b) { this.size = size; this.key = key; int n = count++; var tm = Minecraft.getInstance().getTextureManager(); tm.register(base = ExoArmors.id("nano/" + n), new DynamicTexture(a)); tm.register(glow = ExoArmors.id("nano/" + n + "_glow"), new DynamicTexture(b)); }
        void free() { var tm = Minecraft.getInstance().getTextureManager(); tm.release(base); tm.release(glow); }
    }

    // ------------------------------------------------------------------ cache
    private record Key(String design, int a, int b, int c) {}
    private static final int KEEP = 32;
    private static final LinkedHashMap<Key, NanoModel> CACHE = new LinkedHashMap<>(16, .75f, true);
    private static final Map<String, NanoDesign> KNOWN = new HashMap<>(); private static final Map<String, Long> ASKED = new HashMap<>();
    static void learn(Net.DesignData d) { KNOWN.put(d.id(), d.design().boxes().isEmpty() ? NanoPresets.DEFAULT : d.design()); CACHE.entrySet().removeIf(e -> { if (!e.getKey().design.equals(d.id())) return false; e.getValue().free(); return true; }); }
    static void clear() { CACHE.values().forEach(NanoModel::free); CACHE.clear(); KNOWN.clear(); ASKED.clear(); }
    /** O desenho pelo codigo; enquanto o servidor nao responde, o de fabrica. */
    public static NanoDesign design(String id) {
        if (id == null || id.isEmpty()) return NanoPresets.DEFAULT; NanoDesign d = KNOWN.get(id); if (d != null) return d;
        long now = net.minecraft.Util.getMillis(); if (Minecraft.getInstance().getConnection() != null && now - ASKED.getOrDefault(id, 0L) > 4000) { ASKED.put(id, now); PacketDistributor.sendToServer(new Net.DesignAsk(id)); }
        return NanoPresets.DEFAULT;
    }
    /** Combinacoes de formas prontas para as cenas do Ponder; nunca saem do cliente. */
    public static String demo(int n) { String id = "demo:" + n; KNOWN.computeIfAbsent(id, k -> { List<Box> l = new ArrayList<>(); for (var g : NanoPresets.GROUPS) l.addAll(g.get(Math.min(n, g.size() - 1)).boxes()); return new NanoDesign(l); }); return id; }
    public static NanoModel of(Paint p) {
        Key k = new Key(p.design(), p.primary(), p.secondary(), p.light()); NanoModel m = CACHE.get(k); if (m != null) return m;
        put(k, m = new NanoModel(design(p.design()), p, null)); return m;
    }
    /** As ferramentas usam o mesmo motor. */
    public static NanoModel tool(int kind, Paint p) {
        Key k = new Key("#" + kind, p.primary(), p.secondary(), p.light()); NanoModel m = CACHE.get(k); if (m == null) put(k, m = new NanoModel(NanoPresets.TOOLS.get(kind), p, null)); return m;
    }
    private static void put(Key k, NanoModel m) { CACHE.put(k, m); if (CACHE.size() > KEEP) { var i = CACHE.entrySet().iterator(); i.next().getValue().free(); i.remove(); } }
    public void free() { if (--skin.users <= 0) skin.free(); }

    // ------------------------------------------------------------------ construcao
    /** old: modelo anterior do editor, para reaproveitar a textura se so a posicao mudou. */
    @SuppressWarnings("unchecked")
    public NanoModel(NanoDesign d, Paint paint, NanoModel old) {
        design = d; regions = new List[NanoDesign.REGIONS]; for (int i = 0; i < regions.length; i++) regions[i] = new ArrayList<>(); List<Piece> all = new ArrayList<>(); int key = Objects.hash(paint.primary(), paint.secondary(), paint.light());
        for (Box b : d.boxes()) { Piece q = piece(b); regions[b.region()].add(q); all.add(q); key = key * 31 + Objects.hash(b.w(), b.h(), b.d(), b.material(), b.color()); }
        pair(all); for (Piece q : all) key = key * 31 + q.fold; int size = pack(all); skin = old != null && old.skin.key == key && old.skin.size == size ? old.skin : paint(all, size, key, paint); skin.users++;
    }
    /** Textura simetrica: a peca da esquerda espelha a da direita, e a do meio e o espelho dela mesma. */
    private static void pair(List<Piece> all) {
        for (int i = 0; i < all.size(); i++) all.get(i).seed = 1 + 6 * i;
        for (Piece q : all) {
            Box b = q.box; int r = b.region(); boolean limb = r > NanoDesign.WAIST, left = limb ? (r - NanoDesign.WAIST) % 2 == 0 : q.center.x > .05f; if (!limb && Math.abs(q.center.x) <= .05f && b.ry() == 0 && b.rz() == 0) { q.fold = 2; continue; } if (!left) continue; Box m = b.mirror();
            for (Piece o : all) { Box k = o.box; if (o != q && k.region() == m.region() && k.material() == m.material() && k.color() == m.color() && near(k.x(), m.x()) && near(k.y(), m.y()) && near(k.z(), m.z()) && near(k.w(), m.w()) && near(k.h(), m.h()) && near(k.d(), m.d())) { q.fold = 1; q.seed = o.seed; break; } }
        }
    }
    private static boolean near(float a, float b) { return Math.abs(a - b) < .06f; }
    private static Piece piece(Box b) {
        Piece q = new Piece(); q.box = b; float hx = b.w() / 2, hy = b.h() / 2, hz = b.d() / 2; q.center.set(b.x() + hx, b.y() + hy, b.z() + hz);
        Quaternionf r = new Quaternionf().rotationZYX(b.rz() * Mth.DEG_TO_RAD, b.ry() * Mth.DEG_TO_RAD, b.rx() * Mth.DEG_TO_RAD);
        for (int i = 0; i < 8; i++) q.corner[i] = r.transform(new Vector3f((i & 1) == 0 ? -hx : hx, (i & 2) == 0 ? -hy : hy, (i & 4) == 0 ? -hz : hz)); // em relacao ao centro
        float[][] n = {{0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {0, 0, -1}, {1, 0, 0}, {0, 0, 1}}; for (int i = 0; i < 6; i++) q.normal[i] = r.transform(new Vector3f(n[i][0], n[i][1], n[i][2]));
        int h = Float.hashCode(b.x() * 31 + b.y() * 17 + b.z() * 7 + b.w() * 3 + b.region()) * 0x9E3779B9; q.luck = (h >>> 8 & 0xFFFF) / 65535f;
        float[] p = PIVOT[b.region()]; q.rank = Mth.clamp(Mth.sqrt(sq(p[0] + q.center.x) + sq(p[1] + q.center.y - 4) + sq(p[2] + q.center.z)) / 23, 0, .88f) + q.luck * .12f; q.spread = Math.min(1, Math.abs(q.center.x) / 9); return q;
    }
    /** Os 8 cantos do bloco em unidades da parte do corpo dele, ja com o giro. */
    public static Vector3f[] corners(Box b) { Piece q = piece(b); Vector3f[] o = new Vector3f[8]; for (int i = 0; i < 8; i++) o[i] = new Vector3f(q.center).add(q.corner[i]); return o; }
    public static final int[][] FACES = {{4, 5, 1, 0}, {2, 3, 7, 6}, {4, 0, 2, 6}, {0, 1, 3, 2}, {1, 5, 7, 3}, {5, 4, 6, 7}};
    private static float sq(float v) { return v * v; }
    private static int pack(List<Piece> all) {
        for (Piece q : all) { q.pw = Math.max(1, Math.round(q.box.w() * S)); q.ph = Math.max(1, Math.round(q.box.h() * S)); q.pd = Math.max(1, Math.round(q.box.d() * S)); }
        List<Piece> l = new ArrayList<>(all); l.sort(Comparator.comparingInt(q -> -(q.ph + q.pd)));
        for (int size = 128; ; size *= 2) {
            int x = 0, y = 0, row = 0; boolean ok = true;
            for (Piece q : l) { int w = 2 * (q.pw + q.pd) + 2, h = q.ph + q.pd + 2; if (x + w > size) { x = 0; y += row; row = 0; } if (w > size || y + h > size) { ok = false; break; } q.u = x; q.v = y; x += w; row = Math.max(row, h); }
            if (ok || size >= 4096) return size;
        }
    }

    // ------------------------------------------------------------------ pintura
    private static int rgb(int color, Paint p) { return color >= NanoDesign.OWN ? color & 0xFFFFFF : color == NanoDesign.FIRST ? p.primary() : color == NanoDesign.SECOND ? p.secondary() : color == NanoDesign.GLOW ? p.light() : 0x20232A; }
    private static float noise(int x, int y, int s) { int h = x * 374761393 + y * 668265263 + s * 1274126177; h = (h ^ h >>> 13) * 1103515245; return ((h ^ h >>> 16) & 1023) / 511.5f - 1; }
    private static Skin paint(List<Piece> all, int size, int key, Paint p) {
        NativeImage a = new NativeImage(size, size, true), g = new NativeImage(size, size, true);
        for (Piece q : all) {
            int c = rgb(q.box.color(), p), light = q.box.color() >= NanoDesign.OWN ? c : p.light(); int[][] f = faces(q); boolean lit = q.box.material() == NanoDesign.LIGHT || q.box.color() == NanoDesign.GLOW;
            for (int i = 0; i < 6; i++) face(a, g, f[i][0], f[i][1], f[i][2], f[i][3], i, c, light, lit, q.box.material(), q.seed + (q.fold == 1 && (i == 2 || i == 4) || q.fold == 2 && i == 4 ? 6 - i : i), q.fold == 2 ? i == 2 ? 0 : i == 4 ? 1 : 2 : q.fold); // os lados oeste e leste trocam entre si
        }
        return new Skin(size, key, a, g);
    }
    /** Cima, baixo, oeste, norte, leste e sul: canto e tamanho na textura. */
    private static int[][] faces(Piece q) { int u = q.u, v = q.v, w = q.pw, h = q.ph, d = q.pd; return new int[][]{{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}}; }
    private static void face(NativeImage a, NativeImage g, int x0, int y0, int w, int h, int side, int c, int light, boolean lit, int mat, int seed, int fold) {
        float shade = new float[]{16, -26, -5, 5, -5, -9}[side]; boolean wall = side > 1, big = w > 3 && h > 3; float cx = (w - 1) / 2f;
        for (int y = 0; y < h; y++) for (int tx = 0; tx < w; tx++) {
            int x = mat != NanoDesign.GLASS && (fold == 1 || fold == 2 && tx > cx) ? w - 1 - tx : tx; // onde o desenho le: espelhado ou dobrado ao meio
            float v = shade + (wall ? (.5f - y / (float) Math.max(1, h - 1)) * 18 : 0) + noise(x, y, seed) * 3.5f + noise(x, 7777, seed) * 2, glow = 0, mul = 1;
            if (lit) { glow = .92f; mul = .22f; v *= .2f; }
            else {
                if (big) { if (y == 0) v += 24; else if (y == h - 1) v -= 24; if (x == 0) v += 13; else if (x == w - 1) v -= 17; }
                boolean in = x > 1 && x < w - 2 && y > 1 && y < h - 2;
                switch (mat) {
                    case NanoDesign.PANEL -> { if (big && (x == 2 || x == w - 3) && (y == 2 || y == h - 3)) v -= 44; if (wall && h > 8) { int s = Math.round(h * .62f); if (y == s) v -= 40; else if (y == s + 1) v += 15; } if (w > 14 && h > 14 && (y == 3 || y == h - 4) && x > 2 && x < w - 3) v -= 14; }
                    case NanoDesign.HEX -> { float e = hex(x - cx + 4.5f, y); if (e > 3.9f) v -= 30; else if (e > 3.2f) v += 8; }
                    case NanoDesign.VENTS -> { if (in && (y & 3) < 2) { mul = .28f; } }
                    case NanoDesign.FIBER -> { v += ((x + y) % 4 == 0 ? -13 : (x - y & 3) == 0 ? 7 : 0); }
                    case NanoDesign.GLASS -> { mul = .3f; float s = x + y * 1.4f; if (s > w * .62f && s < w * .78f) v += 34; if (wall && y == h - 3 && x > 0 && x < w - 1) glow = .85f; }
                    case NanoDesign.CIRCUIT -> { boolean t = in && ((y % 6 == 3 && noise(x / 5, y, seed) > -.35f) || (x % 5 == 2 && noise(x, y / 6, seed + 9) > .1f)); if (t) glow = .7f; else v -= 8; }
                    default -> { if (big && w > 12 && h > 12 && (x == 2 || y == 2 || x == w - 3 || y == h - 3) && in) v -= 9; }
                }
            }
            int r = part(c >> 16, v, mul), gr = part(c >> 8, v, mul), b = part(c, v, mul); if (glow > 0 && !lit) { r = (light >> 16 & 255) / 5; gr = (light >> 8 & 255) / 5; b = (light & 255) / 5; }
            a.setPixelRGBA(x0 + tx, y0 + y, 0xFF000000 | b << 16 | gr << 8 | r);
            if (glow > 0) { int l = lit ? c : light; g.setPixelRGBA(x0 + tx, y0 + y, 0xFF000000 | (int) ((l & 255) * glow) << 16 | (int) ((l >> 8 & 255) * glow) << 8 | (int) ((l >> 16 & 255) * glow)); }
        }
    }
    private static int part(int c, float v, float mul) { return Mth.clamp(Math.round(((c & 255) + v) * mul), 0, 255); }
    private static float hex(float x, int y) { float s = 9, k = (Math.floorDiv(y * 10, 78) & 1) * s / 2, qx = Mth.positiveModulo(x + k, s) - s / 2, qy = Mth.positiveModulo((float) y, 7.8f) - 3.9f; return Math.max(Math.abs(qx), Math.abs(qx) * .5f + Math.abs(qy) * .87f); }

    // ------------------------------------------------------------------ desenho
    /** Estado do corpo no quadro: montagem (0-1), voo, combate, falhas no casco e camuflagem. */
    public static final class Look { public float cover = 1, fly, fight, wound, cloak; }
    /** Cantos de cada face, na ordem da textura. */
    private static final int[][] QUAD = FACES;
    private static float ease(float v) { v = Mth.clamp(v, 0, 1); return v * v * (3 - 2 * v); }
    private static float scale(Piece q, Look k) {
        float s = k.cover >= 1 ? 1 : ease((k.cover * 1.6f - q.rank) / .25f);
        if (q.box.when() == NanoDesign.FLYING) s *= ease(k.fly * 1.7f - q.spread * .7f); else if (q.box.when() == NanoDesign.FIGHTING) s *= ease(k.fight * 1.7f - q.spread * .7f);
        if (k.wound > 0 && q.box.material() != NanoDesign.FIBER) s *= Mth.clamp((q.luck - k.wound * .75f) * 9 + 1, 0, 1); // o casco danificado perde blocos
        return s;
    }
    /** Desenha uma parte do corpo na posicao atual do PoseStack, em unidades do modelo. */
    public void draw(PoseStack ps, MultiBufferSource buf, int region, int light, float glow, Look k) { body(ps, buf, region, light, k); shine(ps, buf, region, glow, k); }
    /** As duas camadas em separado: quem desenha varias partes manda todos os corpos e depois todas as luzes, em dois lotes so. */
    void body(PoseStack ps, MultiBufferSource buf, int region, int light, Look k) {
        List<Piece> l = regions[region]; if (l.isEmpty()) return; float vis = 1 - k.cloak * .88f; boolean clear = k.cloak > .01f;
        if (clear && Meshes.packs && Meshes.world) { if (k.cloak > .3f) emit(ps, Energy.to(buf), l, light, (int) (255 * vis * .45f) << 24 | 0x9FC4D2, k, false); else emit(ps, buf.getBuffer(RenderType.entityCutoutNoCull(skin.base)), l, light, -1, k, false); return; } // com shaders, um vulto de luz: alguns pacotes nao deixam a armadura transparente
        emit(ps, buf.getBuffer(clear ? RenderType.entityTranslucent(skin.base) : RenderType.entityCutoutNoCull(skin.base)), l, light, (int) (255 * vis) << 24 | 0xFFFFFF, k, false);
    }
    void shine(PoseStack ps, MultiBufferSource buf, int region, float glow, Look k) {
        List<Piece> l = regions[region]; float shine = Mth.clamp(glow, 0, 1) * (1 - k.cloak * .8f); if (l.isEmpty() || shine <= 0 || Meshes.shadow()) return; int n = (int) (255 * shine); emit(ps, buf.getBuffer(RenderType.eyes(skin.glow)), l, LightTexture.FULL_BRIGHT, 0xFF000000 | n << 16 | n << 8 | n, k, true);
    }
    /** Blocos nascendo ainda sao so luz: some conforme ganham corpo. */
    public void forming(PoseStack ps, MultiBufferSource buf, int region, int rgb, Look k) {
        VertexConsumer v = null; var m = ps.last().pose();
        for (Piece q : regions[region]) { float s = scale(q, k); if (s <= .02f || s >= .98f) continue; if (v == null) v = Energy.to(buf); int c = (int) (200 * (1 - s)) << 24 | ShieldFx.mixWhite(rgb, .35f); for (int[] f : QUAD) for (int i : f) { Vector3f o = q.corner[i]; v.addVertex(m, (q.center.x + o.x * (s * 1.12f + .05f)) / 16, (q.center.y + o.y * (s * 1.12f + .05f)) / 16, (q.center.z + o.z * (s * 1.12f + .05f)) / 16).setColor(c); } }
    }
    private void emit(PoseStack ps, VertexConsumer vc, List<Piece> l, int light, int color, Look k, boolean glowing) {
        var pose = ps.last(); Matrix4f m = pose.pose(); float t = 1f / skin.size; Vector3f p = new Vector3f(), n = new Vector3f(); boolean back = k.cloak <= .01f && Meshes.culls();
        for (Piece q : l) {
            if (glowing && !shines(q.box)) continue; float s = scale(q, k); if (s <= .02f) continue; int u = q.u, v = q.v, w = q.pw, h = q.ph, d = q.pd;
            for (int f = 0; f < 6; f++) {
                int x0, y0, fw, fh; switch (f) { case 0 -> { x0 = u + d; y0 = v; fw = w; fh = d; } case 1 -> { x0 = u + d + w; y0 = v; fw = w; fh = d; } case 2 -> { x0 = u; y0 = v + d; fw = d; fh = h; } case 3 -> { x0 = u + d; y0 = v + d; fw = w; fh = h; } case 4 -> { x0 = u + d + w; y0 = v + d; fw = d; fh = h; } default -> { x0 = u + 2 * d + w; y0 = v + d; fw = w; fh = h; } }
                pose.transformNormal(q.normal[f], n); int[] c = QUAD[f]; if (back) { Vector3f e = q.corner[c[0]]; m.transformPosition((q.center.x + e.x * s) / 16, (q.center.y + e.y * s) / 16, (q.center.z + e.z * s) / 16, p); if (n.dot(p) > .0005f) continue; }
                for (int i = 3; i >= 0; i--) { Vector3f o = q.corner[c[i]]; m.transformPosition((q.center.x + o.x * s) / 16, (q.center.y + o.y * s) / 16, (q.center.z + o.z * s) / 16, p);
                    vc.addVertex(p.x, p.y, p.z, color, (x0 + (i == 1 || i == 2 ? fw : 0)) * t, (y0 + (i >= 2 ? fh : 0)) * t, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z); }
            }
        }
    }
    private static boolean shines(Box b) { return b.material() == NanoDesign.LIGHT || b.color() == NanoDesign.GLOW || b.material() == NanoDesign.GLASS || b.material() == NanoDesign.CIRCUIT; }
    public static float[] pivot(int region) { return PIVOT[region]; }
}

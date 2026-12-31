package dev.exoarmors.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.compat.ShaderSun;
import dev.exoarmors.mixin.ModelPartAccess;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.*;

/** Desenha modelos do jogo mandando so o que aparece: cada camada (cor, luz) pula as faces em que a textura dela e vazia, e no mundo as faces de costas ficam de fora. O resultado na tela e o mesmo. */
public final class Meshes {
    private static final class Face { final float[] v = new float[20]; float nx, ny, nz; /** Coberta por inteiro pelas camadas de pintura: 0 nao se sabe, 1 nao, 2 sim. */ byte under; /** Um bit por textura: ja medido, e tem algo para mostrar. */ long known, shows; }
    private static final class Node { final ModelPart part; final ModelPart.Cube[] cubes; final Face[][] faces; final Node[] kids; long known, any; Node(ModelPart p) { part = p; var a = (ModelPartAccess) (Object) p; cubes = a.exoarmors$cubes().toArray(ModelPart.Cube[]::new); faces = new Face[cubes.length][]; for (int i = 0; i < cubes.length; i++) faces[i] = capture(cubes[i]); kids = a.exoarmors$children().values().stream().map(Meshes::node).toArray(Node[]::new); } }
    private static final Map<ModelPart, Node> NODES = new IdentityHashMap<>();
    /** Texturas conhecidas; o lugar na lista e o bit delas. */
    private static final List<ResourceLocation> TEX = new ArrayList<>(); private static final Map<ResourceLocation, Integer> INDEX = new HashMap<>(); private static final Map<Integer, NativeImage> IMAGES = new HashMap<>();
    /** Estamos no mundo, com a camera na origem: so ai da para saber quais faces estao de costas. */
    static boolean world, packs; private static boolean cull;
    /** Para testes: desenha tudo do jeito mais direto, para comparar as imagens. */
    public static boolean plain;
    /** Um pacote de shaders esta desenhando so as sombras: luzes e telas nao entram nelas. */
    static boolean shadow() { return packs && !plain && ShaderSun.shadow(); }
    private static net.minecraft.world.phys.Vec3 eye = net.minecraft.world.phys.Vec3.ZERO;
    /** A camera esta a menos de d blocos? Detalhes miudos (leds, textos) so valem de perto. */
    static boolean near(net.minecraft.core.BlockPos p, double d) { return !world || dev.exoarmors.compat.Ships.distanceSqr(net.minecraft.client.Minecraft.getInstance().level, p, eye) < d * d; }
    /** Modelos e texturas mudam ao trocar de pacote de recursos. */
    static void reset() { Canvas.clear(); MeshModel.reset(); NODES.clear(); TEX.clear(); INDEX.clear(); IMAGES.values().forEach(i -> { if (i != null) i.close(); }); IMAGES.clear(); }
    static void frame(boolean on) { world = on; if (on) eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(); packs = ShaderSun.active(); cull = on; if (on) Energy.frame(); }
    private static Node node(ModelPart p) { Node n = NODES.get(p); if (n == null) { n = new Node(p); NODES.put(p, n); } return n; }

    private static Face[] capture(ModelPart.Cube c) {
        List<Face> l = new ArrayList<>(); PoseStack.Pose id = new PoseStack().last(); c.compile(id, new VertexConsumer() {
            private int n; private Face f; private float x, y, z, u, v;
            @Override public void addVertex(float x, float y, float z, int color, float u, float v, int o, int light, float nx, float ny, float nz) { if (n % 4 == 0) l.add(f = new Face()); int k = n++ % 4 * 5; f.v[k] = x; f.v[k + 1] = y; f.v[k + 2] = z; f.v[k + 3] = u; f.v[k + 4] = v; f.nx = nx; f.ny = ny; f.nz = nz; }
            @Override public VertexConsumer addVertex(float x, float y, float z) { return this; } @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; } @Override public VertexConsumer setUv(float u, float v) { return this; }
            @Override public VertexConsumer setUv1(int u, int v) { return this; } @Override public VertexConsumer setUv2(int u, int v) { return this; } @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        }, 0, 0, -1); return l.toArray(Face[]::new);
    }
    private static int index(ResourceLocation t) {
        Integer i = INDEX.get(t); if (i != null) return i; int k = TEX.size(); if (k >= 64) return -1; NativeImage m = null; try (var in = Minecraft.getInstance().getResourceManager().open(t)) { m = NativeImage.read(in); } catch (java.io.IOException e) { ExoArmors.LOG.warn("Textura sem medida: {}", t); }
        TEX.add(t); INDEX.put(t, k); IMAGES.put(k, m); return k;
    }
    private static boolean shows(Face f, int t, boolean light) {
        long b = 1L << t; if ((f.known & b) != 0) return (f.shows & b) != 0; f.known |= b; NativeImage m = IMAGES.get(t); if (m == null) { f.shows |= b; return true; }
        float u0 = 9, u1 = -9, v0 = 9, v1 = -9; for (int i = 0; i < 4; i++) { u0 = java.lang.Math.min(u0, f.v[i * 5 + 3]); u1 = java.lang.Math.max(u1, f.v[i * 5 + 3]); v0 = java.lang.Math.min(v0, f.v[i * 5 + 4]); v1 = java.lang.Math.max(v1, f.v[i * 5 + 4]); }
        int w = m.getWidth(), h = m.getHeight(), x0 = java.lang.Math.clamp((int) java.lang.Math.floor(u0 * w + .01), 0, w - 1), x1 = java.lang.Math.clamp((int) java.lang.Math.ceil(u1 * w - .01) - 1, x0, w - 1), y0 = java.lang.Math.clamp((int) java.lang.Math.floor(v0 * h + .01), 0, h - 1), y1 = java.lang.Math.clamp((int) java.lang.Math.ceil(v1 * h - .01) - 1, y0, h - 1);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) { int c = m.getPixelRGBA(x, y); if ((c >>> 24) > 20 && (!light || (c & 0xFFFFFF) != 0)) { f.shows |= b; return true; } } return false;
    }
    private static boolean any(Node n, int t, boolean light) { long b = 1L << t; if ((n.known & b) != 0) return (n.any & b) != 0; n.known |= b; boolean a = false; for (Face[] c : n.faces) for (Face f : c) a |= shows(f, t, light); for (Node k : n.kids) a |= any(k, t, light); if (a) n.any |= b; return a; }

    /** Camada opaca ou recortada. */
    static void draw(ModelPart p, PoseStack ps, VertexConsumer v, ResourceLocation tex, int light, int color) { draw(p, ps, v, tex, light, color, false); }
    /** Camada de luz, que so soma brilho. */
    static void glow(ModelPart p, PoseStack ps, VertexConsumer v, ResourceLocation tex, int light, int color) { if (!shadow()) draw(p, ps, v, tex, light, color, true); }
    private static void draw(ModelPart p, PoseStack ps, VertexConsumer v, ResourceLocation tex, int light, int color, boolean lit) { int t = index(tex); if (t < 0) { p.render(ps, v, light, OverlayTexture.NO_OVERLAY, color); return; } start(-1, -1); walk(node(p), ps, v, t, light, color, lit, null, null, false); }
    /** Bloco a bloco: skin da a cor de cada um pelo numero em ids; own desenha so os que tem cor, ou so os outros. */
    static void painted(ModelPart p, PoseStack ps, VertexConsumer v, ResourceLocation tex, int light, int color, Map<ModelPart.Cube, Integer> ids, int[] skin, boolean own) { int t = index(tex); start(-1, -1); if (t >= 0) walk(node(p), ps, v, t, light, color, false, ids, skin, own); }

    /** A camada de baixo de uma armadura pintavel: as faces que a e b vao cobrir por inteiro nem sao enviadas. */
    static void under(ModelPart p, PoseStack ps, VertexConsumer v, ResourceLocation tex, ResourceLocation a, ResourceLocation b, int light, Map<ModelPart.Cube, Integer> ids, int[] skin) { int t = index(tex); if (t < 0) { p.render(ps, v, light, OverlayTexture.NO_OVERLAY, -1); return; } if (plain) start(-1, -1); else start(index(a), index(b)); walk(node(p), ps, v, t, light, -1, false, skin.length == 0 ? null : ids, skin, false); }
    private static int topA = -1, topB = -1; private static boolean back;
    private static void start(int a, int b) { topA = a; topB = b; back = culls(); }
    /** Da para pular as faces de costas? Na sombra dos shaders, nao: ali o mundo e visto da luz. */
    static boolean culls() { return cull && !(packs && (plain || ShaderSun.shadow())); }
    private static boolean covered(Face f) {
        if (f.under != 0) return f.under == 2; f.under = 1; NativeImage a = IMAGES.get(topA), b = IMAGES.get(topB); if (a == null || b == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        int w = a.getWidth(), h = a.getHeight(); float u0 = 9, u1 = -9, v0 = 9, v1 = -9; for (int i = 0; i < 4; i++) { u0 = java.lang.Math.min(u0, f.v[i * 5 + 3]); u1 = java.lang.Math.max(u1, f.v[i * 5 + 3]); v0 = java.lang.Math.min(v0, f.v[i * 5 + 4]); v1 = java.lang.Math.max(v1, f.v[i * 5 + 4]); }
        int x0 = java.lang.Math.clamp((int) java.lang.Math.floor(u0 * w - .01), 0, w - 1), x1 = java.lang.Math.clamp((int) java.lang.Math.ceil(u1 * w + .01) - 1, x0, w - 1), y0 = java.lang.Math.clamp((int) java.lang.Math.floor(v0 * h - .01), 0, h - 1), y1 = java.lang.Math.clamp((int) java.lang.Math.ceil(v1 * h + .01) - 1, y0, h - 1);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) if ((a.getPixelRGBA(x, y) >>> 24) < 128 && (b.getPixelRGBA(x, y) >>> 24) < 128) return false; f.under = 2; return true;
    }

    private static final Vector3f N = new Vector3f(), Q = new Vector3f();
    private static void walk(Node n, PoseStack ps, VertexConsumer v, int t, int light, int color, boolean lit, Map<ModelPart.Cube, Integer> ids, int[] skin, boolean own) {
        if (!n.part.visible || !any(n, t, lit)) return; ps.pushPose(); n.part.translateAndRotate(ps); PoseStack.Pose pose = ps.last(); Matrix4f m = pose.pose();
        if (!n.part.skipDraw) for (int i = 0; i < n.faces.length; i++) {
            int c = color; if (ids != null) { Integer id = ids.get(n.cubes[i]); int k = id == null || id >= skin.length ? -1 : skin[id]; if (k >= 0 != own) continue; if (own) c = ExoSuitModel.tint(k); }
            for (Face f : n.faces[i]) {
                if (!shows(f, t, lit) || topA >= 0 && topB >= 0 && covered(f)) continue; pose.transformNormal(f.nx, f.ny, f.nz, N); float[] a = f.v; m.transformPosition(a[0], a[1], a[2], Q); if (back && N.x * Q.x + N.y * Q.y + N.z * Q.z > .0005f) continue; float nx = N.x, ny = N.y, nz = N.z;
                v.addVertex(Q.x, Q.y, Q.z, c, a[3], a[4], OverlayTexture.NO_OVERLAY, light, nx, ny, nz); for (int k = 5; k < 20; k += 5) { m.transformPosition(a[k], a[k + 1], a[k + 2], Q); v.addVertex(Q.x, Q.y, Q.z, c, a[k + 3], a[k + 4], OverlayTexture.NO_OVERLAY, light, nx, ny, nz); }
            }
        }
        for (Node k : n.kids) walk(k, ps, v, t, light, color, lit, ids, skin, own); ps.popPose();
    }
    // ------------------------------------------------------------------ lotes
    /** Texturas de modelos que nao mudam: cada uma ganha um lote proprio, enchido durante o quadro e enviado uma vez so. */
    private static final List<net.minecraft.client.renderer.RenderType> LOTS = new ArrayList<>();
    static void lots(net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent e) {
        java.util.function.Function<String, ResourceLocation> f = n -> ExoArmors.id("textures/suit/" + n + ".png"); LOTS.clear(); // a ordem importa: corpo, camadas de cor, luz, energia e vidro
        for (String n : new String[]{"mk1", "mk1_open", "mk2", "mk3", "dock", "nano_dock", "rack", "server", "fab1", "fab2", "mk2_a", "mk2_b", "mk2_c", "mk3_a", "mk3_b", "mk3_c", "mk25", "mk25_a", "mk25_b", "mk15", "mk15_open", "mk26", "mk26_a", "mk26_b", "mk36", "mk36_a", "mk36_b", "bee", "bee_a", "bee_b", "zipline", "harpoon"}) LOTS.add(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(f.apply(n)));
        for (String n : new String[]{"mk1", "mk1_open", "mk2", "mk3", "dock", "nano_dock", "rack", "server", "fab1", "fab2", "mk25", "mk15", "mk15_open", "mk26", "mk36", "bee", "zipline", "harpoon"}) LOTS.add(net.minecraft.client.renderer.RenderType.eyes(f.apply(n + "_glow"))); LOTS.add(Panel.FILL); LOTS.add(ShieldFx.ENERGY); for (String n : new String[]{"server", "fab1", "fab2"}) LOTS.add(net.minecraft.client.renderer.RenderType.entityTranslucent(f.apply(n)));
        for (var t : LOTS) e.registerRenderBuffer(t);
    }
    /** Vidro de um modelo animado. Com o Iris quem o desenha e o mapa (GlassModel). */
    static void glass(ModelPart p, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, ResourceLocation tex, int light, int color) { if (!ShaderSun.present() || !world) p.render(ps, buf.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, color); }
    /** Envia os lotes, na ordem, depois de entidades e blocos. */
    static void flush(net.minecraft.client.renderer.MultiBufferSource.BufferSource b) { for (var t : LOTS) b.endBatch(t); }
    private Meshes() {}
}

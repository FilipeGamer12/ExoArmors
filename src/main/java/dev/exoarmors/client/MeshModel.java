package dev.exoarmors.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Transformation;
import dev.exoarmors.ExoArmors;
import java.io.*;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.*;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.*;

/** Malha feita em Python (tools/generator.py): so as faces que aparecem, com oito lados de verdade em vez de caixas cruzadas. Serve de modelo de bloco e de peca animada. */
final class MeshModel implements IUnbakedGeometry<MeshModel> {
    static final IGeometryLoader<MeshModel> LOADER = (o, c) -> { JsonArray a = o.getAsJsonArray("quads"); float[][] q = new float[a.size()][]; for (int i = 0; i < q.length; i++) q[i] = row(a.get(i)); return new MeshModel(q); };
    /** Vinte numeros (quatro cantos com posicao e uv, em pixels de bloco), a luz propria e o lado do bloco em que a face encosta, ou -1. */
    private final float[][] quads;
    private MeshModel(float[][] q) { quads = q; }
    private static float[] row(JsonElement e) { JsonArray a = e.getAsJsonArray(); float[] f = new float[a.size()]; for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat(); return f; }
    private static Vector3f normal(float[] q) { Vector3f a = new Vector3f(q[10] - q[0], q[11] - q[1], q[12] - q[2]), b = new Vector3f(q[15] - q[5], q[16] - q[6], q[17] - q[7]); return a.cross(b).normalize(); } // pelas diagonais: vale tambem para trapezios

    @Override public BakedModel bake(IGeometryBakingContext c, ModelBaker b, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides over) {
        TextureAtlasSprite t = sprites.apply(c.getMaterial("sheet")); var hint = c.getRenderTypeHint(); IModelBuilder<?> out = IModelBuilder.of(c.useAmbientOcclusion(), c.useBlockLight(), c.isGui3d(), c.getTransforms(), over, sprites.apply(c.getMaterial("particle")), hint == null ? net.neoforged.neoforge.client.RenderTypeGroup.EMPTY : c.getRenderType(hint));
        Transformation r = state.getRotation(); Matrix4f m = r.getMatrix(); boolean turn = !r.isIdentity(); QuadBakingVertexConsumer v = new QuadBakingVertexConsumer();
        for (float[] q : quads) {
            Vector3f[] p = new Vector3f[4]; for (int i = 0; i < 4; i++) { p[i] = new Vector3f(q[i * 5] / 16 - .5f, q[i * 5 + 1] / 16 - .5f, q[i * 5 + 2] / 16 - .5f); if (turn) m.transformPosition(p[i]); p[i].add(.5f, .5f, .5f); }
            Vector3f n = normal(q); if (turn) m.transformDirection(n).normalize(); Direction d = Direction.getNearest(n.x, n.y, n.z); int first = first(p, d), light = (int) q[20]; v.setSprite(t); v.setDirection(d); v.setShade(light == 0); v.setHasAmbientOcclusion(light == 0);
            for (int k = 0; k < 4; k++) { int i = first + k & 3; v.addVertex(p[i].x, p[i].y, p[i].z).setColor(-1).setUv(t.getU(q[i * 5 + 3] / 16), t.getV(q[i * 5 + 4] / 16)).setUv2(light << 4, light << 4).setNormal(n.x, n.y, n.z); }
            BakedQuad k = v.bakeQuad(); int side = (int) q[21]; if (side < 0) out.addUnculledFace(k); else out.addCulledFace(turn ? Direction.rotate(m, Direction.from3DDataValue(side)) : Direction.from3DDataValue(side), k);
        }
        return out.build();
    }
    /** O jogo calcula a sombra dos cantos contando que cada face comeca sempre pelo mesmo canto. */
    private static int first(Vector3f[] p, Direction d) {
        Vector3f lo = new Vector3f(9), hi = new Vector3f(-9); for (Vector3f q : p) { lo.min(q); hi.max(q); } Vector3f c = switch (d) { case DOWN -> new Vector3f(lo.x, lo.y, hi.z); case UP -> new Vector3f(lo.x, hi.y, lo.z); case NORTH -> new Vector3f(hi.x, hi.y, lo.z); case SOUTH -> new Vector3f(lo.x, hi.y, hi.z); case WEST -> new Vector3f(lo.x, hi.y, lo.z); case EAST -> new Vector3f(hi.x, hi.y, hi.z); };
        int k = 0; for (int i = 1; i < 4; i++) if (p[i].distanceSquared(c) < p[k].distanceSquared(c) - 1e-6f) k = i; return k;
    }

    // ------------------------------------------------------------------ pecas animadas
    /** Uma peca que gira em volta do pivo: faces comuns e as que acendem, na textura dos blocos. */
    static final class Part {
        private final float[][] quads, glow, face, shine; final float x, y, z;
        private Part(JsonObject o) { float[] p = row(o.get("pivot")); x = p[0]; y = p[1]; z = p[2]; quads = all(o, "quads"); glow = all(o, "glow"); face = normals(quads); shine = normals(glow); }
        private static float[][] all(JsonObject o, String k) { JsonArray a = o.getAsJsonArray(k); float[][] q = new float[a.size()][]; for (int i = 0; i < q.length; i++) q[i] = row(a.get(i)); return q; }
        private static float[][] normals(float[][] q) { float[][] n = new float[q.length][]; for (int i = 0; i < n.length; i++) { Vector3f v = normal(q[i]); n[i] = new float[]{v.x, v.y, v.z}; } return n; }
        /** Pose ja centrada no pivo; power de 0 a 1 acende o que brilha. */
        void draw(PoseStack ps, MultiBufferSource buf, TextureAtlasSprite t, int light, float power) {
            put(ps.last(), buf.getBuffer(SOLID), quads, face, t, light, -1); if (power < .03f || glow.length == 0 || Meshes.shadow()) return; int c = (int) (255 * net.minecraft.util.Mth.clamp(power, 0, 1)); put(ps.last(), buf.getBuffer(EYES), glow, shine, t, LightTexture.FULL_BRIGHT, 0xFF000000 | c << 16 | c << 8 | c);
        }
        private void put(PoseStack.Pose m, VertexConsumer v, float[][] q, float[][] n, TextureAtlasSprite t, int light, int color) { for (int k = 0; k < q.length; k++) for (int i = 0; i < 4; i++) v.addVertex(m, (q[k][i * 5] - x) / 16, (q[k][i * 5 + 1] - y) / 16, (q[k][i * 5 + 2] - z) / 16).setColor(color).setUv(t.getU(q[k][i * 5 + 3] / 16), t.getV(q[k][i * 5 + 4] / 16)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, n[k][0], n[k][1], n[k][2]); }
    }
    private static final RenderType SOLID = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS), EYES = RenderType.eyes(TextureAtlas.LOCATION_BLOCKS);
    private static final Map<String, Map<String, Part>> PARTS = new HashMap<>();
    static void reset() { PARTS.clear(); }
    static Part part(String file, String name) {
        return PARTS.computeIfAbsent(file, f -> { Map<String, Part> m = new HashMap<>(); try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(ExoArmors.id("exo_models/" + f + ".json"))) { JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("parts").entrySet().forEach(e -> m.put(e.getKey(), new Part(e.getValue().getAsJsonObject()))); } catch (IOException x) { throw new UncheckedIOException(x); } return m; }).get(name);
    }
}

package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.block.*;
import dev.exoarmors.compat.ShaderSun;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

/** Os vidros da Fabrica Exo e da porta do servidor. Sem o Iris, quem os desenha sao os modelos animados; com ele, viram parte do mapa, como o vidro comum, porque alguns pacotes pintam de opaco o vidro que vem de um modelo. */
final class GlassModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<List<BakedQuad>> PANES = new ModelProperty<>();
    GlassModel(BakedModel m) { super(m); }
    @Override public ModelData getModelData(BlockAndTintGetter l, BlockPos p, BlockState s, ModelData old) { if (!ShaderSun.present()) return old; List<BakedQuad> q = s.getBlock() instanceof FabPartBlock ? fab(l, p, s) : s.getBlock() instanceof ServerBlock ? door(l, p, s) : List.of(); return q.isEmpty() ? old : old.derive().with(PANES, q).build(); }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState s, RandomSource r, ModelData d) { return d.has(PANES) ? ChunkRenderTypeSet.of(RenderType.translucent()) : ChunkRenderTypeSet.none(); }
    @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r, ModelData d, RenderType t) { return side == null && d.has(PANES) && (t == null || t == RenderType.translucent()) ? d.get(PANES) : List.of(); }

    /** Pede ao jogo para refazer este pedaco do mapa. */
    static void redo(BlockPos a, BlockPos b) { if (ShaderSun.present()) Minecraft.getInstance().levelRenderer.setBlocksDirty(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()); }

    /** Os quatro paineis entre as colunas, cortados na celula deste bloco. As medidas sao as de tools/machines.py. */
    private static List<BakedQuad> fab(BlockAndTintGetter l, BlockPos p, BlockState s) {
        BlockState c = l.getBlockState(FabPartBlock.center(s, p)); if (!(c.getBlock() instanceof FabBlock)) return List.of(); int i = s.getValue(FabPartBlock.CELL); float ox = (i % 3 - 1) * 16 - 8, oy = i / 9 * 16, oz = (i / 3 % 3 - 1) * 16 - 8, y0 = Math.max(0, 9 - oy), y1 = Math.min(16, 54 - oy);
        List<BakedQuad> out = new ArrayList<>(); TextureAtlasSprite t = CouplerModel.tex("glass" + c.getValue(FabBlock.TIER)); PoseStack.Pose id = new PoseStack().last();
        for (int k = -1; k < 2; k += 2) { float at = k * 19, x0 = Math.max(0, -15.8f - ox), x1 = Math.min(16, 15.8f - ox), z0 = Math.max(0, -15.8f - oz), z1 = Math.min(16, 15.8f - oz); if (at - oz > 0 && at - oz < 16) pane(out, id, t, x0, y0, at - oz, x1, y1, at - oz, k); if (at - ox > 0 && at - ox < 16) pane(out, id, t, at - ox, y0, z0, at - ox, y1, z1, k); }
        return out;
    }
    /** O vidro da porta, fechada ou aberta; some enquanto ela gira. */
    private static List<BakedQuad> door(BlockAndTintGetter l, BlockPos p, BlockState s) {
        boolean up = s.getValue(ServerBlock.UPPER); if (!(l.getBlockEntity(up ? p.below() : p) instanceof ServerBlockEntity b) || !b.still) return List.of(); PoseStack ps = new PoseStack(); // os mesmos passos do ServerModel
        ps.translate(.5, up ? -1 : 0, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - s.getValue(MachineBlock.FACING).toYRot())); ps.scale(-1, -1, 1); ps.translate(-7.4f / 16, 0, -7.2f / 16); if (s.getValue(ServerBlock.OPEN)) ps.mulPose(Axis.YP.rotationDegrees(112));
        List<BakedQuad> out = new ArrayList<>(); pane(out, ps.last(), CouplerModel.tex("glass3"), .9f, up ? -28.9f : -16, -.02f, 13.9f, up ? -16 : -2.7f, -.02f, 1); return out;
    }
    /** Um painel plano com as duas faces. */
    private static void pane(List<BakedQuad> out, PoseStack.Pose pose, TextureAtlasSprite t, float x0, float y0, float z0, float x1, float y1, float z1, int sign) {
        if (y1 - y0 < .05f || x1 - x0 < .05f && z1 - z0 < .05f) return; boolean flat = z0 == z1; float[][] c = flat ? new float[][]{{x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}} : new float[][]{{x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}};
        for (int f = 0; f < 2; f++) { // a ordem dos cantos decide a frente; a normal acompanha
            QuadBakingVertexConsumer q = new QuadBakingVertexConsumer(); org.joml.Vector3f[] v = new org.joml.Vector3f[4]; for (int i = 0; i < 4; i++) { float[] a = c[f == 0 ? i : 3 - i]; v[i] = pose.pose().transformPosition(a[0] / 16, a[1] / 16, a[2] / 16, new org.joml.Vector3f()); }
            org.joml.Vector3f n = new org.joml.Vector3f(v[1]).sub(v[0]).cross(new org.joml.Vector3f(v[2]).sub(v[1])).normalize(); q.setSprite(t); q.setShade(false); q.setTintIndex(-1); q.setDirection(Direction.getNearest(n.x, n.y, n.z));
            for (int i = 0; i < 4; i++) q.addVertex(v[i].x, v[i].y, v[i].z).setColor(-1).setUv(t.getU(i < 2 ? 0 : 1), t.getV(i == 0 || i == 3 ? 0 : 1)).setUv2(0, 0).setNormal(n.x, n.y, n.z); out.add(q.bakeQuad());
        }
    }
}

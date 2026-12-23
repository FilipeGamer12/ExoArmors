package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.block.*;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Acoplador nos cabos de outros mods: um bloco no miolo do cabo e um duto que vai ate encostar na maquina vizinha, seja qual for a altura dela. */
final class CouplerModel {
    private static final RenderType TYPE = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS);

    static void render(PoseStack ps, MultiBufferSource.BufferSource buf, Level l, List<BlockPos> ports, Vec3 cam) {
        boolean any = false;
        for (BlockPos p : ports) {
            if (p.distToCenterSqr(cam) > 64 * 64 || !l.isLoaded(p)) continue;
            any = true; ps.pushPose(); ps.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z); ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            draw(ps, buf.getBuffer(TYPE), l, p); ps.popPose();
        }
        if (any) buf.endBatch(TYPE);
    }
    private static TextureAtlasSprite tex(String n) { return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ExoArmors.id("block/" + n)); }

    private static void draw(PoseStack ps, VertexConsumer v, Level l, BlockPos p) {
        int light = LevelRenderer.getLightColor(l, p);
        TextureAtlasSprite core = tex("cable_core"), pipe = tex("cable"), dark = tex("metal_dark"), pale = tex("metal_light"), copper = tex("copper");
        cube(ps, v, light, 4.85f, 4.85f, 4.85f, 11.15f, 11.15f, 11.15f, core);
        for (Direction d : Direction.values()) {
            BlockPos q = p.relative(d); BlockState s = l.getBlockState(q); if (!ExoNet.machine(s)) continue;
            float[] a = anchor(l, s, q, d); // ponto em que o duto toca a maquina, em pixels a partir do canto do cabo
            float[] c = {8, 8, 8}; int x = d.getAxis().ordinal(), sg = d.getAxisDirection().getStep();
            float turn = 8 + sg * 5.6f; boolean bent = false; for (int i = 0; i < 3; i++) bent |= i != x && Math.abs(a[i] - 8) > .1f;
            // gola na saida do cabo
            float[] g = c.clone(); g[x] = 8 + sg * 3.6f; box(ps, v, light, g, x, 1, 3.6f, 3.6f, copper);
            if (!bent) run(ps, v, light, c, x, a[x], pipe);
            else {
                run(ps, v, light, c, x, turn, pipe); c[x] = turn; joint(ps, v, light, c, dark);
                for (int i = 0; i < 3; i++) if (i != x && Math.abs(a[i] - c[i]) > .1f) { run(ps, v, light, c, i, a[i], pipe); c[i] = a[i]; joint(ps, v, light, c, dark); }
                run(ps, v, light, c, x, a[x], pipe);
            }
            // flange presa na maquina e o plugue que entra nela
            float h = a[3], w = a[4]; float[] f = {a[0], a[1], a[2]}; f[x] = a[x] - sg * .8f; int up = x == 1 ? 2 : 1, side = 3 - x - up;
            float[] half = new float[3]; half[x] = .8f; half[up] = h; half[side] = w; cube(ps, v, light, f[0] - half[0], f[1] - half[1], f[2] - half[2], f[0] + half[0], f[1] + half[1], f[2] + half[2], pale);
            f[x] = a[x] + sg * .55f; half[x] = .6f; half[up] = Math.max(.7f, h - 1); half[side] = w - 1.2f; cube(ps, v, light, f[0] - half[0], f[1] - half[1], f[2] - half[2], f[0] + half[0], f[1] + half[1], f[2] + half[2], dark);
        }
    }
    /** {x, y, z, meia altura, meia largura} da flange. Cada maquina tem a sua superficie mais proxima. */
    private static float[] anchor(Level l, BlockState s, BlockPos q, Direction d) {
        float ex = 8 + d.getStepX() * 8, ey = 8 + d.getStepY() * 8, ez = 8 + d.getStepZ() * 8; boolean flat = d.getAxis().isHorizontal();
        if (s.getBlock() instanceof BenchBlock) return flat ? new float[]{ex, 10, ez, 1.7f, 3.4f} : d == Direction.DOWN ? new float[]{8, -5, 8, 2.6f, 2.6f} : new float[]{8, 25, 8, 2.6f, 2.6f}; // tampo da mesa
        if (s.getBlock() instanceof DockBlock || s.getBlock() instanceof DockPartBlock) return flat ? new float[]{ex - d.getStepX() * .3f, 2.4f, ez - d.getStepZ() * .3f, 2, 3.6f} : d == Direction.DOWN ? new float[]{8, -11, 8, 2.8f, 2.8f} : new float[]{ex, ey, ez, 2.8f, 2.8f};
        if (s.getBlock() instanceof RackBlock) {
            Direction back = s.getValue(MachineBlock.FACING).getOpposite(); int part = s.getValue(RackBlock.PART);
            if (d == back.getOpposite()) return new float[]{ex, part == 0 ? 5.5f : 8, ez, 2.8f, 2.8f}; // pelas costas, direto no poste
            if (!flat) return new float[]{8 + back.getStepX() * 5, d == Direction.DOWN ? -.8f : 16, 8 + back.getStepZ() * 5, 2, 2.6f};
            if (part == 0) return new float[]{ex, 1.1f, ez, 1, 3.4f}; // pelos lados, na chapa da base
            if (d != back) { float in = 5.2f; return new float[]{ex + d.getStepX() * in + back.getStepX() * 6.2f, 8, ez + d.getStepZ() * in + back.getStepZ() * 6.2f, 2, 1.6f}; } // de lado, contorna ate o poste
        }
        return new float[]{ex, ey, ez, 2.9f, 2.9f};
    }

    private static void joint(PoseStack ps, VertexConsumer v, int light, float[] c, TextureAtlasSprite t) { float r = 1.95f; cube(ps, v, light, c[0] - r, c[1] - r, c[2] - r, c[0] + r, c[1] + r, c[2] + r, t); }
    private static void run(PoseStack ps, VertexConsumer v, int light, float[] from, int axis, float to, TextureAtlasSprite t) {
        float[] m = from.clone(); m[axis] = (from[axis] + to) / 2; box(ps, v, light, m, axis, Math.abs(to - from[axis]) / 2, 1.5f, 1.5f, t);
    }
    private static void box(PoseStack ps, VertexConsumer v, int light, float[] c, int axis, float along, float h, float w, TextureAtlasSprite t) {
        float[] r = {h, h, w}; r[axis] = along; for (int i = 0; i < 3; i++) if (i != axis) r[i] = h; cube(ps, v, light, c[0] - r[0], c[1] - r[1], c[2] - r[2], c[0] + r[0], c[1] + r[1], c[2] + r[2], t);
    }
    private static void cube(PoseStack ps, VertexConsumer v, int light, float x0, float y0, float z0, float x1, float y1, float z1, TextureAtlasSprite t) {
        float[][] q = {{x1,y1,z0, x1,y0,z0, x0,y0,z0, x0,y1,z0, 0,0,-1}, {x0,y1,z1, x0,y0,z1, x1,y0,z1, x1,y1,z1, 0,0,1}, {x0,y1,z0, x0,y0,z0, x0,y0,z1, x0,y1,z1, -1,0,0},
                {x1,y1,z1, x1,y0,z1, x1,y0,z0, x1,y1,z0, 1,0,0}, {x0,y0,z1, x0,y0,z0, x1,y0,z0, x1,y0,z1, 0,-1,0}, {x0,y1,z0, x0,y1,z1, x1,y1,z1, x1,y1,z0, 0,1,0}};
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}}; var m = ps.last();
        for (float[] f : q) {
            // o cabo tem uma faixa no meio: ela acompanha o lado mais comprido de cada face
            float a = Math.abs(f[0] - f[3]) + Math.abs(f[1] - f[4]) + Math.abs(f[2] - f[5]), b = Math.abs(f[3] - f[6]) + Math.abs(f[4] - f[7]) + Math.abs(f[5] - f[8]); boolean turn = a > b;
            for (int i = 0; i < 4; i++) { float u = turn ? uv[i][1] : uv[i][0], w = turn ? uv[i][0] : uv[i][1]; v.addVertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).setColor(-1).setUv(t.getU(u), t.getV(w)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, f[12], f[13], f[14]); }
        }
    }
    private CouplerModel() {}
}

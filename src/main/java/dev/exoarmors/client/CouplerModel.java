package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.block.*;
import java.util.*;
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

    static void render(PoseStack ps, MultiBufferSource.BufferSource buf, Level l, List<BlockPos> ports, Vec3 cam, float pt) {
        boolean any = false;
        for (BlockPos p : ports) {
            if (dev.exoarmors.compat.Ships.distanceSqr(l, p, cam) > 64 * 64 || !l.isLoaded(p)) continue;
            any = true; ps.pushPose(); Pulses.put(ps, l, p, cam, pt); ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            draw(ps, buf.getBuffer(TYPE), l, p); ps.popPose();
        }
        if (any) buf.endBatch(TYPE);
    }
    static TextureAtlasSprite tex(String n) { return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ExoArmors.id("block/" + n)); }

    /** Recebe cada bloco do desenho, em pixels: o acoplador o desenha na hora, o Cabo Exo o guarda no modelo. */
    interface Cubes { void cube(float x0, float y0, float z0, float x1, float y1, float z1, TextureAtlasSprite t); }
    private static void draw(PoseStack ps, VertexConsumer v, Level l, BlockPos p) {
        int light = LevelRenderer.getLightColor(l, p); Cubes out = (x0, y0, z0, x1, y1, z1, t) -> cube(ps, v, light, x0, y0, z0, x1, y1, z1, t);
        out.cube(4.85f, 4.85f, 4.85f, 11.15f, 11.15f, 11.15f, tex("cable_core"));
        for (Direction d : Direction.values()) { BlockPos q = p.relative(d); BlockState s = l.getBlockState(q); if (ExoNet.machine(s)) duct(out, l, s, q, d, 1.5f, 1.5f, 3.6f, tex("copper")); }
    }
    /** Do miolo ate encostar na maquina, com joelhos se ela for mais baixa ou mais alta que o cabo. r e bend: grossura reta e dobrada; collar: gola na saida. */
    static void duct(Cubes out, net.minecraft.world.level.BlockGetter l, BlockState s, BlockPos q, Direction d, float r, float bend, float start, TextureAtlasSprite collar) {
        TextureAtlasSprite pipe = tex("cable_duct"), dark = tex("metal_dark"), pale = tex("metal_light");
        float[] a = anchor(s, d); // ponto em que o duto toca a maquina, em pixels a partir do canto do cabo
        float[] c = {8, 8, 8}; int x = d.getAxis().ordinal(), sg = d.getAxisDirection().getStep();
        float turn = 8 + sg * 5.15f; boolean bent = false; for (int i = 0; i < 3; i++) bent |= i != x && Math.abs(a[i] - 8) > .1f; if (bent) r = bend; float end = a[x] - sg * (Math.min(a[3], a[4]) > r + .1f ? .1f : 1.6f); // para dentro da flange, ou onde ela comeca se for fina: duas faces no mesmo plano piscariam
        float[] g = c.clone(); g[x] = 8 + sg * start; box(out, g, x, 1, r + .6f, r + .6f, collar);
        if (!bent) run(out, c, x, end, r, pipe);
        else {
            run(out, c, x, turn, r, pipe); c[x] = turn; float k = r + .42f; float[] from = c.clone(); // from ate c: o joelho em curso
            for (int i = 0; i < 3; i++) if (i != x && Math.abs(a[i] - c[i]) > .1f) {
                float[] was = c.clone(); c[i] = a[i]; if (Math.abs(c[i] - was[i]) <= 2 * k + .2f && Arrays.equals(from, was)) continue; // desnivel pequeno: um joelho so, em vez de dois que se cruzam
                joint(out, from, was, k, dark); if (Math.abs(c[i] - was[i]) > 2 * k + .2f) { run(out, was, i, c[i], r, pipe); from = c.clone(); } else from = was; k -= .06f;
            }
            joint(out, from, c, k, dark); if ((end - turn) * sg > 0) run(out, c, x, end, r, pipe);
        }
        // flange presa na maquina e o plugue que entra nela
        float h = a[3], w = a[4]; float[] f = {a[0], a[1], a[2]}; f[x] = a[x] - sg * .8f; int up = x == 1 ? 2 : 1, side = 3 - x - up;
        float[] half = new float[3]; half[x] = .8f; half[up] = Math.max(h, bent ? 0 : r + .4f); half[side] = w; out.cube(f[0] - half[0], f[1] - half[1], f[2] - half[2], f[0] + half[0], f[1] + half[1], f[2] + half[2], pale);
        f[x] = a[x] + sg * .55f; half[x] = .6f; half[up] = Math.max(.7f, h - 1.05f); half[side] = w - 1.25f; out.cube(f[0] - half[0], f[1] - half[1], f[2] - half[2], f[0] + half[0], f[1] + half[1], f[2] + half[2], dark);
    }
    /** {x, y, z, meia altura, meia largura} da flange. Cada maquina tem a sua superficie mais proxima. */
    private static float[] anchor(BlockState s, Direction d) {
        float ex = 8 + d.getStepX() * 8, ey = 8 + d.getStepY() * 8, ez = 8 + d.getStepZ() * 8; boolean flat = d.getAxis().isHorizontal();
        if (s.getBlock() instanceof BenchBlock) return flat ? new float[]{ex, 10, ez, 1.7f, 3.4f} : d == Direction.DOWN ? new float[]{8, -5, 8, 2.6f, 2.6f} : new float[]{8, 25, 8, 2.6f, 2.6f}; // tampo da mesa
        if (s.getBlock() instanceof DockBlock || s.getBlock() instanceof DockPartBlock) return flat ? new float[]{ex - d.getStepX() * .3f, 2.4f, ez - d.getStepZ() * .3f, 2, 3.6f} : d == Direction.DOWN ? new float[]{8, -11.06f, 8, 2.8f, 2.8f} : new float[]{ex, ey, ez, 2.8f, 2.8f};
        if (s.getBlock() instanceof RackBlock) {
            Direction back = s.getValue(MachineBlock.FACING).getOpposite(); int part = s.getValue(RackBlock.PART);
            if (d == back.getOpposite()) return new float[]{ex, part == 0 ? 5.5f : 8, ez, 2.8f, 2.8f}; // pelas costas, direto no poste
            if (!flat) return new float[]{8 + back.getStepX() * 5, d == Direction.DOWN ? -.8f : 16, 8 + back.getStepZ() * 5, 2, 2.6f};
            if (part == 0) return new float[]{ex, 1.1f, ez, 1, 3.4f}; // pelos lados, na chapa da base
            if (d != back) { float in = 5.2f; return new float[]{ex + d.getStepX() * in + back.getStepX() * 6.2f, 8, ez + d.getStepZ() * in + back.getStepZ() * 6.2f, 1.9f, 1.6f}; } // de lado, contorna ate o poste
        }
        if (s.getBlock() instanceof FabPartBlock) { // base e teto recuam um pouco da borda do bloco, e mais nos cantos
            int i = s.getValue(FabPartBlock.CELL), cx = i % 3 - 1, cz = i / 3 % 3 - 1; boolean low = i < 9, edge = cx != 0 && cz != 0; float out = edge ? 3.3f - (low ? 0 : .6f) : 0, in = low ? edge ? 2.9f : 1.4f : edge ? 3 : .8f;
            return !flat ? new float[]{8 + cx * out, ey, 8 + cz * out, 2, 2} : new float[]{ex + d.getStepX() * in + (d.getStepX() == 0 ? cx * out : 0), low ? 5.5f : 10, ez + d.getStepZ() * in + (d.getStepZ() == 0 ? cz * out : 0), 1.8f, edge ? 1.9f : 3.2f};
        }
        return new float[]{ex, ey, ez, 2.9f, 2.9f};
    }

    private static void joint(Cubes out, float[] a, float[] b, float r, TextureAtlasSprite t) { out.cube(Math.min(a[0], b[0]) - r, Math.min(a[1], b[1]) - r, Math.min(a[2], b[2]) - r, Math.max(a[0], b[0]) + r, Math.max(a[1], b[1]) + r, Math.max(a[2], b[2]) + r, t); }
    private static void run(Cubes out, float[] from, int axis, float to, float r, TextureAtlasSprite t) { float[] m = from.clone(); m[axis] = (from[axis] + to) / 2; box(out, m, axis, Math.abs(to - from[axis]) / 2, r, r, t); }
    static void box(Cubes out, float[] c, int axis, float along, float h, float w, TextureAtlasSprite t) { float[] r = {h, h, w}; r[axis] = along; for (int i = 0; i < 3; i++) if (i != axis) r[i] = h; out.cube(c[0] - r[0], c[1] - r[1], c[2] - r[2], c[0] + r[0], c[1] + r[1], c[2] + r[2], t); }
    private static void cube(PoseStack ps, VertexConsumer v, int light, float x0, float y0, float z0, float x1, float y1, float z1, TextureAtlasSprite t) {
        for (float[] f : faces(x0, y0, z0, x1, y1, z1)) quad(ps.last(), v, light, f, t);
    }
    /** Seis faces: quatro cantos e a normal. */
    static float[][] faces(float x0, float y0, float z0, float x1, float y1, float z1) {
        return new float[][]{{x1,y1,z0, x1,y0,z0, x0,y0,z0, x0,y1,z0, 0,0,-1}, {x0,y1,z1, x0,y0,z1, x1,y0,z1, x1,y1,z1, 0,0,1}, {x0,y1,z0, x0,y0,z0, x0,y0,z1, x0,y1,z1, -1,0,0},
                {x1,y1,z1, x1,y0,z1, x1,y0,z0, x1,y1,z0, 1,0,0}, {x0,y0,z1, x0,y0,z0, x1,y0,z0, x1,y0,z1, 0,-1,0}, {x0,y1,z0, x0,y1,z1, x1,y1,z1, x1,y1,z0, 0,1,0}};
    }
    private static final float[][] UV = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
    static void quad(PoseStack.Pose m, VertexConsumer v, int light, float[] f, TextureAtlasSprite t) {
            // o cabo tem uma faixa no meio: ela acompanha o lado mais comprido de cada face
            float a = Math.abs(f[0] - f[3]) + Math.abs(f[1] - f[4]) + Math.abs(f[2] - f[5]), b = Math.abs(f[3] - f[6]) + Math.abs(f[4] - f[7]) + Math.abs(f[5] - f[8]); boolean turn = a > b;
            for (int i = 0; i < 4; i++) { float u = turn ? UV[i][1] : UV[i][0], w = turn ? UV[i][0] : UV[i][1]; v.addVertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).setColor(-1).setUv(t.getU(u), t.getV(w)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, f[12], f[13], f[14]); }
    }
    private CouplerModel() {}
}

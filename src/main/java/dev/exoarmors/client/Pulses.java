package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.block.*;
import dev.exoarmors.net.Net;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** O que passa por dentro dos Cabos Exo: a energia enche a janela do cabo e some devagar quando o fluxo para; uma entrega leva o proprio item. */
final class Pulses {
    /** Cabo com energia. Cada braco (0 a 5, na ordem de Direction) e o miolo (6) tem a sua luz: intensidade desejada, a de agora e ate quando vale. */
    private static final class Fill { final float[] want = new float[7], now = new float[7]; final long[] until = new long[7]; /** A rede dele, quao cheia ele mostra agora, e o que ha para desenhar: bits 0 a 5 os bracos, 6 a 11 as janelas do miolo. */ Grid net; float full; int parts = -1; }
    /** Uma rede inteira, contada pelo servidor. */
    private static final class Grid { float level; long heard; }
    private static final Map<Integer, Grid> NETS = new HashMap<>();
    private static void light(BlockPos p, int part, float power, long now, int ticks) { if (FILLS.size() >= 16_384) return; Fill f = FILLS.computeIfAbsent(p.asLong(), k -> new Fill()); f.want[part] = now < f.until[part] - 25 ? Math.max(f.want[part], power) : power; f.until[part] = Math.max(f.until[part], now + ticks); }
    /** Acende so o trecho entre dois vizinhos do caminho. */
    private static void light(BlockPos a, BlockPos b, float power, long now, int ticks) { Direction d = Direction.fromDelta(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ()); if (d == null) return; light(a, d.ordinal(), power, now, ticks); light(a, 6, power, now, ticks); light(b, d.getOpposite().ordinal(), power, now, ticks); light(b, 6, power, now, ticks); }
    private record Run(Net.Pulse p, long born) {}
    private static final Long2ObjectOpenHashMap<Fill> FILLS = new Long2ObjectOpenHashMap<>(); private static final List<Run> ITEMS = new ArrayList<>(); private static float last;
    private static final Direction[] SIDES = Direction.values();
    private static final RenderType TYPE = RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS), SOLID = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS); // com shaders, opaca: o brilho vira a intensidade da cor
    static void add(Net.Pulse p) {
        var l = Minecraft.getInstance().level; if (l == null || p.path().size() < 2) return; long now = l.getGameTime(); if (!p.item().isEmpty()) { if (ITEMS.size() < 64) ITEMS.add(new Run(p, now)); return; }
        for (int i = 0; i + 1 < p.path().size(); i++) light(p.path().get(i), p.path().get(i + 1), p.power(), now, 50);
    }
    /** A reserva inteira acende aos poucos: um tantinho de energia ja aparece, e cheia ela brilha por completo. */
    static void charge(Net.Charge c) {
        var l = Minecraft.getInstance().level; if (l == null) return; Grid n = NETS.computeIfAbsent(c.net(), k -> new Grid()); n.heard = l.getGameTime(); n.level = c.level() <= 0 ? 0 : (float) Math.pow(c.level() / (double) ExoGrid.STEPS, .6);
        for (long p : c.cables()) { if (FILLS.size() >= 16_384) break; Fill f = FILLS.computeIfAbsent(p, k -> new Fill()); f.net = n; }
    }
    static void clear() { FILLS.clear(); ITEMS.clear(); NETS.clear(); }
    /** O que este cabo mostra: bracos que vao ate outro cabo e lados do miolo sem nada ligado. */
    private static int parts(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p); if (!(s.getBlock() instanceof CableBlock)) return l.isLoaded(p) ? -1 : 0; if (s.getValue(CableBlock.COVER) == 2 && !Covers.reveal) return 0; int m = 0;
        for (Direction d : Direction.values()) if (!s.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) m |= 64 << d.ordinal(); else if (l.getBlockState(p.relative(d)).getBlock() instanceof CableBlock) m |= 1 << d.ordinal(); return m;
    }
    static void render(PoseStack ps, MultiBufferSource.BufferSource buf, Level l, Vec3 cam, float pt) {
        if (FILLS.isEmpty() && ITEMS.isEmpty()) return; long now = l.getGameTime(); float t = now % 72000 + pt, dt = Mth.clamp(t - last, 0, 3); last = t; BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); VertexConsumer v = null; TextureAtlasSprite tex = CouplerModel.tex("cable_energy"); var look = Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
        NETS.values().removeIf(n -> now - n.heard > 300 || now < n.heard);
        for (var it = FILLS.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            var e = it.next(); Fill f = e.getValue(); long key = e.getLongKey(); boolean live = f.net != null && now - f.net.heard <= 300 && now >= f.net.heard, any = live; float want = live ? f.net.level : 0; f.full += Mth.clamp(want - f.full, -dt * .03f, dt * .03f); any |= f.full > .01f; if (!live && f.full <= .01f) f.net = null;
            for (int i = 0; i < 7; i++) { if (f.until[i] == 0 && f.now[i] == 0) continue; float to = now < f.until[i] && now > f.until[i] - 200 ? f.want[i] : 0; f.now[i] += Mth.clamp(to - f.now[i], -dt * .04f, dt * .1f); any |= to > 0 || f.now[i] > .01f; } if (!any) { it.remove(); continue; }
            p.set(key); if (dev.exoarmors.compat.Ships.distanceSqr(l, p, cam) > 48 * 48) continue; if (f.parts < 0 || (now + key * 7 & 7) == 0) { f.parts = parts(l, p); if (f.parts < 0) { it.remove(); continue; } } if (f.parts == 0) continue; // o mundo so e consultado de vez em quando
            float rx = (float) (p.getX() - cam.x), ry = (float) (p.getY() - cam.y), rz = (float) (p.getZ() - cam.z); boolean ship = dev.exoarmors.compat.Ships.frame(l, p, pt) != null; if (!ship && (rx + .5f) * look.x() + (ry + .5f) * look.y() + (rz + .5f) * look.z() < -1) continue; // atras da camera
            if (v == null) v = buf.getBuffer(Meshes.packs ? SOLID : TYPE); if (ship) { ps.pushPose(); put(ps, l, p, cam, pt); ps.scale(1 / 16f, 1 / 16f, 1 / 16f); }
            for (Direction d : SIDES) {
                int o = d.ordinal(); boolean arm = (f.parts >> o & 1) != 0; if (!arm && (f.parts >> o + 6 & 1) == 0) continue; float k = Math.max(f.full, f.now[arm ? o : 6]); if (k <= .01f) continue;
                int g = (int) (255 * Mth.clamp(k, 0, 1)), c = Meshes.packs ? 0xFF000000 | g << 16 | g << 8 | g : g << 24 | 0xFFFFFF; for (float[] w : arm ? ARMS[o] : CORE[o]) if (ship) window(ps.last(), v, w, tex, c); else window(v, w, rx, ry, rz, tex, c);
            }
            if (ship) ps.popPose();
        }
        if (v != null) buf.endBatch(Meshes.packs ? SOLID : TYPE);
        ITEMS.removeIf(r -> now < r.born || (now - r.born) * .22f > r.p.path().size());
        for (Run r : ITEMS) {
            List<BlockPos> path = r.p.path(); float at = (now - r.born + pt) * .22f; int i = (int) at; if (i >= path.size() - 1) continue; light(path.get(i), path.get(i + 1), .8f, now, 4); Vec3 c = dev.exoarmors.compat.Ships.seen(l, path.get(i).getCenter().lerp(path.get(i + 1).getCenter(), at - i), pt); if (c.distanceToSqr(cam) > 48 * 48) continue;
            ps.pushPose(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z); ps.mulPose(Axis.YP.rotationDegrees((now % 360 + pt) * 5)); ps.scale(.7f, .7f, .7f); int light = LevelRenderer.getLightColor(l, path.get(i)); Minecraft.getInstance().getItemRenderer().renderStatic(r.p.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, l, 0); ps.popPose();
        }
        if (!ITEMS.isEmpty()) buf.endBatch();
    }
    /** Leva o desenho ao canto do bloco, com o giro do navio se ele estiver num. */
    static void put(PoseStack ps, Level l, BlockPos p, Vec3 cam, float pt) { var f = dev.exoarmors.compat.Ships.frame(l, p, pt); if (f == null) { ps.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z); return; } ps.translate(f.at().x - cam.x, f.at().y - cam.y, f.at().z - cam.z); ps.mulPose(f.turn()); }
    /** Janelas acesas, um fio acima do vidro: as quatro de um braco, ou a do miolo daquele lado. */
    private static void window(PoseStack.Pose m, VertexConsumer v, float[] f, TextureAtlasSprite tex, int c) {
        for (int i = 0; i < 4; i++) v.addVertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).setColor(c).setUv(tex.getU(f[15 + i * 2]), tex.getV(f[16 + i * 2])).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(m, f[12], f[13], f[14]);
    }
    /** O mesmo fora de navios: sem conta de matriz, e so as janelas viradas para a camera. */
    private static void window(VertexConsumer v, float[] f, float x, float y, float z, TextureAtlasSprite tex, int c) {
        if ((x + f[0] / 16) * f[12] + (y + f[1] / 16) * f[13] + (z + f[2] / 16) * f[14] >= 0) return;
        for (int i = 0; i < 4; i++) v.addVertex(x + f[i * 3] / 16, y + f[i * 3 + 1] / 16, z + f[i * 3 + 2] / 16, c, tex.getU(f[15 + i * 2]), tex.getV(f[16 + i * 2]), OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, f[12], f[13], f[14]);
    }
    /** Cantos, normal e uv de cada janela, por direcao; medidas da textura do cabo em tools/gen_data.py. */
    private static final float[][][] ARMS = new float[6][][], CORE = new float[6][][];
    static {
        for (Direction d : Direction.values()) {
            int x = d.getAxis().ordinal(); boolean up = d.getAxisDirection() == Direction.AxisDirection.POSITIVE; float[] a = {5.48f, 5.48f, 5.48f}, b = {10.52f, 10.52f, 10.52f}; a[x] = up ? 12 : 1; b[x] = up ? 15 : 4; List<float[]> l = new ArrayList<>();
            for (float[] f : CouplerModel.faces(a[0], a[1], a[2], b[0], b[1], b[2])) if (Math.abs(f[12 + x]) < .5f) { int w = 0; while (w == x || Math.abs(f[12 + w]) > .5f) w++; for (int i = 0; i < 4; i++) f[i * 3 + w] = f[i * 3 + w] < 8 ? 6.75f : 9.25f; l.add(uv(f, x, w)); } ARMS[d.ordinal()] = l.toArray(new float[0][]);
            float[] p = {6.6f, 6.6f, 6.6f}, q = {9.4f, 9.4f, 9.4f}; p[x] = up ? 10.92f : 5.08f; q[x] = p[x]; for (float[] f : CouplerModel.faces(p[0], p[1], p[2], q[0], q[1], q[2])) if (f[12 + x] * (up ? 1 : -1) > .5f) CORE[d.ordinal()] = new float[][]{uv(f, (x + 1) % 3, (x + 2) % 3)};
        }
    }
    /** A textura corre no sentido do cabo. */
    private static float[] uv(float[] f, int along, int side) { float[] o = Arrays.copyOf(f, 23); for (int i = 0; i < 4; i++) { o[15 + i * 2] = Mth.clamp(f[i * 3 + along] / 16, 0, 1); o[16 + i * 2] = Mth.clamp((f[i * 3 + side] - 6) / 16, 0, 1); } return o; }
    private Pulses() {}
}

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
    private static final class Fill { final float[] want = new float[7], now = new float[7]; final long[] until = new long[7]; }
    private static void light(BlockPos p, int part, float power, long now, int ticks) { if (FILLS.size() >= 4096) return; Fill f = FILLS.computeIfAbsent(p.asLong(), k -> new Fill()); f.want[part] = now < f.until[part] - 25 ? Math.max(f.want[part], power) : power; f.until[part] = Math.max(f.until[part], now + ticks); }
    /** Acende so o trecho entre dois vizinhos do caminho. */
    private static void light(BlockPos a, BlockPos b, float power, long now, int ticks) { Direction d = Direction.fromDelta(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ()); if (d == null) return; light(a, d.ordinal(), power, now, ticks); light(a, 6, power, now, ticks); light(b, d.getOpposite().ordinal(), power, now, ticks); light(b, 6, power, now, ticks); }
    private record Run(Net.Pulse p, long born) {}
    private static final Long2ObjectOpenHashMap<Fill> FILLS = new Long2ObjectOpenHashMap<>(); private static final List<Run> ITEMS = new ArrayList<>(); private static float last;
    private static final RenderType TYPE = RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS), SOLID = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS); // com shaders, opaca: o brilho vira a intensidade da cor
    static void add(Net.Pulse p) {
        var l = Minecraft.getInstance().level; if (l == null || p.path().size() < 2) return; long now = l.getGameTime(); if (!p.item().isEmpty()) { if (ITEMS.size() < 64) ITEMS.add(new Run(p, now)); return; }
        for (int i = 0; i + 1 < p.path().size(); i++) light(p.path().get(i), p.path().get(i + 1), p.power(), now, 50);
    }
    static void clear() { FILLS.clear(); ITEMS.clear(); }
    static void render(PoseStack ps, MultiBufferSource.BufferSource buf, Level l, Vec3 cam, float pt) {
        if (FILLS.isEmpty() && ITEMS.isEmpty()) return; long now = l.getGameTime(); float t = now % 72000 + pt, dt = Mth.clamp(t - last, 0, 3); last = t; BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); VertexConsumer v = null; TextureAtlasSprite tex = CouplerModel.tex("cable_energy");
        for (var it = FILLS.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            var e = it.next(); Fill f = e.getValue(); boolean any = false; for (int i = 0; i < 7; i++) { float to = now < f.until[i] && now > f.until[i] - 200 ? f.want[i] : 0; f.now[i] += Mth.clamp(to - f.now[i], -dt * .04f, dt * .1f); any |= to > 0 || f.now[i] > .01f; } if (!any) { it.remove(); continue; }
            p.set(e.getLongKey()); if (dev.exoarmors.compat.Ships.distanceSqr(l, p, cam) > 48 * 48) continue; BlockState s = l.getBlockState(p); if (!(s.getBlock() instanceof CableBlock) || s.getValue(CableBlock.COVER) == 2 && !Covers.reveal) continue;
            if (v == null) v = buf.getBuffer(Meshes.packs ? SOLID : TYPE); ps.pushPose(); put(ps, l, p, cam, pt); ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            for (Direction d : Direction.values()) {
                int x = d.getAxis().ordinal(), sg = d.getAxisDirection().getStep(); boolean arm = s.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d)) && l.getBlockState(p.relative(d)).getBlock() instanceof CableBlock; float k = f.now[arm ? d.ordinal() : 6]; if (k <= .01f || !arm && s.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) continue; int g = (int) (255 * Mth.clamp(k, 0, 1)), c = Meshes.packs ? 0xFF000000 | g << 16 | g << 8 | g : g << 24 | 0xFFFFFF; float[] a = {arm ? 5.58f : 6.7f, arm ? 5.58f : 6.7f, arm ? 5.58f : 6.7f}, b = {16 - a[0], 16 - a[1], 16 - a[2]};
                if (sg > 0) { a[x] = 10.9f; b[x] = arm ? 16 : 11; } else { a[x] = arm ? 0 : 5; b[x] = 5.1f; } box(ps.last(), v, a, b, x, arm, tex, c); // braco cheio, ou so a janela do miolo
            }
            ps.popPose();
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
    /** Caixa de energia; as pontas de um braco ficam escondidas e nao sao desenhadas. A textura corre no sentido do cabo. */
    private static void box(PoseStack.Pose m, VertexConsumer v, float[] a, float[] b, int axis, boolean arm, TextureAtlasSprite tex, int c) {
        for (float[] f : CouplerModel.faces(a[0], a[1], a[2], b[0], b[1], b[2])) {
            float n = Math.abs(f[12 + axis]); if (arm == n > .5f) continue; for (int i = 0; i < 4; i++) { float along = f[i * 3 + axis], side = 0; for (int k = 0; k < 3; k++) if (k != axis && Math.abs(f[12 + k]) < .5f) side = f[i * 3 + k]; float u = arm ? (along - a[axis]) / 16 : (f[i * 3 + (axis + 1) % 3] - 5) / 16, w = arm ? (side - 5) / 16 : (f[i * 3 + (axis + 2) % 3] - 5) / 16; v.addVertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).setColor(c).setUv(tex.getU(u), tex.getV(w)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(m, f[12], f[13], f[14]); }
        }
    }
    private Pulses() {}
}

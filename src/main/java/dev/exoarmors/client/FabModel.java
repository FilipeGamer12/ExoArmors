package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.block.*;
import dev.exoarmors.data.Paint;
import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.*;

/** Estacao de fabricacao: quatro bracos no teto montam a peca, placa por placa, no ritmo da fila da bancada. */
public final class FabModel implements BlockEntityRenderer<FabBlockEntity> {
    static final ModelLayerLocation ONE = new ModelLayerLocation(ExoArmors.id("fab1"), "main"), TWO = new ModelLayerLocation(ExoArmors.id("fab2"), "main");
    private static final int[] LIGHT = {0xFF9E3C, 0x46FFC8}; private static final float L1 = 12, L2 = 12, L3 = 6, TOP = -54, BASE = 8;
    private final ModelPart[] roots; private final ResourceLocation[] tex = {ExoArmors.id("textures/suit/fab1.png"), ExoArmors.id("textures/suit/fab2.png")}, glow = {ExoArmors.id("textures/suit/fab1_glow.png"), ExoArmors.id("textures/suit/fab2_glow.png")};
    FabModel(ModelPart a, ModelPart b) { roots = new ModelPart[]{a, b}; }

    /** Apontando para qualquer parte, o contorno e o da maquina inteira. */
    static void outline(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block e) {
        var l = Minecraft.getInstance().level; if (l == null) return; var p = e.getTarget().getBlockPos(); var s = l.getBlockState(p); var c = s.getBlock() instanceof FabPartBlock ? FabPartBlock.center(s, p) : p; var m = l.getBlockState(c); if (!(m.getBlock() instanceof FabBlock)) return; e.setCanceled(true);
        Vec3 o = Vec3.atLowerCornerOf(c).subtract(e.getCamera().getPosition()); var v = e.getMultiBufferSource().getBuffer(RenderType.lines()); var q = e.getPoseStack().last(); float x = (float) o.x, y = (float) o.y, z = (float) o.z;
        for (float[] f : edges(m.getValue(MachineBlock.FACING))) { v.addVertex(q, f[0] + x, f[1] + y, f[2] + z).setColor(0, 0, 0, .4f).setNormal(q, f[6], f[7], f[8]); v.addVertex(q, f[3] + x, f[4] + y, f[5] + z).setColor(0, 0, 0, .4f).setNormal(q, f[6], f[7], f[8]); }
    }
    /** As linhas do contorno: dois pontos e o rumo. Acha-las custa milissegundos, entao isso so acontece uma vez por direcao. */
    private static float[][] edges(net.minecraft.core.Direction d) {
        int k = d.get2DDataValue(); if (EDGES[k] == null) { var l = new java.util.ArrayList<float[]>(); FabPartBlock.whole(d).forAllEdges((x0, y0, z0, x1, y1, z1) -> { Vec3 n = new Vec3(x1 - x0, y1 - y0, z1 - z0).normalize(); l.add(new float[]{(float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, (float) n.x, (float) n.y, (float) n.z}); }); EDGES[k] = l.toArray(float[][]::new); } return EDGES[k];
    }
    private static final float[][][] EDGES = new float[4][][];
    @Override public void render(FabBlockEntity f, float pt, PoseStack ps, MultiBufferSource buf, int light0, int overlay) {
        var l = f.getLevel(); if (l == null || !(f.getBlockState().getBlock() instanceof FabBlock)) return; int k = f.tier() - 1, c = LIGHT[k]; ModelPart root = roots[k]; lit = f.on; float part = SuitAnim.part(l, pt); long now = SuitAnim.now(l); float t = now % 72000 + part; int light = LevelRenderer.getLightColor(l, f.getBlockPos().above());
        float dt = f.lastTime < 0 ? 99 : Mth.clamp(t - f.lastTime, 0, 4); f.lastTime = t; boolean busy = !f.job.isEmpty(); float done = busy ? Math.min(1, f.done + Math.max(0, l.getGameTime() - f.at + pt) / Math.max(1, f.time)) : 0;
        ps.pushPose(); ps.translate(.5, 0, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - f.getBlockState().getValue(MachineBlock.FACING).toYRot())); ps.scale(-1, -1, 1);
        both(ps, buf, root.getChild("body"), k, light); both(ps, buf, root.getChild("console"), k, light); if (lit && Meshes.near(f.getBlockPos(), 28) && !Meshes.shadow()) { readout(ps, buf, busy, done, c, t); VertexConsumer v = Energy.to(buf); Renderers.box(ps, v, (-4 + 8 * f.fill) / 16, -14.2f / 16, -24.25f / 16, 4 / 16f, -13.9f / 16, -24.15f / 16, 0x2A3440, .8f); Renderers.box(ps, v, -4 / 16f, -14.2f / 16, -24.27f / 16, (-4 + 8 * f.fill) / 16, -13.9f / 16, -24.16f / 16, f.fill < .15f ? 0xFF6A4A : 0x54F0DC, .95f); } // carga no alto do painel
        f.beam = Mth.clamp(f.beam + (busy ? dt : -dt) * .07f, 0, 1); if (busy) piece(f, ps, buf, l, done, t, c);
        for (int i = 0; i < 4; i++) arm(f, root, ps, buf, k, light, i, busy, done, t, dt, c);
        long gone = l.getGameTime() - f.ready; float flash = gone >= 0 && gone < 16 ? 1 - (gone + pt) / 16 : 0; if (f.beam > 0 || flash > 0) beam(ps, buf, t, Math.max(f.beam, flash) * (k == 0 ? .9f : .6f), flash, c);
        // o vidro por ultimo, para nao esconder o que esta dentro
        Meshes.glass(root.getChild("glass"), ps, buf, tex[k], light, k == 0 ? 0x2AFFFFFF : 0x1AFFFFFF); if (f.glass != k + 1) { f.glass = k + 1; GlassModel.redo(f.getBlockPos().offset(-1, 0, -1), f.getBlockPos().offset(1, 3, 1)); } ps.popPose();
    }
    private void both(PoseStack ps, MultiBufferSource buf, ModelPart m, int k, int light) { Meshes.draw(m, ps, buf.getBuffer(RenderType.entityCutoutNoCull(tex[k])), tex[k], light, -1); if (lit) Meshes.glow(m, ps, buf.getBuffer(RenderType.eyes(glow[k])), glow[k], LightTexture.FULL_BRIGHT, -1); } private static boolean lit; // sem energia, as luzes apagam
    private static void readout(PoseStack ps, MultiBufferSource buf, boolean busy, float done, int c, float t) {
        VertexConsumer v = Energy.to(buf); for (int i = 0; i < 14; i++) { float x = -3.9f + i * .56f; boolean on = busy ? i < done * 14 : i == (int) (t * .15f) % 14; Renderers.box(ps, v, x / 16, -11.2f / 16, -24.25f / 16, (x + .4f) / 16, -10.4f / 16, -24.15f / 16, c, on ? .95f : .14f); }
        for (int i = 0; i < 9; i++) { float h = busy ? .3f + 1.1f * Math.abs(Mth.sin(t * .2f + i)) : .15f, x = -3.6f + i * .84f; Renderers.box(ps, v, x / 16, (-12.4f - h) / 16, -24.25f / 16, (x + .5f) / 16, -12.3f / 16, -24.15f / 16, c, .7f); }
    }
    private static final float HIGH = -52, LOW = -9.8f; private static float wide(float y) { return Mth.lerp((y - HIGH) / (LOW - HIGH), 2.4f, 11.5f); }
    /** Feixe trator: um cone de luz do emissor do teto ate a plataforma, com faixas e poeira subindo por ele. */
    private static void beam(PoseStack ps, MultiBufferSource buf, float t, float a, float flash, int c) {
        VertexConsumer v = Energy.to(buf); var m = ps.last().pose(); int pale = ShieldFx.mixWhite(c, .55f); float hum = .92f + .08f * Mth.sin(t * .35f);
        for (int k = 0; k < 3; k++) { float s = 1 - k * .3f; cone(m, v, HIGH, LOW, wide(HIGH) * s, wide(LOW) * s, k == 2 ? pale : c, a * hum * (.2f + .05f * k), a * hum * (.05f + .02f * k)); } // tres cascas: mais claro no miolo
        for (int k = 0; k < 5; k++) { float u = ((t * .011f + k / 5f) % 1), y = Mth.lerp(u, LOW, HIGH + 4), y1 = Math.max(HIGH, y - 1.6f), fade = Mth.sin(u * Mth.PI) * a * .34f; cone(m, v, y1, y, wide(y1) * 1.01f, wide(y) * 1.01f, pale, 0, fade); }
        for (int k = 0; k < 26; k++) { float u = (t * (.006f + .007f * hash(k, 3)) + hash(k, 1)) % 1, y = Mth.lerp(u, LOW, HIGH + 6), an = hash(k, 2) * Mth.TWO_PI + t * .02f + u * 2.4f, r = wide(y) * (.25f + .68f * hash(k, 5)), s = .12f + .16f * hash(k, 7), x = Mth.cos(an) * r, z = Mth.sin(an) * r; Renderers.box(ps, v, (x - s) / 16, (y - s) / 16, (z - s) / 16, (x + s) / 16, (y + s) / 16, (z + s) / 16, pale, a * .8f * Mth.sin(u * Mth.PI)); }
        ring(m, v, LOW + .1f, wide(LOW) * .93f, wide(LOW) * 1.04f, c, a * .55f); if (flash > 0) cone(m, v, HIGH, LOW, wide(HIGH) * 1.2f, wide(LOW) * 1.2f, pale, flash * .6f, flash * .5f);
    }
    private static final int SIDES = 28;
    private static void cone(org.joml.Matrix4f m, VertexConsumer v, float y0, float y1, float r0, float r1, int rgb, float a0, float a1) {
        int c0 = (int) (255 * Mth.clamp(a0, 0, 1)) << 24 | rgb, c1 = (int) (255 * Mth.clamp(a1, 0, 1)) << 24 | rgb;
        for (int i = 0; i < SIDES; i++) { float p = i * Mth.TWO_PI / SIDES, q = (i + 1) * Mth.TWO_PI / SIDES; v.addVertex(m, Mth.cos(p) * r0 / 16, y0 / 16, Mth.sin(p) * r0 / 16).setColor(c0); v.addVertex(m, Mth.cos(p) * r1 / 16, y1 / 16, Mth.sin(p) * r1 / 16).setColor(c1); v.addVertex(m, Mth.cos(q) * r1 / 16, y1 / 16, Mth.sin(q) * r1 / 16).setColor(c1); v.addVertex(m, Mth.cos(q) * r0 / 16, y0 / 16, Mth.sin(q) * r0 / 16).setColor(c0); }
    }
    private static void ring(org.joml.Matrix4f m, VertexConsumer v, float y, float r0, float r1, int rgb, float a) { cone(m, v, y - .05f, y, r0, r1, rgb, 0, a); }
    /** Meia largura, altura e profundidade de cada peca, em pixels do modelo, com folga para asas e tanques. */
    private static final float[][] HALF = {{5.2f, 5.6f, 5.6f}, {9.4f, 7.2f, 6.4f}, {5.2f, 7.6f, 4.4f}, {4.8f, 4.8f, 4.6f}}; private static final float[] SCALE = {1.5f, 1.05f, 1.3f, 1.5f}, MID = {-.26f, .32f, .98f, 1.28f};
    /** Nucleo Nano: a MK4 inteira e montada dos pes a cabeca, o nucleo surge no peito e ela se desmancha para dentro dele. */
    private static void core(PoseStack ps, MultiBufferSource buf, net.minecraft.world.level.Level l, float done, float t, net.minecraft.world.item.ItemStack item) {
        Paint paint = Paint.standard(dev.exoarmors.SuitType.MK4); float k = .9375f, gone = Mth.clamp((done - .8f) / .15f, 0, 1), show = Mth.clamp((done - .72f) / .08f, 0, 1); int[] order = {3, 2, 1, 0};
        if (gone < 1 && ExoSuitModel.get(dev.exoarmors.SuitType.MK4) instanceof NanoSuitModel m) {
            ps.pushPose(); ps.scale(k, k, k); ps.translate(0, -.5f, 0); m.neutral(); for (int j = 0; j < 4; j++) { int s = order[j]; float in = Mth.clamp(done / .72f * 4 - j, 0, 1), out = 1 - Mth.clamp(gone * 2.2f - j * .4f, 0, 1), c = Math.min(in, out); if (c <= .01f) continue; m.cover(s, c); m.draw(ps, buf, LightTexture.FULL_BRIGHT, s, Math.max(0, done * 6 - 4), false, paint); } ps.popPose();
            if (gone > 0) for (int i = 0; i < 8; i++) { float an = i * Mth.PI / 4, y = (i % 4 - 1.5f) * .3f; NanoFx.stream(ps, buf, new Vec3(Mth.cos(an) * .52, y * 1.5, Mth.sin(an) * .3), new Vec3(0, -.06, 0), Mth.sin(gone * Mth.PI), t, paint.light(), i * 17, false); }
        }
        if (show <= 0) return; ps.pushPose(); ps.translate(0, -.06f, 0); float s = (.4f + .3f * gone) * show * (1 + .04f * Mth.sin(t * .4f)); ShieldFx.orb(ps, buf, .16f + .2f * Mth.sin(gone * Mth.PI), paint.light(), .7f * show); ps.scale(-s, -s, s); Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ps, buf, l, 0); ps.popPose();
    }
    private static float height(float t) { return -27.5f + 2 * Mth.sin(t * .035f); }
    /** A peca no centro da capsula: armaduras em tamanho quase real, o resto como item. */
    private static void piece(FabBlockEntity f, PoseStack ps, MultiBufferSource buf, net.minecraft.world.level.Level l, float done, float t, int c) {
        ps.pushPose(); ps.translate(0, height(t) / 16, 0); ps.mulPose(Axis.YP.rotationDegrees(t * .8f % 360));
        if (f.job.is(dev.exoarmors.Reg.NANO_CORE.get())) core(ps, buf, l, done, t, f.job);
        else if (f.job.getItem() instanceof ExoArmorItem a) { int slot = DockBlockEntity.slot(a.getEquipmentSlot()); ps.scale(SCALE[slot], SCALE[slot], SCALE[slot]); ps.translate(0, -MID[slot], 0); ExoSuitModel.get(a.suit).built(ps, buf, LightTexture.FULL_BRIGHT, slot, done, Paint.of(f.job)); }
        else { float g = .3f + .65f * done; ps.scale(-g, -g, g); Minecraft.getInstance().getItemRenderer().renderStatic(f.job, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ps, buf, l, 0); }
        ps.popPose();
    }
    /** Distancia do eixo ate a superficie da peca, no rumo (dx, dz), com a peca girada como esta agora; olha um pouco para os lados, por causa da grossura do braco. */
    private static float surface(FabBlockEntity f, float dx, float dz, float t) {
        boolean core = f.job.is(dev.exoarmors.Reg.NANO_CORE.get()); if (core && f.done > .88f) return 7; if (!core && !(f.job.getItem() instanceof ExoArmorItem)) return 8; int s = f.job.getItem() instanceof ExoArmorItem a ? DockBlockEntity.slot(a.getEquipmentSlot()) : 1; float r = 0, hx = core ? 9.2f : HALF[s][0] * SCALE[s], hz = core ? 5.4f : HALF[s][2] * SCALE[s];
        for (int i = -2; i <= 2; i++) { float an = (float) Mth.atan2(dx, dz) + i * .09f - (t * .8f % 360) * Mth.DEG_TO_RAD, lx = Math.abs(Mth.sin(an)), lz = Math.abs(Mth.cos(an)); r = Math.max(r, Math.min(hx / Math.max(lx, .001f), hz / Math.max(lz, .001f))); } return r;
    }
    /** Tres segmentos: os dois de cima se dobram para fora, por cima da peca, e a ponta entra deitada ate encostar na superficie. */
    private void arm(FabBlockEntity f, ModelPart root, PoseStack ps, MultiBufferSource buf, int k, int light, int i, boolean busy, float done, float t, float dt, int c) {
        float bx = i % 2 == 0 ? -BASE : BASE, bz = i < 2 ? -BASE : BASE, from = BASE * Mth.SQRT_OF_TWO, beat = 34 - k * 10; int step = (int) ((t + i * beat / 4) / beat); float in = (t + i * beat / 4) % beat / beat, skin = busy ? surface(f, bx, bz, t) + .3f : 0;
        float tall = f.job.getItem() instanceof ExoArmorItem a ? HALF[DockBlockEntity.slot(a.getEquipmentSlot())][1] * SCALE[DockBlockEntity.slot(a.getEquipmentSlot())] * .75f : 5; // solda recuando um pouco entre um ponto e outro
        float[] want = busy ? new float[]{skin + (in < .35f ? 1.8f : 0), Mth.clamp(height(t) + (hash(step, i) * 2 - 1) * tall, -34, -28)} : new float[]{7, -30 + Mth.sin(t * .04f + i) * .5f}; float[] p = f.tips[i]; if (p == null) f.tips[i] = p = want.clone();
        float q = 1 - (float) Math.pow(k == 0 ? .82 : .72, Math.min(dt, 20)); p[0] += (want[0] - p[0]) * q; p[1] += (want[1] - p[1]) * q; if (busy) p[0] = Math.max(p[0], skin);
        float flat = from - (p[0] + L3), drop = p[1] - (TOP + 4), len = Mth.clamp(Mth.sqrt(flat * flat + drop * drop), 4, L1 + L2 - .1f), lean = (float) Mth.atan2(flat, drop), a = (float) Math.acos(Mth.clamp(len / (2 * L1), -1, 1));
        ModelPart m = root.getChild("arm"), u = m.getChild("upper"), w = u.getChild("mid"), e = w.getChild("tip"); m.resetPose(); u.resetPose(); w.resetPose(); e.resetPose(); u.xRot = lean - a; w.xRot = 2 * a; e.xRot = Mth.HALF_PI - (lean + a);
        ps.pushPose(); ps.translate(bx / 16, TOP / 16, bz / 16); ps.mulPose(Axis.YP.rotation((float) Mth.atan2(-bx, -bz))); both(ps, buf, m, k, light); ps.popPose();
        if (!busy || in < .4f) return; float nx = bx / from, nz = bz / from; ps.pushPose(); ps.translate(nx * p[0] / 16, p[1] / 16, nz * p[0] / 16); float spark = .6f + .4f * Mth.sin(t * 2.3f + i * 2); ShieldFx.orb(ps, buf, .05f * spark + .02f, k == 0 ? 0xCFF4FF : c, .95f);
        if (k == 1) { org.joml.Vector3f d = ps.last().pose().transformDirection(new org.joml.Vector3f(-nx, 0, -nz)); ShieldFx.trail(ps, buf, new Vec3(d.x, d.y, d.z).scale(.14), .03f, c, .9f); } else for (int j = 0; j < 3; j++) { float s = hash((int) (t * .8f) + j * 31, i) * 6.28f; ShieldFx.trail(ps, buf, new Vec3(Mth.cos(s) * .16, .05 - .2 * hash((int) (t * .8f) + j, i + 9), Mth.sin(s) * .16), .012f, 0xFFD890, .9f); } ps.popPose();
    }
    private static float hash(int a, int b) { int h = a * 374761393 + b * 668265263; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535f; }
    @Override public AABB getRenderBoundingBox(FabBlockEntity f) { return new AABB(f.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 3, 0); }
    @Override public int getViewDistance() { return 96; }
}

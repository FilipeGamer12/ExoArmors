package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.block.*;
import dev.exoarmors.data.JervisFn;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.*;

/** Rack de servidor: a porta gira na dobradica, os leds seguem a rede e a tela mostra a voz do Jervis. */
public final class ServerModel implements BlockEntityRenderer<ServerBlockEntity> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ExoArmors.id("server"), "main");
    private static final ResourceLocation TEX = ExoArmors.id("textures/suit/server.png"), GLOW = ExoArmors.id("textures/suit/server_glow.png"); private static final int GOLD = 0xFFCE74;
    private final ModelPart body, door, glass;
    ServerModel(ModelPart r) { body = r.getChild("body"); door = r.getChild("door"); glass = r.getChild("tag"); }
    @Override public void render(ServerBlockEntity b, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var l = b.getLevel(); if (l == null || !(b.getBlockState().getBlock() instanceof ServerBlock)) return; long now = SuitAnim.now(l); float t = now % 72000 + SuitAnim.part(l, pt), want = b.getBlockState().getValue(ServerBlock.OPEN) ? 1 : 0; int lit = LevelRenderer.getLightColor(l, b.getBlockPos().relative(b.getBlockState().getValue(MachineBlock.FACING)));
        float dt = b.lastDoor < 0 ? 99 : Mth.clamp(t - b.lastDoor, 0, 4); b.lastDoor = t; b.door += Mth.clamp(want - b.door, -dt * .09f, dt * .09f); float o = b.door * b.door * (3 - 2 * b.door); boolean still = Math.abs(want - b.door) < .001f; if (still != b.still) { b.still = still; GlassModel.redo(b.getBlockPos(), b.getBlockPos().above()); }
        ps.pushPose(); ps.translate(.5, 0, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - b.getBlockState().getValue(MachineBlock.FACING).toYRot())); ps.scale(-1, -1, 1);
        Meshes.draw(body, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, lit, -1); if (b.on) Meshes.glow(body, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1); if (b.on && Meshes.near(b.getBlockPos(), 28) && !Meshes.shadow()) { if (o < .02f) { ps.pushPose(); ps.translate(0, 0, -1.4f / 16); } leds(b, ps, buf, t); screen(b, ps, buf, t); if (o < .02f) ps.popPose(); } // de porta fechada, as luzes saem na frente do vidro
        ps.translate(-7.4f / 16, 0, -7.2f / 16); ps.mulPose(Axis.YP.rotationDegrees(o * 112));
        Meshes.draw(door, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, lit, -1); if (b.on) Meshes.glow(door, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1);
        Meshes.glass(glass, ps, buf, TEX, lit, 0x34FFFFFF); ps.popPose();
    }
    /** Um led por maquina ligada (verde-agua) e um por funcao comprada (dourado); os demais ficam apagados. */
    private static void leds(ServerBlockEntity b, PoseStack ps, MultiBufferSource buf, float t) {
        VertexConsumer v = Energy.to(buf); int[] rows = {0, 1, 4, 6}; int fn = Integer.bitCount(b.fns), k = 0;
        for (int r : rows) for (int i = 0; i < 12; i++, k++) {
            float x = -4.4f + i * .76f, y = -29.6f + r * 3.5f + 1.3f; boolean gold = r >= 4; int n = gold ? k - 24 : k; boolean on = gold ? n < fn : n < b.nodes; float beat = on ? .55f + .45f * Mth.sin(t * (.25f + .11f * (k * 7 % 5)) + k * 2.1f) : Mth.sin(t * .9f + k * 5.3f) > .97f ? .5f : .16f;
            int c = (int) (255 * Mth.clamp(beat, 0, 1)) << 24 | (on ? gold ? GOLD : 0x54F0DC : 0x7C8AA0); var m = ps.last().pose(); float z = -5.95f / 16; v.addVertex(m, x / 16, y / 16, z).setColor(c); v.addVertex(m, x / 16, (y + .42f) / 16, z).setColor(c); v.addVertex(m, (x + .42f) / 16, (y + .42f) / 16, z).setColor(c); v.addVertex(m, (x + .42f) / 16, y / 16, z).setColor(c);
        }
    }
    /** Onda da voz; parada enquanto o Jervis nao foi liberado. */
    private static void screen(ServerBlockEntity b, PoseStack ps, MultiBufferSource buf, float t) {
        VertexConsumer v = Energy.to(buf); boolean live = JervisFn.CORE.in(b.fns); for (int i = 0; i < 17; i++) { float x = -4 + i * .5f, env = 1 - Math.abs(i - 8) / 9f, h = live ? .25f + 1.7f * env * Math.abs(Mth.sin(t * .13f + i * .7f) * Mth.sin(t * .057f + i * .33f)) : .12f; Renderers.box(ps, v, x / 16, (-19.3f - h) / 16, -6.16f / 16, (x + .28f) / 16, (-19.3f + h) / 16, -6.1f / 16, live ? GOLD : 0x6A7C88, live ? .9f : .5f); }
        float f = b.energy.getEnergyStored() / (float) Math.max(1, b.energy.getMaxEnergyStored()); Renderers.box(ps, v, -4 / 16f, -17.1f / 16, -6.16f / 16, (-4 + 8 * f) / 16, -16.8f / 16, -6.1f / 16, f < .15f ? 0xFF6A4A : 0x54F0DC, .9f);
    }
    @Override public AABB getRenderBoundingBox(ServerBlockEntity b) { return new AABB(b.getBlockPos()).expandTowards(0, 1, 0).inflate(.9, 0, .9); }
    @Override public int getViewDistance() { return 96; }
}

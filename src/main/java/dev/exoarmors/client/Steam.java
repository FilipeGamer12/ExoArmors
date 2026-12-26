package dev.exoarmors.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.exoarmors.ExoArmors;
import net.minecraft.client.gui.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Pecas da interface da MK1: chapas rebitadas, manometros, valvulas nixie e lampadas. Textura feita em tools/steam.py, 4 pixels por pixel de tela. */
public final class Steam {
    private static final ResourceLocation TEX = ExoArmors.id("textures/gui/steam.png");
    public static final int CREAM = 0xEADAB2, AMBER = 0xFFB45A, DIM = 0xB09468, INK = 0x342418;
    public static final int[] PLATE = {0, 0, 48, 48, 8}, BOARD = {50, 0, 64, 64, 16}, PAPER = {116, 0, 48, 48, 6}, WELL = {212, 30, 24, 24, 4}, ENAMEL = {116, 50, 48, 16, 5}, BUTTON = {0, 50, 24, 16, 4}, HOT = {26, 50, 24, 16, 4};

    /** No HUD, os recortes seguidos vao num envio so. */
    private static final net.minecraft.client.renderer.RenderType SHEET = net.minecraft.client.renderer.RenderType.create("exoarmors_steam", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 8192, false, false, net.minecraft.client.renderer.RenderType.CompositeState.builder().setShaderState(new net.minecraft.client.renderer.RenderStateShard.ShaderStateShard(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader)).setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(TEX, true, false)).setTransparencyState(net.minecraft.client.renderer.RenderStateShard.TRANSLUCENT_TRANSPARENCY).setDepthTestState(net.minecraft.client.renderer.RenderStateShard.LEQUAL_DEPTH_TEST).createCompositeState(false));
    /** Recorte da folha, com transparencia. */
    private static void cut(GuiGraphics g, float x, float y, float w, float h, float u, float v, float uw, float vh, float a) {
        if (w <= 0 || h <= 0) return;
        if (Hud.together) { // mesma conta do jogo: folha de 1024 por 512, quatro pixels por pixel de tela
            var b = g.bufferSource().getBuffer(SHEET); var m = g.pose().last().pose(); int c = (int) (255 * Mth.clamp(a, 0, 1)) << 24 | 0xFFFFFF; float u0 = u * 4 / 1024, u1 = (u * 4 + Math.round(uw * 4)) / 1024, v0 = v * 4 / 512, v1 = (v * 4 + Math.round(vh * 4)) / 512;
            b.addVertex(m, x, y, 0).setUv(u0, v0).setColor(c); b.addVertex(m, x, y + h, 0).setUv(u0, v1).setColor(c); b.addVertex(m, x + w, y + h, 0).setUv(u1, v1).setColor(c); b.addVertex(m, x + w, y, 0).setUv(u1, v0).setColor(c); return;
        }
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(w / 64, h / 64, 1);
        g.flush(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.setShaderColor(1, 1, 1, a);
        g.blit(TEX, 0, 0, 64, 64, u * 4, v * 4, Math.round(uw * 4), Math.round(vh * 4), 1024, 512);
        RenderSystem.setShaderColor(1, 1, 1, 1); g.pose().popPose();
    }
    /** Moldura de qualquer tamanho: cantos intactos, lados e miolo esticados. */
    public static void frame(GuiGraphics g, int[] t, float x, float y, float w, float h, float a) {
        float b = Math.min(t[4], Math.min(w, h) / 2f); int k = t[4];
        float[] xs = {x, x + b, x + w - b}, ws = {b, w - 2 * b, b}, ys = {y, y + b, y + h - b}, hs = {b, h - 2 * b, b}; int[] us = {t[0], t[0] + k, t[0] + t[2] - k}, uw = {k, t[2] - 2 * k, k}, vs = {t[1], t[1] + k, t[1] + t[3] - k}, vh = {k, t[3] - 2 * k, k};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) cut(g, xs[i], ys[j], ws[i], hs[j], us[i], vs[j], uw[i], vh[j], a);
    }
    /** Manometro com ponteiro; v de 0 a 1. */
    public static void gauge(GuiGraphics g, float x, float y, float size, float v, float a) {
        cut(g, x, y, size, size, 166, 0, 44, 44, a); float k = size / 44;
        g.pose().pushPose(); g.pose().translate(x + size / 2, y + size / 2, 0); g.pose().mulPose(Axis.ZP.rotationDegrees(-135 + 270 * Mth.clamp(v, -.02f, 1.02f))); g.pose().scale(k, k, 1);
        cut(g, -3, -16, 6, 20, 182, 46, 6, 20, a); g.pose().popPose();
    }
    /** Ponteiro solto, girado em graus a partir de cima. */
    public static void needle(GuiGraphics g, float cx, float cy, float len, float deg, float a) {
        g.pose().pushPose(); g.pose().translate(cx, cy, 0); g.pose().mulPose(Axis.ZP.rotationDegrees(deg)); g.pose().scale(len / 16, len / 16, 1); cut(g, -3, -16, 6, 20, 182, 46, 6, 20, a); g.pose().popPose();
    }
    public static void dial(GuiGraphics g, float x, float y, float size, float a) { cut(g, x, y, size, size, 212, 0, 28, 28, a); }
    public static void key(GuiGraphics g, float x, float y, float size, float a) { cut(g, x, y, size, size, 166, 46, 14, 14, a); }
    /** 0 apagada, 1 verde, 2 ambar, 3 vermelha. */
    public static void bulb(GuiGraphics g, float x, float y, float size, int state, float a) { cut(g, x, y, size, size, state * 14, 68, 12, 12, a); }
    /** Numero em valvulas nixie; casas vazias ficam apagadas. */
    public static void nixie(GuiGraphics g, float x, float y, float h, int value, int digits, float a) {
        float w = h * 10 / 16; int left = Math.max(0, value);
        for (int i = digits - 1; i >= 0; i--) { int d = left > 0 || i == digits - 1 ? left % 10 : 10; left /= 10; cut(g, x + i * (w + .5f), y, w, h, d * 12, 84, 10, 16, a); }
    }
    private Steam() {}
}

package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.exoarmors.ExoConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** Pecas da interface da MK3: placas de canto cortado, barras inclinadas e letras com franja de cor. */
public final class Neon {
    static final int INK = 0x0B0714, TEXT = 0xEDE6FF, DIM = 0x9A8FB8, BAD = 0xFF3B5C, WARN = 0xFFD23C;
    /** Cor de apoio: ciano, ou magenta quando a luz da armadura ja for fria. */
    public static int second(int c) { if (nano) return (c & 255) > (c >> 8 & 255) + 20 ? 0x7CFFD2 : 0x7FD4FF; return (c >> 16 & 255) + 30 < (c >> 8 & 255) ? 0xFF4FA3 : 0x35F2E6; }
    /** Linguagem da MK4: linhas finas, todos os cantos cortados e celulas no lugar de barras. */
    static boolean nano;
    static int a(int rgb, float a) { return (int) (255 * Mth.clamp(a, 0, 1)) << 24 | rgb & 0xFFFFFF; }

    /** Quadrilatero qualquer: cima-esquerda, baixo-esquerda, baixo-direita, cima-direita. */
    private static void quad(VertexConsumer v, GuiGraphics g, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int c) {
        var m = g.pose().last().pose(); v.addVertex(m, x0, y0, 0).setColor(c); v.addVertex(m, x1, y1, 0).setColor(c); v.addVertex(m, x2, y2, 0).setColor(c); v.addVertex(m, x3, y3, 0).setColor(c);
    }
    private static void sync(GuiGraphics g) { if (!Hud.together) g.flush(); }
    private static void rect(VertexConsumer v, GuiGraphics g, float x0, float y0, float x1, float y1, int c) { quad(v, g, x0, y0, x0, y1, x1, y1, x1, y0, c); }
    /** Placa com os cantos de cima-direita e baixo-esquerda cortados. */
    public static void plate(GuiGraphics g, float x, float y, float w, float h, int c, float o) { plate(g, x, y, w, h, Math.min(7, h / 3), c, second(c), o); }
    static void plate(GuiGraphics g, float x, float y, float w, float h, float k, int c, int c2, float o) {
        if (nano) { cell(g, x, y, w, h, Math.min(k, 5), c, c2, o); return; }
        sync(g); var v = g.bufferSource().getBuffer(RenderType.gui()); float X = x + w, Y = y + h; int in = a(INK, .72f * o), l = a(c, .55f * o), hot = a(c, o), s = a(c2, o);
        quad(v, g, x, y, x, Y - k, x + k, Y, x + k, y, in); rect(v, g, x + k, y, X - k, Y, in); quad(v, g, X - k, y, X - k, Y, X, Y, X, y + k, in);
        for (float i = y + 3; i < Y - 1; i += 3) rect(v, g, i > Y - k ? x + k : x, i, i < y + k ? X - k : X, i + .5f, a(c, .06f * o)); // linhas de varredura
        rect(v, g, x, y, X - k, y + 1, l); rect(v, g, X - 1, y + k, X, Y, l); rect(v, g, x + k, Y - 1, X, Y, l); rect(v, g, x, y, x + 1, Y - k, l);
        quad(v, g, X - k - .4f, y, X - k - .4f, y + 1.2f, X - 1.2f, y + k + .4f, X, y + k, hot); quad(v, g, x, Y - k, x, Y - k + 1.2f, x + k, Y, x + k + .4f, Y - 1.2f, hot);
        rect(v, g, x, y - 1, x + Math.min(22, w * .3f), y + 1, hot); rect(v, g, X - Math.min(14, w * .2f), Y - 1, X, Y + 1, s); // chapas mais grossas nas pontas
        if (h > 24) for (int i = 0; i < 3; i++) { float q = X - k - 5 - i * 4; quad(v, g, q + 1.5f, y - 1, q, y + 1, q + 2, y + 1, q + 3.5f, y - 1, s); }
        sync(g);
    }
    private static void cell(GuiGraphics g, float x, float y, float w, float h, float k, int c, int c2, float o) {
        sync(g); var v = g.bufferSource().getBuffer(RenderType.gui()); float X = x + w, Y = y + h, t = .8f; int in = a(0x060B12, .74f * o), l = a(c, .4f * o), hot = a(c, o), s = a(c2, .9f * o);
        quad(v, g, x, y + k, x, Y - k, x + k, Y, x + k, y, in); rect(v, g, x + k, y, X - k, Y, in); quad(v, g, X - k, y, X - k, Y, X, Y - k, X, y + k, in);
        for (float j = y + 4, r = 0; j < Y - 2; j += 5, r++) for (float i = x + k + (r % 2) * 3.5f; i < X - k; i += 7) rect(v, g, i, j, i + .7f, j + .7f, a(c, .13f * o)); // malha de nos
        rect(v, g, x + k, y, X - k, y + t, l); rect(v, g, x + k, Y - t, X - k, Y, l); rect(v, g, x, y + k, x + t, Y - k, l); rect(v, g, X - t, y + k, X, Y - k, l);
        quad(v, g, x, y + k, x + t, y + k + .4f, x + k + .4f, y + t, x + k, y, hot); quad(v, g, X - k, y, X - k - .4f, y + t, X - t, y + k + .4f, X, y + k, hot); quad(v, g, x, Y - k, x + k, Y, x + k + .4f, Y - t, x + t, Y - k - .4f, hot); quad(v, g, X, Y - k, X - t, Y - k - .4f, X - k - .4f, Y - t, X - k, Y, hot);
        float m = Math.min(16, w * .16f); rect(v, g, x + w / 2 - m, y - .4f, x + w / 2 + m, y + 1, hot); for (int i = 0; i < 3; i++) rect(v, g, X - k - 3 - i * 3, Y - 1.4f, X - k - 1.4f - i * 3, Y - .2f, s); sync(g);
    }
    /** Barra de segmentos inclinados. */
    public static void bar(GuiGraphics g, float x, float y, float w, float h, float v, int c, float o) { bar(g, x, y, w, h, v, Math.max(4, Math.round(w / 5)), c, o); }
    static void bar(GuiGraphics g, float x, float y, float w, float h, float val, int n, int c, float o) {
        sync(g); var v = g.bufferSource().getBuffer(RenderType.gui()); float s = h * .5f, step = (w - s) / n; val = Mth.clamp(val, 0, 1);
        if (nano) { // celulas de canto cortado, que enchem de baixo para cima
            step = w / n; for (int i = 0; i < n; i++) { float q = x + i * step, X = q + step - 1, b = Math.min(1.5f, h * .3f), f = Mth.clamp(val * n - i, 0, 1); int off = a(c, o * .16f), on = a(c, o * (.45f + .55f * f)); quad(v, g, q, y + b, q, y + h, X - b, y + h, X - b, y, off); if (f > .02f) { float top = y + h * (1 - f); rect(v, g, q, Math.max(top, y), X - b * .5f, y + h, on); } }
            sync(g); return;
        }
        for (int i = 0; i < n; i++) { float q = x + i * step, f = Mth.clamp(val * n - i, 0, 1); quad(v, g, q + s, y, q, y + h, q + step - 1, y + h, q + step - 1 + s, y, a(c, o * (f <= .02f ? .16f : .35f + .65f * f))); }
        sync(g);
    }
    static void slash(GuiGraphics g, float x, float y, float w, float h, int c, float o) { sync(g); quad(g.bufferSource().getBuffer(RenderType.gui()), g, x + h * .5f, y, x, y + h, x + w, y + h, x + w + h * .5f, y, a(c, o)); sync(g); }
    /** Faixa zebrada de perigo. */
    static void hazard(GuiGraphics g, float x, float y, float w, float h, int c, float o) { for (float i = 0; i + 3 <= w; i += 5) slash(g, x + i, y, 2.5f, h, c, o); }
    /** Contorno de canto cortado, sem fundo. */
    static void frame(GuiGraphics g, float x, float y, float w, float h, float len, int c, float o) {
        sync(g); var v = g.bufferSource().getBuffer(RenderType.gui()); float X = x + w, Y = y + h, k = Math.min(3, len * .5f); int q = a(c, o);
        rect(v, g, x, y, x + len, y + 1, q); rect(v, g, x, y, x + 1, y + len, q); rect(v, g, X - len, Y - 1, X, Y, q); rect(v, g, X - 1, Y - len, X, Y, q);
        rect(v, g, X - len, y, X - k, y + 1, q); quad(v, g, X - k - .4f, y, X - k - .4f, y + 1.2f, X - 1.2f, y + k + .4f, X, y + k, q); rect(v, g, X - 1, y + k, X, y + len, q);
        rect(v, g, x + k, Y - 1, x + len, Y, q); quad(v, g, x, Y - k, x, Y - k + 1.2f, x + k, Y, x + k + .4f, Y - 1.2f, q); rect(v, g, x, Y - len, x + 1, Y - k, q);
        sync(g);
    }
    /** Titulo com franja nas duas cores; de tempos em tempos o sinal falha por um instante. */
    public static void title(GuiGraphics g, String s, float x, float y, int c, float o) {
        var f = Minecraft.getInstance().font; if (o * 255 < 9) return; long t = System.currentTimeMillis() % 5200; boolean bad = t < 60 || t > 140 && t < 190; float d = bad ? 2 : .6f;
        if (ExoConfig.get(ExoConfig.HUD_TEXT_SHADOW)) g.drawString(f, s, x + 1, y + 1, a(0x05030A, o * .7f), false);
        g.drawString(f, s, x - d, y, a(second(c), o * .45f), false); g.drawString(f, s, x + d, y, a(0xFF2D6B, o * .4f), false); g.drawString(f, s, bad ? x + 1 : x, y, a(Hud.mix(c, 0xFFFFFF, .55f), o), false);
    }
    private Neon() {}
}

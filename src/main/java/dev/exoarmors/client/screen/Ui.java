package dev.exoarmors.client.screen;

import dev.exoarmors.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Pecas visuais compartilhadas pelas telas. As telas da MK1 trocam as cores e as molduras por latao e madeira. */
final class Ui {
    static final int BAD = 0xFF6B5A, GOOD = 0x7CE0A0;
    static int BG, PANEL, LINE, TEXT, DIM, ON, ACC, HOVER; static boolean steam, neon;
    static { theme(false); }
    /** Vale para o que for desenhado em seguida; quem liga desliga no fim. */
    static void theme(boolean s) {
        steam = s; neon = false;
        BG = s ? 0xF2221710 : 0xF20C1016; PANEL = s ? 0xFF2A1C12 : 0xFF141A22; LINE = s ? 0xFF6E5028 : 0xFF2A3440; TEXT = s ? Steam.CREAM : 0xE4ECF4; DIM = s ? Steam.DIM : 0x8696A6;
        ON = s ? 0xFF5A3A1A : 0xFF1E3634; ACC = s ? 0xFFE0A850 : 0xFF46D6C4; HOVER = s ? 0xFF3C2919 : 0xFF1E2833;
    }
    /** Cores da MK3, ate a proxima chamada de theme. */
    static void neon(int c) { neon = true; int k = Neon.second(c); BG = 0xF20B0714; PANEL = 0xFF150E26; LINE = 0xFF000000 | mul(c, .45f); TEXT = 0xEDE6FF; DIM = 0x9A8FB8; ON = 0xFF000000 | mul(c, .35f); ACC = 0xFF000000 | k; HOVER = 0xFF241840; }
    static void window(GuiGraphics g, int x, int y, int w, int h, int c) {
        if (steam) { Steam.frame(g, Steam.BOARD, x - 4, y - 4, w + 8, h + 8, 1); return; }
        if (neon) { for (int i = 0; i < 2; i++) Neon.plate(g, x, y, w, h, c, 1); return; }
        g.fill(x + 2, y, x + w - 2, y + h, BG); g.fill(x, y + 2, x + w, y + h - 2, BG);
        g.renderOutline(x + 1, y + 1, w - 2, h - 2, LINE);
        int a = 0xFF000000 | c;
        g.fill(x + 2, y, x + 26, y + 1, a); g.fill(x, y + 2, x + 1, y + 16, a); g.fill(x + w - 26, y + h - 1, x + w - 2, y + h, a); g.fill(x + w - 1, y + h - 16, x + w, y + h - 2, a);
    }
    /** Texto centralizado que encolhe para caber em w: as traducoes costumam ser mais longas. */
    static void center(GuiGraphics g, Font f, Component t, int cx, int y, int w, int c, boolean shadow) {
        int n = f.width(t); if (n <= w) { g.drawString(f, t, cx - n / 2, y, c, shadow); return; }
        float k = w / (float) n; g.pose().pushPose(); g.pose().translate(cx, y + (1 - k) * 4, 0); g.pose().scale(k, k, 1); g.drawString(f, t, -n / 2, 0, c, shadow); g.pose().popPose();
    }
    /** O mesmo, alinhado a esquerda. */
    static void left(GuiGraphics g, Font f, String s, int x, int y, int w, int c) {
        int n = f.width(s); if (n <= w) { g.drawString(f, s, x, y, c, false); return; }
        float k = w / (float) n; g.pose().pushPose(); g.pose().translate(x, y + (1 - k) * 4, 0); g.pose().scale(k, k, 1); g.drawString(f, s, 0, 0, c, false); g.pose().popPose();
    }
    /** Botao das telas simples. */
    static void button(GuiGraphics g, Font f, int x, int y, int w, int h, Component t, boolean on, boolean hot) {
        if (steam) { Steam.frame(g, on || hot ? Steam.HOT : Steam.BUTTON, x, y, w, h, 1); center(g, f, t, x + w / 2, y + (h - 8) / 2, w - 6, 0xFF000000 | Steam.INK, false); return; }
        g.fill(x, y, x + w, y + h, on ? ON : hot ? HOVER : PANEL); g.renderOutline(x, y, w, h, on || hot ? ACC : LINE); center(g, f, t, x + w / 2, y + (h - 8) / 2, w - 4, on || hot ? 0xFFFFFF : DIM, true);
    }
    /** Chave liga/desliga: alavanca com lampada na MK1. */
    static void toggle(GuiGraphics g, int x, int y, boolean on) {
        if (steam) { Steam.frame(g, Steam.WELL, x, y, 20, 11, 1); g.fill(on ? x + 10 : x + 2, y + 2, on ? x + 18 : x + 10, y + 9, on ? 0xFFE0A850 : 0xFF6A5236); g.fill(on ? x + 13 : x + 5, y + 3, on ? x + 14 : x + 6, y + 8, 0x80000000); return; }
        g.fill(x, y, x + 20, y + 11, on ? 0xFF1E5A54 : 0xFF0A0E13); g.renderOutline(x, y, 20, 11, on ? ACC : LINE); g.fill(on ? x + 11 : x + 2, y + 2, on ? x + 18 : x + 9, y + 9, on ? 0xFFFFFFFF : 0xFF55606C);
    }
    static void slot(GuiGraphics g, int x, int y) { g.fill(x - 1, y - 1, x + 17, y + 17, LINE); g.fill(x, y, x + 16, y + 16, 0xFF0A0E13); }
    static void vbar(GuiGraphics g, int x, int y, int w, int h, float v, int c) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LINE); g.fill(x, y, x + w, y + h, 0xFF0A0E13);
        int n = Math.round(h * Mth.clamp(v, 0, 1));
        g.fillGradient(x, y + h - n, x + w, y + h, 0xFF000000 | c, 0xFF000000 | mul(c, .45f));
        for (int i = 4; i < h; i += 5) g.fill(x, y + i, x + w, y + i + 1, 0x900A0E13);
    }
    static int mul(int c, float f) { return (int) ((c >> 16 & 255) * f) << 16 | (int) ((c >> 8 & 255) * f) << 8 | (int) ((c & 255) * f); }
    private Ui() {}
}

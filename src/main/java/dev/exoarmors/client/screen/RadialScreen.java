package dev.exoarmors.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.client.*;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** Roda seletora: segure a tecla, aponte com o mouse e solte. Soltar no centro cancela. */
public class RadialScreen extends Screen {
    public interface Icon { void draw(GuiGraphics g, int x, int y, boolean hot); }
    public record Entry(Component name, Component info, int color, boolean active, Icon icon) {}
    private final List<Entry> entries; private final KeyMapping key; private final IntConsumer pick; private final float outer;
    private float open, aim; private int hot = -1; private boolean steam, neon;
    /** Aparencia da MK1: disco de latao com um ponteiro no centro. */
    public RadialScreen steam(boolean s) { steam = s; return this; }
    /** Aparencia da MK3: setores cortados, trilho de marcas e titulo com franja. */
    public RadialScreen neon(boolean s) { neon = s; return this; }

    public RadialScreen(Component title, List<Entry> entries, KeyMapping key, boolean large, IntConsumer pick) { super(title); this.entries = entries; this.key = key; this.pick = pick; outer = large ? 96 : 78; }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}
    private void choose() { onClose(); if (hot >= 0) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.5f)); pick.accept(hot); } }
    @Override public boolean keyReleased(int k, int s, int m) { if (key.matches(k, s)) { choose(); return true; } return super.keyReleased(k, s, m); }
    @Override public boolean mouseReleased(double x, double y, int b) { if (key.matchesMouse(b)) { choose(); return true; } return super.mouseReleased(x, y, b); }
    @Override public boolean mouseClicked(double x, double y, int b) { choose(); return true; }
    /** Para testes automaticos: aponta direto para um item. */
    public void point(int i) { hot = i; forced = true; }
    private boolean forced;

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        open = Math.min(1, open + minecraft.getTimer().getRealtimeDeltaTicks() * .22f);
        float e = 1 - (1 - open) * (1 - open), cx = width / 2f, cy = height / 2f, r1 = Math.min(outer, height / 2f - 32) * (.6f + .4f * e), r0 = r1 * .46f;
        int n = entries.size(); double step = Math.PI * 2 / n;
        double dx = mx - cx, dy = my - cy;
        if (!forced) hot = dx * dx + dy * dy < 196 ? -1 : (int) Mth.positiveModulo(Math.floor((Math.atan2(dx, -dy) + step / 2) / step), n);
        g.flush();
        RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.disableCull(); RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (int i = 0; i < n; i++) {
            Entry q = entries.get(i); boolean h = i == hot; double a = i * step - step / 2, gap = n > 1 ? .028 : 0;
            float o = r1 + (h ? 5 : 0);
            if (steam) {
                ring(g, cx, cy, r0, o, a + gap, a + step - gap, h ? alpha(0xB07A30, .96f * e) : alpha(0x2A1C12, .92f * e), h ? alpha(0xE0B060, .96f * e) : alpha(0x46301C, .92f * e));
                ring(g, cx, cy, o - 3, o, a + gap, a + step - gap, alpha(0x7A5626, e), alpha(0xD8AE66, e)); ring(g, cx, cy, r0, r0 + 2, a + gap, a + step - gap, alpha(q.active ? 0xFFB040 : 0xC89C54, e), alpha(q.active ? 0xFF8020 : 0x7A5626, e)); continue;
            }
            if (neon) {
                int c2 = Neon.second(q.color), line = h ? c2 : q.color; double m = a + gap + (step - gap * 2) * .3;
                ring(g, cx, cy, r0 + 3, o - 3, a + gap, a + step - gap, h ? alpha(c2, .42f * e) : alpha(0x0B0714, .8f * e), h ? alpha(q.color, .4f * e) : alpha(0x1A1030, .85f * e));
                ring(g, cx, cy, o - 2, o, a + gap, m, alpha(line, e), alpha(line, e)); ring(g, cx, cy, o - 2, o - 1, m, a + step - gap, alpha(line, .5f * e), alpha(line, .5f * e)); ring(g, cx, cy, o + 3, o + 4.5f, a + step - gap - (step - gap * 2) * .22, a + step - gap, alpha(c2, .8f * e), alpha(c2, .8f * e));
                ring(g, cx, cy, r0, r0 + (q.active ? 3 : 1), a + gap, a + step - gap, alpha(q.active ? c2 : q.color, (q.active ? 1 : .45f) * e), alpha(q.active ? c2 : q.color, (q.active ? 1 : .45f) * e)); continue;
            }
            ring(g, cx, cy, r0, o, a + gap, a + step - gap, h ? alpha(q.color, .5f * e) : alpha(0x0A0E14, .78f * e), h ? alpha(q.color, .25f * e) : alpha(0x141B24, .78f * e));
            ring(g, cx, cy, o - 1.5f, o, a + gap, a + step - gap, alpha(q.color, (h ? 1 : q.active ? .9f : .35f) * e), alpha(q.color, (h ? 1 : q.active ? .9f : .35f) * e));
            if (q.active) ring(g, cx, cy, r0, r0 + 2.5f, a + gap, a + step - gap, alpha(q.color, .9f * e), alpha(q.color, .9f * e));
        }
        if (neon) { int c = entries.get(0).color; float spin = (System.currentTimeMillis() % 9000) / 9000f * Mth.TWO_PI; for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12 + spin; ring(g, cx, cy, r0 - 7, r0 - (i % 6 == 0 ? 3 : 5), a, a + .06, alpha(c, .7f * e), alpha(c, .7f * e)); } if (hot >= 0) ring(g, cx, cy, r0 - 12, r0 - 9, hot * step - .25, hot * step + .25, alpha(Neon.second(c), e), alpha(Neon.second(c), e)); }
        RenderSystem.enableCull();
        if (steam) { // o ponteiro persegue a escolha
            float want = hot < 0 ? 0 : (float) Math.toDegrees(hot * step), d = r0 * 1.86f; aim += Mth.wrapDegrees(want - aim) * Math.min(1, minecraft.getTimer().getRealtimeDeltaTicks() * .5f);
            Steam.dial(g, cx - d / 2, cy - d / 2, d, e); Steam.needle(g, cx, cy, r0 * .66f, aim + (float) Math.sin(System.currentTimeMillis() / 90d) * .8f, e);
            for (int i = 0; i < n; i++) { double a = (i - .5) * step; Steam.bulb(g, cx + (float) Math.sin(a) * (r1 - 1) - 4, cy - (float) Math.cos(a) * (r1 - 1) - 4, 8, 0, e); }
        }
        for (int i = 0; i < n; i++) {
            float m = (r0 + r1) / 2 + (i == hot ? 3 : 0);
            entries.get(i).icon.draw(g, Math.round(cx + (float) Math.sin(i * step) * m), Math.round(cy - (float) Math.cos(i * step) * m), i == hot);
        }
        Entry q = hot < 0 ? null : entries.get(hot);
        Component name = q == null ? title : q.name;
        if (neon) { String s = name.getString(); Neon.title(g, s, cx - font.width(s) / 2f, cy - r1 - 27, q == null ? entries.get(0).color : q.color, e); if (q != null) g.drawCenteredString(font, q.info, width / 2, (int) (cy - r1 - 16), 0xEDE6FF); return; }
        g.drawCenteredString(font, name, width / 2, (int) (cy - r1 - 27), q == null ? steam ? Steam.CREAM : 0x9AA8B6 : steam ? Steam.AMBER : 0xFF000000 | q.color);
        if (q != null) g.drawCenteredString(font, q.info, width / 2, (int) (cy - r1 - 16), 0xC8D2DC);
    }
    private static int alpha(int c, float a) { return (int) (255 * Mth.clamp(a, 0, 1)) << 24 | c & 0xFFFFFF; }
    /** Setor de anel; angulo 0 aponta para cima e cresce no sentido horario. */
    public static void ring(GuiGraphics g, float cx, float cy, float r0, float r1, double a0, double a1, int inner, int outer) {
        var m = g.pose().last().pose(); int k = Math.max(3, (int) ((a1 - a0) * 14));
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= k; i++) {
            double a = a0 + (a1 - a0) * i / k; float s = (float) Math.sin(a), c = (float) -Math.cos(a);
            b.addVertex(m, cx + s * r0, cy + c * r0, 0).setColor(inner); b.addVertex(m, cx + s * r1, cy + c * r1, 0).setColor(outer);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }
}

package dev.exoarmors.client.screen;

import dev.exoarmors.ExoConfig;
import dev.exoarmors.client.Hud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/** Editor do HUD: arraste para mover, botao direito liga/desliga, roda do mouse muda a escala. */
public class HudScreen extends Screen {
    private Hud.Module drag; private double ox, oy;
    private static final int[] COLORS = {0x54E8FF, 0x7CFF9B, 0xFFC23C, 0xFF8A5C, 0xFF7AB8, 0xB862FF, 0xF2F6FA};
    public HudScreen() { super(Component.translatable("screen.exoarmors.hud")); }

    @Override protected void init() {
        Hud.load();
        int x = width / 2 - 154, y = height / 2 + 8;
        addRenderableWidget(Button.builder(Component.translatable("screen.exoarmors.reset"), b -> { for (var m : Hud.Module.values()) m.reset(); ExoConfig.HUD_SCALE.set(1.0); }).bounds(x, y, 100, 20).build());
        addRenderableWidget(Button.builder(color(), b -> { next(); b.setMessage(color()); }).bounds(x + 104, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.exoarmors.advanced"), b -> { Hud.save(); minecraft.setScreen(new ConfigurationScreen(ModList.get().getModContainerById("exoarmors").orElseThrow(), this)); }).bounds(x + 208, y, 100, 20).build());
        addRenderableWidget(new AbstractSliderButton(x + 52, y + 24, 204, 20, Component.empty(), (ExoConfig.HUD_OPACITY.get() - .1) / .9) {
            { updateMessage(); }
            @Override protected void updateMessage() { setMessage(Component.translatable("screen.exoarmors.opacity", Math.round((value * .9 + .1) * 100))); }
            @Override protected void applyValue() { ExoConfig.HUD_OPACITY.set(value * .9 + .1); }
        });
    }
    private static Component color() {
        return ExoConfig.HUD_SUIT_COLOR.get() ? Component.translatable("screen.exoarmors.color.suit") : Component.translatable("screen.exoarmors.color").withColor(Hud.accent(null));
    }
    private static void next() {
        if (ExoConfig.HUD_SUIT_COLOR.get()) { ExoConfig.HUD_SUIT_COLOR.set(false); ExoConfig.HUD_COLOR.set(String.format("%06X", COLORS[0])); return; }
        int cur = Hud.accent(null);
        for (int i = 0; i < COLORS.length - 1; i++) if (COLORS[i] == cur) { ExoConfig.HUD_COLOR.set(String.format("%06X", COLORS[i + 1])); return; }
        ExoConfig.HUD_SUIT_COLOR.set(true);
    }

    private double k() { return ExoConfig.HUD_SCALE.get(); }
    private double x(Hud.Module m) { return Hud.left(m, width); }
    private double y(Hud.Module m) { return Hud.top(m, width, height); }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0x90080C12); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        for (var m : Hud.Module.values()) {
            if (!m.fits()) continue;
            int x = (int) x(m), y = (int) y(m), w = (int) (m.w() * k()), h = (int) (m.h() * k());
            boolean over = mx >= x && my >= y && mx < x + w && my < y + h;
            Hud.module(g, m, minecraft, minecraft.player, pt, 1);
            int c = !m.on ? 0x80FF5A4A : over || drag == m ? 0xFFFFFFFF : 0x607A8A9A;
            g.renderOutline(x - 1, y - 1, w + 2, h + 2, c);
            if (over || !m.on) g.drawString(font, m.title(), x + 2, y + h / 2 - 4, c, true);
        }
        if (drag != null) return; g.pose().pushPose(); g.pose().translate(0, 0, 400); for (var w : renderables) w.render(g, mx, my, pt); // botoes e ajuda por cima dos paineis; somem enquanto um deles e arrastado
        String help = Component.translatable("screen.exoarmors.hud.help").getString(); String[] l = font.width(help) > width * .45f ? help.split(" +\\| +") : new String[]{help}; // em linhas, sobre um fundo proprio, para nao se misturar aos paineis
        int w = font.width(title); for (String s : l) w = Math.max(w, font.width(s)); int y = height / 2 - 8 - l.length * 10; g.fill(width / 2 - w / 2 - 8, y - 6, width / 2 + w / 2 + 8, y + 12 + l.length * 10, 0xD00C1016);
        g.drawCenteredString(font, title, width / 2, y, 0xFFFFFF); for (int i = 0; i < l.length; i++) g.drawCenteredString(font, l[i], width / 2, y + 12 + i * 10, 0xA8B4C0); g.pose().popPose();
    }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        for (var m : Hud.Module.values()) if (m.fits() && mx >= x(m) && my >= y(m) && mx < x(m) + m.w() * k() && my < y(m) + m.h() * k()) {
            if (b == 1) m.on = !m.on; else { drag = m; ox = mx - x(m); oy = my - y(m); }
            return true;
        }
        return false;
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (drag == null) return super.mouseDragged(mx, my, b, dx, dy);
        drag.x = snap((float) ((mx - ox - 6) / Math.max(1, width - 12 - drag.w() * k()))); drag.y = snap((float) ((my - oy - 6) / Math.max(1, height - 12 - drag.h() * k())));
        return true;
    }
    private static float snap(float v) { v = Mth.clamp(v, 0, 1); for (float s : new float[]{0, .5f, 1}) if (Math.abs(v - s) < .015f) return s; return v; }
    @Override public boolean mouseReleased(double mx, double my, int b) { drag = null; return super.mouseReleased(mx, my, b); }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { ExoConfig.HUD_SCALE.set(Mth.clamp(Math.round((k() + v * .05) * 20) / 20.0, .5, 2)); return true; }
    @Override public void onClose() { Hud.save(); super.onClose(); }
    @Override public boolean isPauseScreen() { return false; }
}

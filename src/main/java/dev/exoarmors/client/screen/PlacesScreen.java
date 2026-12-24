package dev.exoarmors.client.screen;

import dev.exoarmors.JervisServer;
import dev.exoarmors.client.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Lista de destinos do Jervis: docas, cama, ultima morte, pontos marcados e, se houver, os waypoints do mapa. */
public class PlacesScreen extends Screen {
    private static final int W = 318, H = 206, GOLD = 0xFFD27A, ROWS = 8; private record Zone(int x, int y, int w, int h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private final List<Zone> zones = new ArrayList<>(); private final List<Net.Place> all; private EditBox find; private int scroll; private Component tip;
    public PlacesScreen(List<Net.Place> l) { super(JervisClient.t("menu.nav")); all = new ArrayList<>(l); all.sort(Comparator.comparingInt((Net.Place p) -> p.kind() == 4 ? -1 : p.kind() == 5 ? 9 : p.kind()).thenComparingDouble(JervisClient::far)); }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() { String was = find == null ? "" : find.getValue(); find = new EditBox(font, (width - W) / 2 + 12, (height - H) / 2 + 24, 198, 15, JervisClient.t("place.find")); find.setHint(JervisClient.t("place.find").copy().withColor(0x807A90)); find.setValue(was); addRenderableWidget(find); }
    private List<Net.Place> shown() { String q = find.getValue().toLowerCase(Locale.ROOT); return all.stream().filter(p -> JervisClient.name(p).getString().toLowerCase(Locale.ROOT).contains(q)).toList(); }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); try { Ui.neon(GOLD); draw(g, mx, my); } finally { Ui.theme(false); } }
    private void draw(GuiGraphics g, int mx, int my) {
        zones.clear(); tip = null; int x = (width - W) / 2, y = (height - H) / 2; Ui.window(g, x, y, W, H, GOLD); g.drawString(font, title, x + 12, y + 9, GOLD, false); List<Net.Place> l = shown(); scroll = Math.clamp(scroll, 0, Math.max(0, l.size() - ROWS));
        boolean nb = in(mx, my, x + 216, y + 24, 90, 15); Ui.button(g, font, x + 216, y + 24, 90, 15, JervisClient.t("mark.new"), true, nb); zones.add(new Zone(x + 216, y + 24, 90, 15, () -> minecraft.setScreen(new MarkScreen())));
        boolean fly = JervisClient.canPilot(), walk = JervisClient.walks(); if (l.isEmpty()) g.drawCenteredString(font, JervisClient.t("place.none"), x + W / 2, y + 100, Ui.DIM);
        for (int i = 0; i < Math.min(ROWS, l.size()); i++) {
            Net.Place p = l.get(i + scroll); int ry = y + 44 + i * 17; boolean here = p.pos().dimension() == minecraft.level.dimension(), on = p.equals(JervisClient.goal()), h = in(mx, my, x + 12, ry, W - 24, 16); g.fill(x + 12, ry, x + W - 12, ry + 16, on ? Ui.ON : h ? Ui.HOVER : Ui.PANEL);
            NanoIcons.place(g, p, x + 14, ry, 16, 1); String d = here ? JervisClient.metres(JervisClient.far(p)) : p.pos().dimension().location().getPath(); int dw = font.width(d); g.drawString(font, font.plainSubstrByWidth(JervisClient.name(p).getString(), 124), x + 34, ry + 4, here ? Ui.TEXT : Ui.DIM, false); g.drawString(font, d, x + 206 - dw, ry + 4, Ui.DIM, false);
            act(g, x + 211, ry, here, here ? "place.go" : "place.away", "place.go.short", mx, my, () -> { JervisClient.go(p, false); onClose(); }); act(g, x + 251, ry, here && fly, !here ? "place.away" : fly ? walk ? "place.walk" : "place.fly" : "pilot.no", walk ? "place.walk.short" : "place.fly.short", mx, my, () -> { onClose(); JervisClient.go(p, true); });
            if (p.kind() == 4) { boolean o = in(mx, my, x + 291, ry, 14, 16); g.drawCenteredString(font, "x", x + 298, ry + 4, o ? Ui.BAD : Ui.DIM); if (o) tip = JervisClient.t("set.mark.tip"); int n = index(p); zones.add(new Zone(x + 291, ry, 14, 16, () -> { JervisClient.ask(JervisServer.UNMARK, "", n); all.remove(p); })); }
        }
        if (l.size() > ROWS) { int th = ROWS * 17 * ROWS / l.size(), ty = y + 44 + (ROWS * 17 - th) * scroll / (l.size() - ROWS); g.fill(x + W - 9, ty, x + W - 7, ty + th, Ui.ACC); }
        if (JervisClient.goal() != null) { boolean h = in(mx, my, x + 12, y + 184, 110, 15); Ui.button(g, font, x + 12, y + 184, 110, 15, JervisClient.t("nav.stop"), false, h); zones.add(new Zone(x + 12, y + 184, 110, 15, () -> { JervisClient.end(); onClose(); })); }
        if (dev.exoarmors.compat.MapBridge.any()) { Component c = JervisClient.t("place.map"); g.drawString(font, c, x + W - 14 - font.width(c), y + 188, Ui.DIM, false); }
    }
    /** Posicao do ponto na lista guardada pelo servidor. */
    private int index(Net.Place p) { var m = dev.exoarmors.data.Research.of(minecraft.player).jervis.marks; for (int i = 0; i < m.size(); i++) if (m.get(i).pos().equals(p.pos()) && m.get(i).name().equals(p.name())) return i; return -1; }
    /** Os dois jeitos de ir: seguir a seta a pe ou deixar o Jervis voar. */
    private void act(GuiGraphics g, int x, int y, boolean ok, String why, String k, int mx, int my, Runnable r) { boolean h = in(mx, my, x, y + 1, 38, 14); if (ok) Ui.button(g, font, x, y + 1, 38, 14, JervisClient.t(k), !k.startsWith("place.go"), h); else { g.renderOutline(x, y + 1, 38, 14, Ui.LINE); g.drawCenteredString(font, JervisClient.t(k), x + 19, y + 4, 0x4A4458); } if (h) tip = JervisClient.t(why); if (ok) zones.add(new Zone(x, y + 1, 38, 14, r)); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); if (tip != null) g.renderTooltip(font, tip, mx, my); }
    @Override public boolean mouseClicked(double mx, double my, int b) { for (Zone z : List.copyOf(zones).reversed()) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); z.run.run(); return true; } return super.mouseClicked(mx, my, b); }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { scroll -= (int) Math.signum(dy); return true; }
}

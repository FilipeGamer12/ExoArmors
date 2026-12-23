package dev.exoarmors.client.screen;

import dev.exoarmors.JervisServer;
import dev.exoarmors.client.JervisClient;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;

/** Preferencias do Jervis: o que fica ligado, em que espacos e itens o mordomo mexe, e os pontos marcados. */
public class JervisScreen extends Screen {
    private static final int W = 356, H = 222, GOLD = 0xFFD27A; private record Zone(int x, int y, int w, int h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private final List<Zone> zones = new ArrayList<>(); private List<Component> tip = List.of();
    private static boolean alerts;
    public JervisScreen() { super(JervisClient.t("menu.config")); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); try { Ui.neon(GOLD); draw(g, mx, my); } finally { Ui.theme(false); } }
    private void draw(GuiGraphics g, int mx, int my) {
        zones.clear(); tip = List.of(); int x = (width - W) / 2, y = (height - H) / 2; Jervis j = Research.of(minecraft.player).jervis; Ui.window(g, x, y, W, H, GOLD); g.drawString(font, Component.literal("JERVIS"), x + 12, y + 9, GOLD, false);
        for (int i = 0; i < 2; i++) { boolean a = i == 1; int bx = x + W - 226 + i * 109; Ui.button(g, font, bx, y + 5, 106, 13, JervisClient.t(a ? "set.alerts" : "set.butler"), alerts == a, in(mx, my, bx, y + 5, 106, 13)); zones.add(new Zone(bx, y + 5, 106, 13, () -> alerts = a)); }
        if (alerts) { for (int i = 0; i < dev.exoarmors.JervisAlerts.NAMES.length; i++) { int bit = 1 << i, last = i >= 13 ? 1 : 0, bx = x + 14 + (last > 0 ? (i - 13) : i % 2) * 168, ry = last > 0 ? y + 178 : y + 32 + i / 2 * 19; boolean h = in(mx, my, bx, ry, 160, 13); Ui.toggle(g, bx, ry, (j.alerts & bit) != 0); String s = JervisClient.t("set.alert." + dev.exoarmors.JervisAlerts.NAMES[i]).getString(); float q = Math.min(1, 134f / font.width(s)); g.pose().pushPose(); g.pose().translate(bx + 26, ry + 2 + (1 - q) * 4, 0); g.pose().scale(q, q, 1); g.drawString(font, s, 0, 0, h ? 0xFFFFFF : last > 0 ? GOLD : Ui.TEXT, false); g.pose().popPose(); zones.add(new Zone(bx, ry, 160, 13, () -> JervisClient.ask(JervisServer.ALERT, "", bit))); } g.fill(x + 14, y + 168, x + W - 14, y + 169, Ui.LINE); return; }
        // ---- o que fica ligado
        String[] k = {"threats", "emergency", "guard", "voice", "auto", "refill", "spare", "only"}; int[] f = {Jervis.THREATS, Jervis.EMERGENCY, Jervis.GUARD, Jervis.VOICE, Jervis.AUTO, Jervis.REFILL, Jervis.SPARE, Jervis.ONLY};
        for (int i = 0; i < 8; i++) { int ry = y + 28 + i * 15 + (i > 3 ? 14 : 0), n = f[i]; if (i == 4) g.drawString(font, JervisClient.t("menu.butler"), x + 12, ry - 12, Ui.DIM, false); boolean h = in(mx, my, x + 12, ry, 136, 13); Ui.toggle(g, x + 12, ry, j.has(n)); String s = JervisClient.t("set." + k[i]).getString(); float q = Math.min(1, 112f / font.width(s)); g.pose().pushPose(); g.pose().translate(x + 37, ry + 2 + (1 - q) * 4, 0); g.pose().scale(q, q, 1); g.drawString(font, s, 0, 0, h ? 0xFFFFFF : Ui.TEXT, false); g.pose().popPose(); if (h) tip = List.of(JervisClient.t("set." + k[i] + ".tip")); zones.add(new Zone(x + 12, ry, 136, 13, () -> JervisClient.ask(JervisServer.TOGGLE, "", n))); }
        // ---- pontos marcados
        g.drawString(font, JervisClient.t("set.marks", j.marks.size(), Jervis.MARKS), x + 12, y + 168, Ui.DIM, false);
        for (int i = 0; i < Math.min(6, j.marks.size()); i++) { int n = i, bx = x + 12 + i % 2 * 70, by = y + 179 + i / 2 * 12; boolean h = in(mx, my, bx, by, 68, 11); g.fill(bx, by, bx + 68, by + 11, h ? Ui.HOVER : Ui.PANEL); g.drawString(font, font.plainSubstrByWidth(j.marks.get(i).name(), 54), bx + 3, by + 2, Ui.TEXT, false); g.drawString(font, "x", bx + 60, by + 1, h ? Ui.BAD : Ui.DIM, false); if (h) tip = List.of(JervisClient.t("set.mark.tip")); zones.add(new Zone(bx, by, 68, 11, () -> JervisClient.ask(JervisServer.UNMARK, "", n))); }
        // ---- espacos do inventario que o mordomo pode tocar
        int ix = x + 164, iy = y + 34; g.drawString(font, JervisClient.t("set.slots"), ix, iy - 11, Ui.DIM, false);
        for (int i = 0; i < 36; i++) { int n = i, r = i < 9 ? 3 : i / 9 - 1, bx = ix + i % 9 * 20, by = iy + r * 20 + (i < 9 ? 4 : 0); boolean ok = j.slot(i), h = in(mx, my, bx, by, 18, 18); ItemStack s = minecraft.player.getInventory().getItem(i); g.fill(bx, by, bx + 18, by + 18, ok ? 0xFF173A2C : 0xFF3A1518); g.renderOutline(bx, by, 18, 18, h ? 0xFFFFFFFF : ok ? 0xFF2F9A6C : 0xFF8A3038); g.renderItem(s, bx + 1, by + 1); g.renderItemDecorations(font, s, bx + 1, by + 1);
            if (h) { tip = new ArrayList<>(); if (!s.isEmpty()) tip.add(s.getHoverName()); tip.add(JervisClient.t(ok ? "set.slot.on" : "set.slot.off")); if (!s.isEmpty()) tip.add(JervisClient.t("set.slot.item")); }
            zones.add(new Zone(bx, by, 18, 18, () -> { if (hasShiftDown() && !s.isEmpty()) JervisClient.ask(JervisServer.ITEM, BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), 0); else JervisClient.ask(JervisServer.SLOT, "", n); })); }
        // ---- lista de itens
        int ly = y + 132; g.drawString(font, JervisClient.t(j.has(Jervis.ONLY) ? "set.list.only" : "set.list.not"), ix, ly - 11, Ui.DIM, false); int i = 0; g.fill(ix - 1, ly - 1, ix + 180, ly + 60, 0xFF0A0812);
        for (Item it : j.items) { int bx = ix + i % 9 * 20, by = ly + i / 9 * 20; if (i++ >= 27) break; boolean h = in(mx, my, bx, by, 18, 18); g.renderOutline(bx, by, 18, 18, h ? Ui.BAD | 0xFF000000 : Ui.LINE); g.renderItem(new ItemStack(it), bx + 1, by + 1); if (h) tip = List.of(new ItemStack(it).getHoverName(), JervisClient.t("set.item.tip")); zones.add(new Zone(bx, by, 18, 18, () -> JervisClient.ask(JervisServer.ITEM, BuiltInRegistries.ITEM.getKey(it).toString(), 0))); }
        if (j.items.isEmpty()) { var l = font.split(JervisClient.t("set.list.empty"), 170); for (int q = 0; q < l.size(); q++) g.drawString(font, l.get(q), ix + 5, ly + 8 + q * 10, Ui.DIM, false); }
        boolean h = in(mx, my, ix, y + 194, 84, 15), h2 = in(mx, my, ix + 94, y + 194, 86, 15); Ui.button(g, font, ix, y + 194, 84, 15, JervisClient.t("set.clear"), false, h); Ui.button(g, font, ix + 94, y + 194, 86, 15, JervisClient.t("set.run"), true, h2); zones.add(new Zone(ix, y + 194, 84, 15, () -> JervisClient.ask(JervisServer.CLEAR, "", 0))); zones.add(new Zone(ix + 94, y + 194, 86, 15, () -> JervisClient.ask(JervisServer.BUTLER, "", 0)));
    }
    /** Para testes automaticos. */
    public static void page(boolean a) { alerts = a; }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mx, my); }
    @Override public boolean mouseClicked(double mx, double my, int b) { for (Zone z : List.copyOf(zones)) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); z.run.run(); return true; } return super.mouseClicked(mx, my, b); }
}

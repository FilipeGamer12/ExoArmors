package dev.exoarmors.client.screen;

import dev.exoarmors.JervisServer;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Marcar o lugar atual: nome, icone e cor. */
public class MarkScreen extends Screen {
    private static final int W = 214, H = 140, GOLD = 0xFFD27A; private static final int[] COLORS = {0xFFD27A, 0xFF6B5A, 0xFF9E3C, 0x7CE0A0, 0x35F2E6, 0x54A8FF, 0xB862FF, 0xFF7AB8, 0xF2F6FA, 0x9AA8B6};
    private EditBox name; private static int icon, color;
    public MarkScreen() { super(JervisClient.t("mark.new")); }
    @Override public boolean isPauseScreen() { return false; }
    private int x() { return (width - W) / 2; } private int y() { return (height - H) / 2; }
    @Override protected void init() { String was = name == null ? "" : name.getValue(); name = new EditBox(font, x() + 12, y() + 24, W - 24, 16, JervisClient.t("mark.name")); name.setMaxLength(24); name.setHint(JervisClient.t("mark.name").copy().withColor(0x807A90)); name.setValue(was); addRenderableWidget(name); setInitialFocus(name); }
    private void done() { JervisClient.ask(JervisServer.MARK, name.getValue().strip(), icon | COLORS[color] << 8); onClose(); }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt); try { Ui.neon(GOLD); int x = x(), y = y(); Ui.window(g, x, y, W, H, GOLD); g.drawString(font, title, x + 12, y + 9, GOLD, false); var p = minecraft.player; String at = p.getBlockX() + "  " + p.getBlockY() + "  " + p.getBlockZ(); g.drawString(font, at, x + W - 12 - font.width(at), y + 9, Ui.DIM, false);
            for (int i = 0; i < Jervis.ICONS; i++) { int bx = x + 12 + i % 6 * 32, by = y + 46 + i / 6 * 24; boolean h = in(mx, my, bx, by, 30, 22), on = icon == i; g.fill(bx, by, bx + 30, by + 22, on ? Ui.ON : h ? Ui.HOVER : Ui.PANEL); g.renderOutline(bx, by, 30, 22, on ? Ui.ACC : Ui.LINE); NanoIcons.draw(g, NanoIcons.MARKS + i, bx + 6, by + 2, 18, on || h ? COLORS[color] : Ui.DIM, 1); }
            for (int i = 0; i < COLORS.length; i++) { int bx = x + 12 + i * 19, by = y + 98; g.fill(bx, by, bx + 15, by + 12, 0xFF000000 | COLORS[i]); if (color == i) g.renderOutline(bx - 1, by - 1, 17, 14, 0xFFFFFFFF); }
            Ui.button(g, font, x + 12, y + 117, 92, 16, JervisClient.t("mark.save"), true, in(mx, my, x + 12, y + 117, 92, 16)); Ui.button(g, font, x + 110, y + 117, 92, 16, net.minecraft.network.chat.CommonComponents.GUI_CANCEL, false, in(mx, my, x + 110, y + 117, 92, 16));
        } finally { Ui.theme(false); }
    }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        int x = x(), y = y(); for (int i = 0; i < Jervis.ICONS; i++) if (in(mx, my, x + 12 + i % 6 * 32, y + 46 + i / 6 * 24, 30, 22)) { icon = i; return true; } for (int i = 0; i < COLORS.length; i++) if (in(mx, my, x + 12 + i * 19, y + 98, 15, 12)) { color = i; return true; }
        if (in(mx, my, x + 12, y + 117, 92, 16)) { done(); return true; } if (in(mx, my, x + 110, y + 117, 92, 16)) { onClose(); return true; } return super.mouseClicked(mx, my, b);
    }
    @Override public boolean keyPressed(int k, int s, int m) { if (k == 257 || k == 335) { done(); return true; } return super.keyPressed(k, s, m); }
    /** Para testes automaticos. */
    public void fill(String n, int i, int c) { name.setValue(n); icon = i; color = c; } public void accept() { done(); }
}

package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.block.ReactorMenu;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Reator da MK4: grade de varetas e celulas no meio, agua a esquerda, calor a direita e a saida embaixo. */
public class ReactorScreen extends AbstractContainerScreen<ReactorMenu> {
    private Component tip;
    public ReactorScreen(ReactorMenu m, Inventory i, Component t) { super(m, i, t); imageWidth = 230; imageHeight = 216; }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {}
    private static int mix(int a, int b, float k) { return (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(k, a & 255, b & 255); }
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        tip = null; int x = leftPos, y = topPos; ItemStack c = menu.chest(); boolean fis = menu.fission(); Reactor r = Reactor.of(c); int k = Reactor.size(minecraft.player), cols = ReactorGrid.cols(minecraft.player), col = fis ? 0x9BE84A : 0x5AC8FF; float heat = r.heat() / (float) Reactor.HOT, wave = (float) Math.sin(System.currentTimeMillis() / 180d) * .5f + .5f;
        int warn = r.lock() > 0 || heat > .6f ? mix(col, 0xFF4A3A, .5f + .5f * wave) : col; Ui.window(g, x, y, imageWidth, imageHeight, warn); g.drawString(font, Component.translatable("item.exoarmors.module_" + (fis ? "fission" : "fusion")), x + 9, y + 8, warn, false);
        String state = r.lock() > 0 ? tr("scram", r.lock() / 20) : r.has(Reactor.OFF) ? tr("off") : r.out() > 0 ? tr("running") : ReactorGrid.left(c, fis) <= 0 ? tr("empty") : tr("idle"); g.drawString(font, state, x + imageWidth - 9 - font.width(state), y + 8, r.lock() > 0 ? 0xFF6B5A : 0x9AB0BC, false);
        // ---- grade: cada vareta aquece o fundo em volta
        int gx = x + ReactorMenu.GX, gy = y + ReactorMenu.GY; g.fill(gx - 3, gy - 3, gx + 163, gy + 73, 0xFF070B10); g.renderOutline(gx - 4, gy - 4, 168, 78, 0xFF000000 | Ui.mul(warn, .55f)); List<ItemStack> l = new ArrayList<>(); for (int i = 0; i < ReactorGrid.SIZE; i++) l.add(menu.getSlot(i).getItem());
        for (int i = 0; i < ReactorGrid.SIZE; i++) {
            int sx = gx + i % ReactorGrid.COLS * 18, sy = gy + i / ReactorGrid.COLS * 18; if (!ReactorGrid.open(i, cols)) { g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0A0F14); for (int q = 0; q < 16; q += 4) g.fill(sx + q, sy + 15 - q, sx + q + 2, sy + 16 - q, 0xFF18222A); if (in(mx, my, sx, sy, 16, 16)) tip = Component.translatable("reactor.exoarmors.locked"); continue; }
            int near = ReactorGrid.near(l, i, fis ? ReactorGrid::rod : ReactorGrid::fuel), base = 0x18222C; if (ReactorGrid.rod(l.get(i)) || ReactorGrid.fuel(l.get(i))) base = mix(0x1C2A22, col, .22f + .1f * near + (r.out() > 0 ? .1f * wave : 0)); else if (ReactorGrid.coolant(l.get(i))) base = near > 0 ? 0x16405C : 0x182A38; else if (near > 0) base = mix(0x18222C, fis ? 0xFF7A3A : col, .1f * near);
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF000000 | mix(base, 0xFFFFFF, .12f)); g.fill(sx, sy, sx + 17, sy + 17, 0xFF05080B); g.fill(sx, sy, sx + 16, sy + 16, 0xFF000000 | base);
        }
        // ---- bocal e tanque
        Ui.slot(g, x + 9, gy); if (menu.getSlot(ReactorMenu.FILL).getItem().isEmpty()) { g.fill(x + 16, gy + 4, x + 18, gy + 9, 0xFF2E4656); g.fill(x + 14, gy + 9, x + 20, gy + 13, 0xFF2E4656); if (in(mx, my, x + 9, gy, 16, 16)) tip = Component.translatable("reactor.exoarmors.nozzle"); }
        int cap = (fis ? Reactor.COOLANT : Reactor.WATER) * k, have = fis ? r.coolant() : r.water(); gauge(g, x + 9, gy + 22, 16, 48, have / (float) cap, 0x3A9CF0, false); if (in(mx, my, x + 9, gy + 22, 16, 48)) tip = Component.translatable("reactor.exoarmors.tank", String.format("%,d", have), String.format("%,d", cap));
        // ---- calor
        gauge(g, x + 205, gy, 16, 70, heat, heat > .6f ? 0xFF4A3A : 0xFFA04A, true); if (in(mx, my, x + 205, gy, 16, 70)) tip = Component.translatable("reactor.exoarmors.heat", Math.round(heat * 100));
        // ---- saida e chaves
        int by = y + 98; float e = Suit.energy(minecraft.player) / (float) Math.max(1, Suit.capacity(minecraft.player)); g.fill(x + 9, by, x + 221, by + 13, 0xFF070B10); g.renderOutline(x + 9, by, 212, 13, 0xFF26343E); g.fill(x + 10, by + 11, x + 10 + Math.round(210 * e), by + 12, 0xFF46FFC8); String pc = Math.round(e * 100) + "%"; g.drawString(font, pc, x + 217 - font.width(pc), by + 2, 0x46FFC8, false); String out = tr("output", String.format("%,d", r.out())); g.drawString(font, out, x + 14, by + 2, r.out() > 0 ? 0xE4F6EE : 0x6A7C88, false); if (in(mx, my, x + 9, by, 212, 13)) tip = Component.translatable("reactor.exoarmors.suit" + (r.has(Reactor.SURGE) ? ".surge" : ""), Math.round(e * 100));
        for (int i = 0; i < 3; i++) { int bx = x + 9 + i * 72, y2 = y + 114; boolean on = i == 0 ? r.has(Reactor.AUTO) : i == 1 ? !r.has(Reactor.OFF) : r.has(Reactor.SURGE), h = in(mx, my, bx, y2, 68, 14); Ui.button(g, font, bx, y2, 68, 14, Component.translatable("reactor.exoarmors." + (i == 0 ? "auto" : i == 2 ? "surge" : on ? "on" : "off.short")), on, h); if (h) tip = Component.translatable("reactor.exoarmors." + (i == 0 ? "auto.tip" : i == 1 ? "power.tip" : "surge.tip")); }
        for (int i = ReactorMenu.FILL + 1; i < menu.slots.size() - 1; i++) Ui.slot(g, x + menu.getSlot(i).x, y + menu.getSlot(i).y);
        if (in(mx, my, x + 9, y + 132, 18, 70)) tip = Component.translatable(fis ? "reactor.exoarmors.help.fission" : "reactor.exoarmors.help.fusion"); g.drawString(font, "?", x + 14, y + 134, in(mx, my, x + 9, y + 132, 18, 70) ? 0xFFFFFF : 0x6A7C88, false);
    }
    private static void gauge(GuiGraphics g, int x, int y, int w, int h, float v, int c, boolean zone) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF33424E); g.fill(x, y, x + w, y + h, 0xFF070B10); int n = Math.round(h * Mth.clamp(v, 0, 1)); if (zone) g.fill(x, y, x + w, y + Math.round(h * .4f), 0x30FF3A2A); g.fillGradient(x, y + h - n, x + w, y + h, 0xFF000000 | c, 0xFF000000 | Ui.mul(c, .45f)); if (n > 0) g.fill(x, y + h - n, x + w, y + h - n + 1, 0xFF000000 | mix(c, 0xFFFFFF, .5f)); for (int i = 1; i < 8; i++) g.fill(x, y + h * i / 8, x + (i % 2 == 0 ? 7 : 4), y + h * i / 8 + 1, 0xA0C8D8E0);
    }
    private static String tr(String k, Object... a) { return Component.translatable("reactor.exoarmors." + k, a).getString(); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    @Override public boolean mouseClicked(double mx, double my, int b) { for (int i = 0; i < 3; i++) if (in(mx, my, leftPos + 9 + i * 72, topPos + 114, 68, 14)) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i); minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2f)); return true; } return super.mouseClicked(mx, my, b); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); renderTooltip(g, mx, my); if (tip != null && menu.getCarried().isEmpty() && (hoveredSlot == null || !hoveredSlot.hasItem())) g.renderTooltip(font, font.split(tip, 190), mx, my); }
}

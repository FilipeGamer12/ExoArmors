package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tela da doca MK2: estoque a esquerda, previa no meio e, a direita, acoes ou pintura. */
public class DockScreen extends AbstractContainerScreen<DockMenu> {
    private static final int TEAL = 0x46D6C4;
    private static final int[] SWATCH = {0xF2F4F6, 0x9AA2AC, 0x3A3E48, 0x15171C, 0x5C6B3A, 0x2F5D50, 0x2E6F9E, 0x264280, 0x5A3E8C, 0x8C3A66, 0xB5562E, 0xC9A24A, 0xE8DCC0, 0x54E8FF, 0x5AFFA0, 0xFFC23C, 0xFF6B4A, 0xB862FF};
    private record Zone(int x, int y, int w, int h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private final List<Zone> zones = new ArrayList<>();
    private static int tab; private final ModulePanel modules = new ModulePanel();
    private Paint edit; private int editBay = -1, channel, grab; private float[] hsv = {0, 0, 1}; private Component tip; private List<Component> lines = List.of();

    public DockScreen(DockMenu m, Inventory i, Component t) { super(m, i, t); imageWidth = 380; imageHeight = 226; }
    private DockBlockEntity dock() { return minecraft.level.getBlockEntity(menu.pos) instanceof DockBlockEntity d ? d : null; }
    private void act(int a, int arg) { PacketDistributor.sendToServer(new Net.DockAction(a, arg)); }
    /** Para testes automaticos. */
    public void tab(int i) { tab = i; }
    private boolean paint() { return tab == 1; }

    private net.minecraft.client.gui.components.EditBox rename;
    @Override protected void init() { super.init(); rename = new net.minecraft.client.gui.components.EditBox(font, leftPos + 7, topPos + 4, 124, 13, Component.translatable("screen.exoarmors.dock.rename")); rename.setMaxLength(24); rename.setVisible(false); addRenderableWidget(rename); }
    private void named(boolean save) { if (save) PacketDistributor.sendToServer(new Net.DockName(rename.getValue())); rename.setVisible(false); rename.setFocused(false); setFocused(null); }
    /** Para testes automaticos. */
    public void rename(String n) { rename.setValue(n); named(true); }
    @Override public boolean keyPressed(int k, int s, int m) { if (rename.isVisible()) { if (k == 257 || k == 335) named(true); else if (k == 256) named(false); else rename.keyPressed(k, s, m); return true; } return super.keyPressed(k, s, m); }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { return tab == 2 && modules.scroll(v) || super.mouseScrolled(mx, my, h, v); }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {}
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        DockBlockEntity d = dock(); zones.clear(); tip = null; lines = List.of(); if (d == null) return;
        int x = leftPos, y = topPos;
        Ui.window(g, x, y, imageWidth, imageHeight, TEAL);
        if (rename == null || !rename.isVisible()) {
            g.drawString(font, d.title(), x + 8, y + 7, TEAL, false); int nx = x + 12 + font.width(d.title()); boolean h = hover(mx, my, x + 6, y + 4, nx - x + 8, 14); int pc = h ? 0xFFFFFFFF : 0xFF5A7C88; // lapis
            for (int i = 0; i < 5; i++) g.fill(nx + i, y + 13 - i, nx + i + 2, y + 15 - i, pc); g.fill(nx - 1, y + 14, nx + 1, y + 16, 0xFFFFC23C); if (h) tip = Component.translatable("screen.exoarmors.dock.rename"); zones.add(new Zone(x + 6, y + 4, nx - x + 8, 14, () -> { rename.setValue(d.name); rename.setVisible(true); setFocused(rename); rename.setFocused(true); }));
        }
        // ---- vagas
        for (int b = 0; b < DockBlockEntity.BAYS; b++) {
            int cx = x + 8 + b % 2 * 62, cy = y + 20 + b / 2 * 40, n = d.pieces(b); boolean have = b < d.bays, on = b == d.selected, h = have && hover(mx, my, cx, cy, 60, 38);
            g.fill(cx, cy, cx + 60, cy + 38, on ? 0xFF16302E : h ? 0xFF1A222C : have ? Ui.PANEL : 0xFF0B0F14); g.renderOutline(cx, cy, 60, 38, on ? 0xFF000000 | TEAL : have ? Ui.LINE : 0xFF161D25);
            if (!have) { g.drawCenteredString(font, "+", cx + 30, cy + 15, 0x33404D); if (hover(mx, my, cx, cy, 60, 38)) tip = Component.translatable("screen.exoarmors.dock.locked"); continue; }
            if (n > 0) {
                int bay = b; SuitPreview.stacks(g, i -> d.get(bay, i), cx + 14, cy + 19, 16, h || on ? (System.currentTimeMillis() % 6000) / 6000f * 360 : 24);
                SuitType t = Suit.type(d.face(b)); int pc = d.percent(b), c = Paint.of(d.face(b)).light();
                g.drawString(font, font.plainSubstrByWidth(t == SuitType.MK25 ? "MK2.5" : t.id.toUpperCase(Locale.ROOT), 54), cx + 29, cy + 5, c, false); g.drawString(font, n + "/4", cx + 29, cy + 15, n == 4 ? Ui.DIM : 0xFFB050, false);
                g.fill(cx + 29, cy + 28, cx + 56, cy + 31, 0xFF0A0E13); g.fill(cx + 29, cy + 28, cx + 29 + 27 * pc / 100, cy + 31, 0xFF000000 | c);
                if (h) tip = Component.translatable("screen.exoarmors.dock.bay", b + 1, pc);
                if (t != null && ExoConfig.of(t).callable.get()) { boolean star = SuitServer.favorite(d.face(b)), sh = hover(mx, my, cx + 1, cy + 1, 11, 11); int at = b; if (star || h) g.drawString(font, star ? "\u2605" : "\u2606", cx + 2, cy + 2, star ? 0xFFD24A : sh ? 0xFFFFFF : 0x6A7C88, false); if (sh) tip = Component.translatable("screen.exoarmors.dock.favorite." + (star ? "off" : "on")); zones.add(0, new Zone(cx + 1, cy + 1, 11, 11, () -> act(Net.DockAction.FAVORITE, at))); }
            } else g.drawCenteredString(font, Component.translatable("screen.exoarmors.dock.free"), cx + 30, cy + 15, 0x55606C);
            int k = b; zones.add(new Zone(cx, cy, 60, 38, () -> act(Net.DockAction.SELECT, k)));
        }
        // ---- previa
        int px = x + 136, pw = 80; var face = d.face(d.selected); SuitType t = Suit.type(face); boolean can = t != null && t.paint != null;
        if (editBay != d.selected || edit == null && can) { editBay = d.selected; edit = can ? Paint.of(face) : null; readHsv(); }
        g.fill(px, y + 20, px + pw, y + 218, 0xFF090D12); g.renderOutline(px - 1, y + 19, pw + 2, 200, Ui.LINE);
        if (t != null) {
            float a = (System.currentTimeMillis() % 14000) / 14000f * 360; int c = paint() && can ? edit.light() : Paint.of(face).light();
            for (int i = 0; i < 4; i++) g.fill(px + 8 + i * 6, y + 188 + i, px + pw - 8 - i * 6, y + 189 + i, 0xFF000000 | Ui.mul(c, .5f - i * .1f));
            if (paint() && can) SuitPreview.draw(g, t, edit, px + pw / 2, y + 116, 64, a); else SuitPreview.stacks(g, i -> d.cur(i), px + pw / 2, y + 116, 64, a);
            g.drawCenteredString(font, t.title(), px + pw / 2, y + 204, c);
        } else g.drawCenteredString(font, Component.translatable("screen.exoarmors.dock.free"), px + pw / 2, y + 112, 0x55606C);
        // ---- abas
        int rx = x + 222;
        if (d.nano() && t == SuitType.MK4 && tab == 1) { boolean h = hover(mx, my, px + 4, y + 22, pw - 8, 15); Ui.button(g, font, px + 4, y + 22, pw - 8, 15, Component.translatable("nano.exoarmors.open"), true, h); if (h) tip = Component.translatable("nano.exoarmors.open.tip"); zones.add(0, new Zone(px + 4, y + 22, pw - 8, 15, () -> minecraft.setScreen(new NanoEditor(menu.pos, this, face)))); }
        if (t != null && t != SuitType.MK4 && can && tab == 1 && ExoSuitModel.get(t).blockwise()) { boolean h = hover(mx, my, px + 4, y + 22, pw - 8, 15); Ui.button(g, font, px + 4, y + 22, pw - 8, 15, Component.translatable("paint.exoarmors.open"), true, h); if (h) tip = Component.translatable("paint.exoarmors.open.tip"); zones.add(0, new Zone(px + 4, y + 22, pw - 8, 15, () -> minecraft.setScreen(new BlockPainter(menu.pos, this, face)))); }
        String[] tabs = {"storage", "paint", "modules"}; for (int i = 0; i < 3; i++) { int k = i; tab(g, rx + i * 51, y + 4, "screen.exoarmors." + tabs[i], tab == i, mx, my, () -> { tab = k; readHsv(); }); }
        if (tab == 1) painting(g, d, can, rx, y + 24, mx, my); else if (tab == 0) actions(g, d, t, rx, y + 24, mx, my);
        else { modules.draw(g, font, rx, y + 24, i -> d.cur(i), menu.pos, d.mode == 0 && !d.crate, mx, my); if (!modules.tip.isEmpty()) lines = modules.tip; }
    }

    private void actions(GuiGraphics g, DockBlockEntity d, SuitType t, int x, int y, int mx, int my) {
        float f = d.energy.getEnergyStored() / (float) Math.max(1, d.energy.getMaxEnergyStored()); boolean low = d.energy.getEnergyStored() < ExoConfig.get(ExoConfig.DOCK_USE_COST);
        g.drawString(font, Component.translatable("screen.exoarmors.energy"), x, y, Ui.DIM, false); String e = Hud.fmt(d.energy.getEnergyStored()) + " / " + Hud.fmt(d.energy.getMaxEnergyStored()); g.drawString(font, e, x + 152 - font.width(e), y, low ? Ui.BAD : Ui.TEXT, false);
        g.fill(x, y + 11, x + 152, y + 16, 0xFF0A0E13); g.fillGradient(x, y + 11, x + Math.round(152 * f), y + 16, 0xFF000000 | TEAL, 0xFF000000 | Ui.mul(TEAL, .5f));
        g.fill(x, y + 24, x + 5, y + 29, 0xFF000000 | (d.linked ? Ui.GOOD : Ui.BAD)); g.drawString(font, Component.translatable("screen.exoarmors.dock.link." + (d.linked ? "on" : "off")), x + 9, y + 23, d.linked ? Ui.TEXT : Ui.BAD, false);
        if (!d.linked && hover(mx, my, x, y + 20, 152, 12)) tip = Component.translatable("screen.exoarmors.dock.link.tip");
        boolean idle = d.mode == 0, have = t != null, worn = Suit.wearing(minecraft.player);
        button(g, x, y + 42, 152, "screen.exoarmors.dock." + (worn ? "undress" : "wear"), idle && !low && !d.crate && (worn || have), true, mx, my, () -> act(Net.DockAction.WEAR, 0));
        button(g, x, y + 60, 152, "screen.exoarmors.dock." + (d.crate ? "unpack" : "pack"), idle && (d.crate || !low && have), false, mx, my, () -> act(Net.DockAction.PACK, 0));
        boolean bag = t == SuitType.MK25 || minecraft.player.getInventory().items.stream().anyMatch(s -> s.is(Reg.SUITCASE.get())); Boolean core = core(); boolean both = bag && core != null && (core || t == SuitType.MK4);
        if (bag) button(g, both ? x + 77 : x, y + 96, both ? 75 : 152, "screen.exoarmors.dock.case." + (t == SuitType.MK25 ? "take" : "store") + (both ? ".short" : ""), idle && !d.crate, false, mx, my, () -> act(Net.DockAction.CASE, 0));
        if (core != null && (core || t == SuitType.MK4)) button(g, x, y + 96, both ? 75 : 152, "screen.exoarmors.dock.core." + (core != null && !core ? "load" : "store") + (both ? ".short" : ""), idle && !d.crate, false, mx, my, () -> act(Net.DockAction.CORE, 0));
        button(g, x, y + 78, 152, "screen.exoarmors.dock.deposit", idle, false, mx, my, () -> act(Net.DockAction.DEPOSIT, 0));
        toggle(g, x, y + 117, "screen.exoarmors.dock.display", d.display, mx, my, () -> act(Net.DockAction.DISPLAY, 0));
        boolean linked = Research.of(minecraft.player).docks.contains(GlobalPos.of(minecraft.level.dimension(), menu.pos));
        toggle(g, x, y + 132, "screen.exoarmors.dock.call", linked, mx, my, () -> act(Net.DockAction.LINK, 0));
        boolean mine = d.owner.mine(minecraft.player); int ty = y + 147;
        toggle(g, x, ty, "screen.exoarmors.dock.private", d.owner.locked, mx, my, () -> act(Net.DockAction.PRIVATE, 0));
        if (hover(mx, my, x, ty, 88, 11)) tip = mine ? Component.translatable("screen.exoarmors.dock.private.tip") : Component.translatable("screen.exoarmors.access.owner", d.owner.name);
        boolean ah = hover(mx, my, x + 92, ty - 2, 60, 14); Ui.button(g, font, x + 92, ty - 2, 60, 14, Component.translatable("screen.exoarmors.access"), false, ah); zones.add(0, new Zone(x + 92, ty - 2, 60, 14, () -> minecraft.setScreen(new AccessScreen(menu.pos, this))));
        var l = font.split(Component.translatable("screen.exoarmors.dock.hint." + (d.mode != 0 ? "busy" : d.crate ? "crate" : low ? "energy" : have ? "ready" : "empty")), 152);
        for (int i = 0; i < Math.min(3, l.size()); i++) g.drawString(font, l.get(i), x, y + 165 + i * 10, Ui.DIM, false);
    }
    /** Nucleo que o jogador carrega: verdadeiro com a armadura dentro, falso vazio, nulo se nao houver. */
    private Boolean core() { Boolean[] r = {null}; java.util.function.Consumer<net.minecraft.world.item.ItemStack> f = s -> { if (s.is(Reg.NANO_CORE.get())) r[0] = Boolean.TRUE.equals(r[0]) || NanoStore.of(s).count() > 0; }; var inv = minecraft.player.getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) f.accept(inv.getItem(i)); dev.exoarmors.compat.CuriosBridge.each(minecraft.player, s -> true, (s, q) -> f.accept(s)); return r[0]; }

    // ------------------------------------------------------------------ pintura
    private int current() { return edit == null ? 0 : channel == 0 ? edit.primary() : channel == 1 ? edit.secondary() : edit.light(); }
    private void setColor(int c) { if (edit != null) edit = new Paint(channel == 0 ? c : edit.primary(), channel == 1 ? c : edit.secondary(), channel == 2 ? c : edit.light(), edit.design()); }
    private void readHsv() { int c = current(); hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null); }
    private static int rgb(float h, float s, float v) { return Mth.hsvToRgb(h % 1, s, v) & 0xFFFFFF; }
    private void painting(GuiGraphics g, DockBlockEntity d, boolean can, int x, int y, int mx, int my) {
        if (!can) { var l = font.split(Component.translatable("screen.exoarmors.paint.none"), 150); for (int i = 0; i < l.size(); i++) g.drawString(font, l.get(i), x, y + 4 + i * 10, Ui.DIM, false); return; }
        int[] cs = {edit.primary(), edit.secondary(), edit.light()};
        for (int i = 0; i < 3; i++) {
            int k = i, bx = x + i * 51; boolean on = channel == i;
            g.fill(bx, y, bx + 49, y + 17, on ? 0xFF1E3634 : hover(mx, my, bx, y, 49, 17) ? 0xFF1E2833 : Ui.PANEL); g.renderOutline(bx, y, 49, 17, on ? 0xFF000000 | TEAL : Ui.LINE);
            g.drawCenteredString(font, Component.translatable("screen.exoarmors.paint." + i), bx + 24, y + 3, on ? 0xFFFFFF : Ui.DIM); g.fill(bx + 2, y + 13, bx + 47, y + 15, 0xFF000000 | cs[i]);
            zones.add(new Zone(bx, y, 49, 17, () -> { channel = k; readHsv(); }));
        }
        int py = y + 24;
        for (int i = 0; i < 100; i += 2) for (int j = 0; j < 68; j += 2) g.fill(x + i, py + j, x + i + 2, py + 2 + j, 0xFF000000 | rgb(hsv[0], i / 98f, 1 - j / 66f));
        g.renderOutline(x - 1, py - 1, 102, 70, Ui.LINE);
        int qx = x + Math.round(hsv[1] * 99), qy = py + Math.round((1 - hsv[2]) * 67); g.renderOutline(qx - 2, qy - 2, 5, 5, 0xFFFFFFFF); g.renderOutline(qx - 3, qy - 3, 7, 7, 0xFF000000);
        for (int j = 0; j < 68; j++) g.fill(x + 108, py + j, x + 120, py + 1 + j, 0xFF000000 | rgb(j / 68f, 1, 1));
        int hy = py + Math.round(hsv[0] * 67); g.fill(x + 106, hy, x + 122, hy + 1, 0xFFFFFFFF);
        g.fill(x + 128, py, x + 150, py + 21, 0xFF000000 | current()); g.renderOutline(x + 127, py - 1, 24, 23, Ui.LINE);
        g.pose().pushPose(); g.pose().translate(x + 126, py + 26, 0); g.pose().scale(.62f, .62f, 1); g.drawString(font, String.format("#%06X", current()), 0, 0, Ui.DIM, false); g.pose().popPose();
        for (int i = 0; i < SWATCH.length; i++) { int sx = x + i % 9 * 17, sy = y + 99 + i / 9 * 17, c = SWATCH[i]; g.fill(sx, sy, sx + 14, sy + 14, 0xFF000000 | c); g.renderOutline(sx, sy, 14, 14, hover(mx, my, sx, sy, 14, 14) ? 0xFFFFFFFF : Ui.LINE); zones.add(new Zone(sx, sy, 14, 14, () -> { setColor(c); readHsv(); })); }
        boolean low = d.energy.getEnergyStored() < ExoConfig.get(ExoConfig.DOCK_USE_COST);
        var l = font.split(Component.translatable("screen.exoarmors.paint." + (low ? "energy" : "info")), 152); for (int i = 0; i < Math.min(3, l.size()); i++) g.drawString(font, l.get(i), x, y + 138 + i * 10, low ? Ui.BAD : Ui.DIM, false);
        button(g, x, y + 174, 66, "screen.exoarmors.reset", true, false, mx, my, () -> { edit = Paint.standard(Suit.type(d.face(d.selected))).as(edit.design()); readHsv(); });
        button(g, x + 72, y + 174, 80, "screen.exoarmors.paint.apply", d.mode == 0 && !d.crate && !low, true, mx, my, () -> { PacketDistributor.sendToServer(new Net.PaintApply(edit)); onClose(); });
    }
    private boolean pick(double mx, double my, boolean start) {
        if (!paint() || edit == null) return false;
        int x = leftPos + 222, y = topPos + 48;
        if (start) grab = hover(mx, my, x, y, 101, 69) ? 1 : hover(mx, my, x + 104, y, 20, 69) ? 2 : 0;
        if (grab == 1) { hsv[1] = Mth.clamp((float) (mx - x) / 99, 0, 1); hsv[2] = 1 - Mth.clamp((float) (my - y) / 67, 0, 1); }
        else if (grab == 2) hsv[0] = Mth.clamp((float) (my - y) / 68, 0, .999f);
        else return false;
        setColor(rgb(hsv[0], hsv[1], hsv[2])); return true;
    }

    // ------------------------------------------------------------------ pecas da tela
    private static boolean hover(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private void tab(GuiGraphics g, int x, int y, String k, boolean on, int mx, int my, Runnable r) {
        g.fill(x, y, x + 49, y + 14, on ? 0xFF1E3634 : hover(mx, my, x, y, 49, 14) ? 0xFF18202A : Ui.PANEL); if (on) g.fill(x, y + 13, x + 49, y + 14, 0xFF000000 | TEAL);
        g.drawCenteredString(font, Component.translatable(k), x + 24, y + 3, on ? 0xFFFFFF : Ui.DIM); zones.add(new Zone(x, y, 49, 14, r));
    }
    private void button(GuiGraphics g, int x, int y, int w, String k, boolean on, boolean main, int mx, int my, Runnable r) {
        boolean o = on && hover(mx, my, x, y, w, 16); int c = main ? TEAL : 0x5A6B7C;
        g.fill(x, y, x + w, y + 16, on ? 0xFF000000 | Ui.mul(c, o ? .6f : .36f) : Ui.PANEL); g.renderOutline(x, y, w, 16, on ? 0xFF000000 | c : Ui.LINE);
        g.drawCenteredString(font, Component.translatable(k), x + w / 2, y + 4, on ? 0xFFFFFF : 0x55606C); if (on) zones.add(new Zone(x, y, w, 16, r));
    }
    private void toggle(GuiGraphics g, int x, int y, String k, boolean on, int mx, int my, Runnable r) {
        g.fill(x, y, x + 22, y + 11, on ? 0xFF000000 | Ui.mul(TEAL, .5f) : 0xFF0A0E13); g.renderOutline(x, y, 22, 11, on ? 0xFF000000 | TEAL : Ui.LINE); g.fill(on ? x + 12 : x + 2, y + 2, on ? x + 20 : x + 10, y + 9, on ? 0xFFFFFFFF : 0xFF55606C);
        g.drawString(font, Component.translatable(k), x + 28, y + 2, hover(mx, my, x, y, 152, 11) ? 0xFFFFFF : Ui.TEXT, false); zones.add(new Zone(x, y, 152, 11, r));
    }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (rename.isVisible()) { if (rename.mouseClicked(mx, my, b)) return true; named(true); }
        if (pick(mx, my, true) || tab == 2 && modules.click(mx, my)) return true;
        for (Zone z : List.copyOf(zones)) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2f)); z.run.run(); return true; }
        return super.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return pick(mx, my, false) || super.mouseDragged(mx, my, b, dx, dy); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); if (tip != null) g.renderTooltip(font, tip, mx, my); else if (!lines.isEmpty()) g.renderComponentTooltip(font, lines, mx, my); }
}

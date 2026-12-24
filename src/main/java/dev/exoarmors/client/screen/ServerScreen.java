package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tela do servidor: a arvore de funcoes do Jervis e o painel de tudo que esta na rede. */
public class ServerScreen extends Screen {
    private static final int W = 348, H = 222, GOLD = 0xFFD27A, TREE = 210; private static int tab;
    private record Zone(int x, int y, int w, int h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private final List<Zone> zones = new ArrayList<>(); public final BlockPos pos; private Net.ServerView view; private JervisFn pick = JervisFn.CORE; private int wait, scroll; private List<Component> tip = List.of();
    public ServerScreen(BlockPos p) { super(Component.translatable("block.exoarmors.jervis_server")); pos = p; }
    public void show(int t, JervisFn f) { tab = t; if (f != null) { pick = f; slot = -1; } }
    /** Vaga de Range Booster escolhida, ou -1. */
    private int slot = -1; public void booster(int i) { tab = 0; slot = i; }
    public Net.ServerView view() { return view; }
    public void view(Net.ServerView v) { if (v.pos().equals(pos)) view = v; }
    private ServerBlockEntity be() { return minecraft.level.getBlockEntity(pos) instanceof ServerBlockEntity b ? b : null; }
    private void send(int fn) { PacketDistributor.sendToServer(new Net.ServerDo(pos, fn)); }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() { send(-1); wait = 20; }
    @Override public void tick() { if (be() == null || minecraft.player.distanceToSqr(pos.getCenter()) > 100) { onClose(); return; } if (--wait <= 0) { wait = 20; send(-1); } }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); if (be() != null) draw(g, mx, my, be()); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { tip = List.of(); super.render(g, mx, my, pt); if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mx, my); }
    private static boolean hot(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private void draw(GuiGraphics g, int mx, int my, ServerBlockEntity b) {
        int x = (width - W) / 2, y = (height - H) / 2; zones.clear(); Ui.window(g, x, y, W, H, GOLD); g.drawString(font, title, x + 12, y + 9, GOLD, false);
        String st = Component.translatable("screen.exoarmors.server." + (!b.on ? "off" : JervisFn.CORE.in(b.fns) ? "on" : "empty")).getString(); int c = !b.on ? Ui.BAD : JervisFn.CORE.in(b.fns) ? Ui.GOOD : GOLD; g.drawString(font, st, x + 12, y + 24, c, false);
        float f = b.energy.getEnergyStored() / (float) Math.max(1, b.energy.getMaxEnergyStored()); String e = Component.translatable("screen.exoarmors.server.energy", Hud.fmt(b.energy.getEnergyStored()), Hud.fmt(b.energy.getMaxEnergyStored()), Hud.fmt(b.spend)).getString(); g.drawString(font, e, x + W - 12 - font.width(e), y + 24, Ui.DIM, false); g.fill(x + 12, y + 35, x + W - 12, y + 38, 0xFF0A0E13); g.fillGradient(x + 12, y + 35, x + 12 + Math.round((W - 24) * f), y + 38, 0xFF000000 | GOLD, 0xFF8A6A30);
        int bx = x + W - 12; for (int i = 2; i >= 0; i--) { Component t = Component.translatable("screen.exoarmors.server.tab." + i); int w = font.width(t) + 12; bx -= w; boolean on = tab == i, h = hot(mx, my, bx, y + 5, w, 14); int k = i; Ui.button(g, font, bx, y + 5, w, 14, t, on, h); zones.add(new Zone(bx, y + 5, w, 14, () -> { if (k == 2) minecraft.setScreen(new AccessScreen(pos, this)); else { tab = k; scroll = 0; } })); bx -= 3; }
        if (tab == 0) tree(g, x + 12, y + 44, mx, my, b); else nodes(g, x + 12, y + 44, mx, my);
    }

    // ------------------------------------------------------------------ arvore de funcoes
    private int fx(int x, JervisFn f) { return x + TREE / 2 - 13 + f.y * 40; } private int fy(int y, JervisFn f) { return y + 8 + f.x * 41; }
    private static int icon(JervisFn f) { return switch (f) { case CORE -> NanoIcons.STATUS; case ORE, SENSORS -> NanoIcons.ORE; case ENCHANT -> NanoIcons.ENCHANT; case NAV -> NanoIcons.NAV; case PILOT -> NanoIcons.PILOT; case BUTLER -> NanoIcons.BUTLER; case THREATS, EMERGENCY -> NanoIcons.THREAT; case GUARD -> NanoIcons.GUARD; }; }
    private void tree(GuiGraphics g, int x, int y, int mx, int my, ServerBlockEntity b) {
        int h = 168; g.fill(x, y, x + TREE, y + h, 0xFF090D12); g.renderOutline(x - 1, y - 1, TREE + 2, h + 2, Ui.LINE); for (int i = 14; i < TREE; i += 14) g.fill(x + i, y, x + i + 1, y + h, 0xFF0E131A); for (int i = 14; i < h; i += 14) g.fill(x, y + i, x + TREE, y + i + 1, 0xFF0E131A);
        for (JervisFn f : JervisFn.values()) for (JervisFn q : JervisFn.values()) if ((f.need & q.bit()) != 0) { int col = 0xFF000000 | (f.in(b.fns) ? GOLD : q.in(b.fns) ? 0x7A6A48 : 0x2A323C), ax = fx(x, q) + 13, ay = fy(y, q) + 26, cx = fx(x, f) + 13, cy = fy(y, f), m = ay + 7; g.fill(ax, ay, ax + 1, m + 1, col); g.fill(Math.min(ax, cx), m, Math.max(ax, cx) + 1, m + 1, col); g.fill(cx, m, cx + 1, cy, col); }
        float beat = .55f + .45f * Mth.sin(System.currentTimeMillis() % 6283 / 200f);
        for (JervisFn f : JervisFn.values()) {
            int px = fx(x, f), py = fy(y, f); boolean on = f.in(b.fns), can = !on && f.open(b.fns), o = hot(mx, my, px, py, 26, 26); g.fill(px, py, px + 26, py + 26, on ? 0xFF3A2E16 : o ? 0xFF1E2833 : 0xFF141A22); g.renderOutline(px, py, 26, 26, 0xFF000000 | (slot < 0 && f == pick ? 0xFFFFFF : on ? GOLD : can ? Ui.mul(0xE4ECF4, beat) : 0x2A3440));
            NanoIcons.draw(g, icon(f), px + 5, py + 5, 16, on ? GOLD : can ? 0xC8D2DC : 0x4A5560, 1); if (o) tip = List.of(f.title()); zones.add(new Zone(px, py, 26, 26, () -> { pick = f; slot = -1; }));
        }
        for (int i = 0; i < Signal.MAX; i++) { // as tres vagas de alcance, num ramo proprio
            int px = x + TREE / 2 - 13 + 80, py = y + 8 + (i + 1) * 41, k = i; boolean in = i < b.boosters, live = i < b.live, o = hot(mx, my, px, py, 26, 26); int col = 0xFF000000 | (in ? 0x46D6C4 : 0x2A323C); if (i == 0) { int ax = x + TREE / 2; g.fill(ax, py - 8, px + 14, py - 7, col); } g.fill(px + 13, i == 0 ? py - 8 : py - 15, px + 14, py, col);
            g.fill(px, py, px + 26, py + 26, in ? 0xFF10302E : o ? 0xFF1E2833 : 0xFF141A22); g.renderOutline(px, py, 26, 26, 0xFF000000 | (slot == i ? 0xFFFFFF : in ? live ? 0x46D6C4 : 0xFFB04A : i == b.boosters ? Ui.mul(0xE4ECF4, beat) : 0x2A3440)); if (in) g.renderItem(new ItemStack(Reg.BOOSTER.get()), px + 5, py + 5); else NanoIcons.draw(g, NanoIcons.SITE, px + 5, py + 5, 16, 0x4A5560, 1);
            if (o) tip = List.of(Component.translatable("screen.exoarmors.server.booster", i + 1, Signal.MAX)); zones.add(new Zone(px, py, 26, 26, () -> slot = k));
        }
        // ---- a funcao escolhida
        int rx = x + TREE + 8, rw = W - 24 - TREE - 8, ry = y; if (slot >= 0) { range(g, rx, ry, rw, mx, my, b); return; } JervisFn f = pick; g.drawString(font, font.plainSubstrByWidth(f.title().getString(), rw), rx, ry, GOLD, false); ry += 13;
        Object[] a = f == JervisFn.CORE ? new Object[]{ExoConfig.get(ExoConfig.JERVIS_RANGE)} : new Object[0]; for (var s : font.split(f.info(a), rw)) { g.drawString(font, s, rx, ry, Ui.TEXT, false); ry += 10; } ry += 5;
        if (f.in(b.fns)) { g.drawString(font, Component.translatable("screen.exoarmors.done"), rx, ry, Ui.GOOD, false); return; }
        boolean free = minecraft.player.isCreative(), ok = f.open(b.fns); if (!ok) for (JervisFn q : JervisFn.values()) if ((f.need & q.bit()) != 0 && !q.in(b.fns)) { for (var s : font.split(Component.translatable("screen.exoarmors.needs", q.title()), rw)) { g.drawString(font, s, rx, ry, Ui.BAD, false); ry += 10; } }
        int have = Research.of(minecraft.player).data[3]; boolean d = free || have >= f.data, p = free || b.energy.getEnergyStored() >= f.energy; for (var s : font.split(Component.translatable("screen.exoarmors.cost.3", f.data), rw)) { g.drawString(font, s, rx, ry, d ? Ui.TEXT : Ui.BAD, false); ry += 10; } g.drawString(font, Hud.fmt(f.energy) + " FE", rx, ry, p ? Ui.TEXT : Ui.BAD, false); ry += 13; ok &= d && p; int i = 0;
        for (ItemStack s : f.items()) { int n = view == null ? 0 : view.have().getOrDefault(s.getItem(), 0), ix = rx + i++ % 3 * 38; boolean e = free || n >= s.getCount(); ok &= e; g.renderItem(s.copyWithCount(1), ix, ry); g.pose().pushPose(); g.pose().translate(ix + 17, ry + 5, 0); g.pose().scale(.75f, .75f, 1); g.drawString(font, Math.min(n, 999) + "/" + s.getCount(), 0, 0, e ? Ui.GOOD : Ui.BAD, false); g.pose().popPose(); if (hot(mx, my, ix, ry, 16, 16)) tip = getTooltipFromItem(minecraft, s); }
        int by = y + 152; boolean o = hot(mx, my, rx, by, rw, 16), go = ok; if (go) { Ui.button(g, font, rx, by, rw, 16, Component.translatable("screen.exoarmors.server.unlock"), true, o); zones.add(new Zone(rx, by, rw, 16, () -> send(f.ordinal()))); } else { g.renderOutline(rx, by, rw, 16, Ui.LINE); g.drawCenteredString(font, Component.translatable("screen.exoarmors.server.unlock"), rx + rw / 2, by + 4, 0x55606C); }
    }

    /** Uma vaga de Range Booster: o que ela cobre, quanto gasta, e o botao de instalar ou tirar. */
    private void range(GuiGraphics g, int rx, int ry, int rw, int mx, int my, ServerBlockEntity b) {
        int y = ry, n = slot + 1; var all = EnergyTips.worlds(); g.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.exoarmors.server.booster", n, Signal.MAX).getString(), rw), rx, ry, 0x46D6C4, false); ry += 13;
        for (var s : font.split(EnergyTips.covers(n), rw)) { g.drawString(font, s, rx, ry, Ui.TEXT, false); ry += 10; } ry += 4; for (var s : font.split(Component.translatable("energy.exoarmors.more", Hud.fmt(Signal.cost(n, all))), rw)) { g.drawString(font, s, rx, ry, 0xFFC23C, false); ry += 10; } ry += 4;
        boolean in = slot < b.boosters, next = slot == b.boosters, top = slot == b.boosters - 1; Component st = in ? Component.translatable("screen.exoarmors.server.booster." + (b.live >= n ? "on" : "wait")) : next ? null : Component.translatable("screen.exoarmors.server.booster.first", slot); if (st != null) for (var s : font.split(st, rw)) { g.drawString(font, s, rx, ry, in ? b.live >= n ? Ui.GOOD : 0xFFB04A : Ui.BAD, false); ry += 10; }
        int have = minecraft.player.getInventory().countItem(Reg.BOOSTER.get()); boolean free = minecraft.player.isCreative(), ok = in ? top : next && (free || have > 0); if (next) { g.renderItem(new ItemStack(Reg.BOOSTER.get()), rx, ry); g.drawString(font, have + "/1", rx + 20, ry + 5, ok ? Ui.GOOD : Ui.BAD, false); if (hot(mx, my, rx, ry, 16, 16)) tip = getTooltipFromItem(minecraft, new ItemStack(Reg.BOOSTER.get())); }
        if (!in && !next) return; int by = y + 152; Component t = Component.translatable("screen.exoarmors.server.booster." + (in ? "take" : "put")); boolean o = hot(mx, my, rx, by, rw, 16); if (ok) { Ui.button(g, font, rx, by, rw, 16, t, !in, o); zones.add(new Zone(rx, by, rw, 16, () -> send(in ? Net.ServerDo.UNBOOST : Net.ServerDo.BOOST))); } else { g.renderOutline(rx, by, rw, 16, Ui.LINE); g.drawCenteredString(font, t, rx + rw / 2, by + 4, 0x55606C); }
    }

    // ------------------------------------------------------------------ painel da rede
    private static final String[] KIND = {"exo_bench", "fab_station", "suit_dock", "nano_dock", "suit_rack"}; private static final int[] STATE = {0x8696A6, 0x46D6C4, 0xFFB04A, 0xFF6B5A}; private static final int ROWS = 7;
    private void nodes(GuiGraphics g, int x, int y, int mx, int my) {
        int w = W - 24; List<Net.Node> l = view == null ? List.of() : view.nodes(); scroll = Math.clamp(scroll, 0, Math.max(0, l.size() - ROWS)); g.fill(x, y, x + w, y + 168, 0xFF090D12); g.renderOutline(x - 1, y - 1, w + 2, 170, Ui.LINE);
        if (l.isEmpty()) { int k = 0; for (var s : font.split(Component.translatable("screen.exoarmors.server.alone"), w - 40)) { g.drawCenteredString(font, s, x + w / 2, y + 70 + k * 11, Ui.DIM); k++; } return; }
        for (int i = 0; i < Math.min(ROWS, l.size()); i++) {
            Net.Node n = l.get(i + scroll); int ry = y + 3 + i * 23; boolean o = hot(mx, my, x + 2, ry, w - 4, 22); g.fill(x + 2, ry, x + w - 2, ry + 22, o ? Ui.HOVER : Ui.PANEL); g.fill(x + 2, ry, x + 4, ry + 22, 0xFF000000 | STATE[n.state()]);
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ExoArmors.id(KIND[n.kind()])); g.renderItem(new ItemStack(item), x + 8, ry + 3); Component name = n.kind() == 1 ? Component.translatable("screen.exoarmors.server.fab", n.name()) : n.name().isEmpty() ? Component.translatable("block.exoarmors." + KIND[n.kind()]) : Component.literal(n.name()); g.drawString(font, font.plainSubstrByWidth(name.getString(), 128), x + 28, ry + 3, Ui.TEXT, false);
            String why = n.kind() == 1 ? n.state() == 1 ? "fab.busy" : "idle" : n.kind() == 0 ? n.state() == 1 ? "bench.busy" : n.state() == 2 ? "bench.stall" : "idle" : n.state() == 3 ? "private" : n.state() == 2 ? "charging" : n.state() == 1 ? "moving" : n.items().isEmpty() ? "free" : "ready"; g.drawString(font, Component.translatable("screen.exoarmors.server.st." + why, Math.round(n.done() * 100)), x + 28, ry + 13, STATE[n.state()], false);
            { float f = n.fe() / (float) Math.max(1, n.max()); g.fill(x + 162, ry + 14, x + 212, ry + 17, 0xFF0A0E13); g.fill(x + 162, ry + 14, x + 162 + Math.round(50 * f), ry + 17, f < .15f ? 0xFFFF6A4A : 0xFF46D6C4); String s = Hud.fmt(n.fe()); g.pose().pushPose(); g.pose().translate(x + 162, ry + 5, 0); g.pose().scale(.75f, .75f, 1); g.drawString(font, s + " FE", 0, 0, Ui.DIM, false); g.pose().popPose(); }
            for (int k = 0; k < n.items().size() && k < 6; k++) { int ix = x + 220 + k * 17; g.renderItem(n.items().get(k), ix, ry + 3); if (hot(mx, my, ix, ry + 3, 16, 16)) tip = getTooltipFromItem(minecraft, n.items().get(k)); }
            if (o && tip.isEmpty()) tip = List.of(name, Component.literal(n.pos().getX() + ", " + n.pos().getY() + ", " + n.pos().getZ()).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (l.size() > ROWS) { int th = 162 * ROWS / l.size(), ty = y + 3 + (162 - th) * scroll / (l.size() - ROWS); g.fill(x + w - 2, ty, x + w, ty + th, 0xFF000000 | GOLD); }
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { scroll -= (int) Math.signum(dy); return true; }
    @Override public boolean mouseClicked(double mx, double my, int b) { for (Zone z : List.copyOf(zones)) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); z.run.run(); return true; } return super.mouseClicked(mx, my, b); }
}

package dev.exoarmors.client.screen;

import dev.exoarmors.block.*;
import dev.exoarmors.compat.FtbTeams;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Quem pode usar a doca: modo privado, FTB Teams (se houver) e a lista de confianca do dono. */
public class AccessScreen extends Screen {
    private static final int W = 214, H = 214, ROWS = 5;
    private record Zone(int x, int y, int w, int h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private final List<Zone> zones = new ArrayList<>(); private final BlockPos pos; private final Screen back; private EditBox name; private int scroll;
    public AccessScreen(BlockPos p, Screen back) { super(Component.translatable("screen.exoarmors.access")); pos = p; this.back = back; }

    private Owner owner() { BlockEntity b = minecraft.level.getBlockEntity(pos); return b instanceof DockBlockEntity d ? d.owner : b instanceof RackBlockEntity r ? r.owner : b instanceof ServerBlockEntity s ? s.owner : null; }
    private boolean steam() { return minecraft.level.getBlockEntity(pos) instanceof RackBlockEntity; }
    private void send(int a, String who) { PacketDistributor.sendToServer(new Net.Access(pos, a, who)); }
    private int left() { return (width - W) / 2; } private int top() { return (height - H) / 2; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(back); }
    @Override public void tick() { if (owner() == null || minecraft.player.distanceToSqr(pos.getCenter()) > 100) minecraft.setScreen(null); }
    @Override protected void init() {
        name = new EditBox(font, left() + 12, top() + 62, 128, 16, Component.translatable("screen.exoarmors.access.name")); name.setMaxLength(24); name.setHint(Component.translatable("screen.exoarmors.access.name").withColor(0x808080));
        if (owner() != null && owner().mine(minecraft.player)) addRenderableWidget(name);
    }
    private void add() { if (!name.getValue().isBlank()) { send(Net.Access.ADD, name.getValue().trim()); name.setValue(""); } }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); if (owner() != null) try { Ui.theme(steam()); draw(g, mx, my); } finally { Ui.theme(false); } }
    private void draw(GuiGraphics g, int mx, int my) {
        Owner o = owner(); int x = left(), y = top(); zones.clear(); boolean mine = o.mine(minecraft.player);
        Ui.window(g, x, y, W, H, 0x46D6C4); g.drawString(font, title, x + 12, y + 9, Ui.steam ? Ui.TEXT : 0x46D6C4, false);
        String who = font.plainSubstrByWidth(Component.translatable("screen.exoarmors.access.owner", o.id == null ? "-" : o.name).getString(), 120); g.drawString(font, who, x + W - 12 - font.width(who), y + 9, Ui.DIM, false);
        row(g, x + 12, y + 24, Component.translatable("screen.exoarmors.dock.private"), o.locked, mine, mx, my, () -> send(Net.Access.PRIVATE, ""));
        if (FtbTeams.LOADED) row(g, x + 12, y + 40, Component.translatable("screen.exoarmors.access.team." + o.team), o.team > 0, mine, mx, my, () -> send(Net.Access.TEAM, ""));
        else g.drawString(font, Component.translatable("screen.exoarmors.access.info"), x + 12, y + 42, Ui.DIM, false);
        if (mine) { boolean h = hot(mx, my, x + 144, y + 62, 58, 16); Ui.button(g, font, x + 144, y + 62, 58, 16, Component.translatable("screen.exoarmors.access.add"), false, h); zones.add(new Zone(x + 144, y + 62, 58, 16, this::add)); }
        // ---- lista
        List<Map.Entry<UUID, String>> l = List.copyOf(o.trusted.entrySet()); scroll = Math.clamp(scroll, 0, Math.max(0, l.size() - ROWS));
        if (Ui.steam) dev.exoarmors.client.Steam.frame(g, dev.exoarmors.client.Steam.WELL, x + 10, y + 82, W - 20, 82, 1); else { g.fill(x + 11, y + 83, x + W - 11, y + 163, 0xFF090D12); g.renderOutline(x + 10, y + 82, W - 20, 82, Ui.LINE); }
        if (l.isEmpty()) g.drawCenteredString(font, Component.translatable("screen.exoarmors.access.empty"), x + W / 2, y + 119, Ui.DIM);
        for (int i = 0; i < Math.min(ROWS, l.size()); i++) {
            var e = l.get(i + scroll); int ry = y + 85 + i * 15; boolean h = hot(mx, my, x + 13, ry, W - 26, 14); if (h) g.fill(x + 13, ry, x + W - 13, ry + 14, Ui.HOVER);
            boolean on = minecraft.getConnection().getPlayerInfo(e.getKey()) != null; g.fill(x + 17, ry + 5, x + 21, ry + 9, on ? 0xFF000000 | Ui.GOOD : Ui.LINE);
            g.drawString(font, e.getValue(), x + 26, ry + 3, Ui.TEXT, false);
            if (mine) { boolean k = hot(mx, my, x + W - 29, ry, 14, 14); g.drawCenteredString(font, "x", x + W - 22, ry + 3, k ? Ui.BAD : Ui.DIM); zones.add(new Zone(x + W - 29, ry, 14, 14, () -> send(Net.Access.REMOVE, e.getKey().toString()))); }
        }
        if (l.size() > ROWS) { int th = 76 * ROWS / l.size(), ty = y + 85 + (76 - th) * scroll / (l.size() - ROWS); g.fill(x + W - 13, ty, x + W - 12, ty + th, Ui.ACC); }
        // ---- quem esta no servidor agora
        int cx = x + 12, cy = y + 180; g.drawString(font, Component.translatable("screen.exoarmors.access.online"), x + 12, y + 168, Ui.DIM, false); boolean any = false;
        for (var i : minecraft.getConnection().getOnlinePlayers()) {
            var p = i.getProfile(); if (!mine || p.getId().equals(o.id) || p.getId().equals(minecraft.player.getUUID()) || o.trusted.containsKey(p.getId())) continue;
            int w = font.width(p.getName()) + 10; if (cx + w > x + W - 12) { cx = x + 12; cy += 15; if (cy > y + 196) break; }
            Ui.button(g, font, cx, cy, w, 13, Component.literal(p.getName()), false, hot(mx, my, cx, cy, w, 13)); zones.add(new Zone(cx, cy, w, 13, () -> send(Net.Access.ADD, p.getName()))); cx += w + 4; any = true;
        }
        if (!any) g.drawString(font, "-", x + 12, y + 181, Ui.DIM, false);
    }
    private static boolean hot(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private void row(GuiGraphics g, int x, int y, Component t, boolean on, boolean can, int mx, int my, Runnable r) {
        Ui.toggle(g, x, y, on); g.drawString(font, t, x + 26, y + 2, can && hot(mx, my, x, y, W - 24, 12) ? 0xFFFFFF : Ui.TEXT, false); if (can) zones.add(new Zone(x, y, W - 24, 12, r));
    }
    @Override public boolean keyPressed(int k, int s, int m) { if (name.isFocused() && (k == 257 || k == 335)) { add(); return true; } return super.keyPressed(k, s, m); }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { scroll -= (int) Math.signum(dy); return true; }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        for (Zone z : List.copyOf(zones)) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2f)); z.run.run(); return true; }
        return super.mouseClicked(mx, my, b);
    }
}

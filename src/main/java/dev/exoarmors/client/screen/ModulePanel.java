package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.ModuleItem;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** Quadro de modulos, 152x194: peca, o que esta instalado e o que ha no inventario para instalar. */
final class ModulePanel {
    private record Zone(int x, int y, int w, int h, Runnable run) {}
    private final List<Zone> zones = new ArrayList<>(); private int slot = 1, from, over; private boolean picked;
    /** Rolagem da lista quando ha mais de seis modulos. */
    boolean scroll(double v) { if (over <= 0) return false; from = Math.clamp(from - (int) Math.signum(v), 0, over); return true; }
    List<Component> tip = List.of();

    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private void send(int a, BlockPos pos, SuitModule m) { PacketDistributor.sendToServer(new Net.ModuleAction(a, Optional.ofNullable(pos), slot, m)); }

    /** pos nulo = armadura vestida: da para ligar e desligar, mas nao trocar. */
    void draw(GuiGraphics g, Font font, int x, int y, IntFunction<ItemStack> piece, BlockPos pos, boolean free, int mx, int my) {
        zones.clear(); tip = List.of(); var p = Minecraft.getInstance().player;
        if (!picked || piece.apply(slot).isEmpty()) for (int i : new int[]{1, 0, 2, 3}) if (!piece.apply(i).isEmpty()) { slot = i; picked = true; break; }
        for (int i = 0; i < 4; i++) {
            int bx = x + i * 38, k = i; ItemStack s = piece.apply(i); boolean on = i == slot && !s.isEmpty(), h = in(mx, my, bx, y, 36, 22);
            g.fill(bx, y, bx + 36, y + 22, on ? Ui.ON : h && !s.isEmpty() ? Ui.HOVER : Ui.PANEL); g.renderOutline(bx, y, 36, 22, on ? Ui.ACC : Ui.LINE);
            if (s.isEmpty()) { g.drawCenteredString(font, "-", bx + 18, y + 7, 0x33404D); continue; }
            g.renderItem(s, bx + 2, y + 3); String n = Modules.of(s).used() + "/" + Modules.room(Suit.type(s)); small(g, font, n, bx + 20, y + 8, Ui.DIM);
            zones.add(new Zone(bx, y, 36, 22, () -> { slot = k; from = 0; picked = true; }));
        }
        ItemStack s = piece.apply(slot); y += 28;
        if (Suit.type(s) == null) { wrap(g, font, "module.none", x, y); return; }
        Modules m = Modules.of(s); List<SuitModule> l = m.list();
        if (l.isEmpty()) wrap(g, font, "module.empty", x, y);
        over = Math.max(0, l.size() - 6); from = Math.min(from, over); if (over > 0) { int bar = 108 * 6 / l.size(), at = y + (108 - bar) * from / over; g.fill(x + 153, y, x + 155, y + 107, Ui.PANEL); g.fill(x + 153, at, x + 155, at + bar, Ui.ACC); }
        boolean powered = Modules.of(piece.apply(1)).powered();
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            SuitModule k = l.get(i + from); int ry = y + i * 18; boolean idle = k == SuitModule.SOLAR && powered, on = m.on(k) && !idle, h = in(mx, my, x, ry, 152, 17);
            g.fill(x, ry, x + 152, ry + 17, h ? Ui.HOVER : Ui.PANEL); g.fill(x, ry, x + 2, ry + 17, 0xFF000000 | (on ? k.color : 0x33404D));
            g.renderItem(new ItemStack(Reg.MODULE.get(k).get()), x + 3, ry);
            String nm = k.title().getString(); float f = Math.min(1, 80f / font.width(nm));
            g.pose().pushPose(); g.pose().translate(x + 21, ry + 2 + (1 - f) * 4, 0); g.pose().scale(f, f, 1); g.drawString(font, nm, 0, 0, on ? Ui.TEXT : 0x55606C, false); g.pose().popPose();
            int max = ExoConfig.get(k.config().max); for (int q = 0; q < Math.min(max, 12); q++) g.fill(x + 21 + q * 6, ry + 12, x + 26 + q * 6, ry + 14, 0xFF000000 | (q < m.level(k) ? on ? k.color : 0x55606C : 0x232C36));
            int tx = x + (pos == null ? 126 : 112); // liga/desliga
            Ui.toggle(g, tx, ry + 3, m.on(k));
            zones.add(new Zone(tx, ry, 22, 17, () -> send(Net.ModuleAction.TOGGLE, pos, k)));
            if (pos != null) { boolean o = in(mx, my, x + 137, ry, 14, 17); g.drawCenteredString(font, "x", x + 144, ry + 4, !free ? 0x33404D : o ? Ui.BAD : Ui.DIM); if (free) zones.add(new Zone(x + 137, ry, 14, 17, () -> send(Net.ModuleAction.REMOVE, pos, k))); if (o) tip = List.of(Component.translatable("screen.exoarmors.module.remove")); }
            if (h && tip.isEmpty()) { tip = named(k); if (idle) tip.add(Component.translatable("screen.exoarmors.module.solar_off").withColor(0xFFB050)); }
        }
        if (pos == null) { wrap(g, font, "module.worn", x, y + 118); return; }
        y += 112; g.drawString(font, Component.translatable("screen.exoarmors.module.stock"), x, y, Ui.DIM, false); y += 11;
        Map<SuitModule, Integer> have = new TreeMap<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).getItem() instanceof ModuleItem q) have.merge(q.module, p.getInventory().getItem(i).getCount(), Integer::sum);
        if (p.isCreative()) for (SuitModule k : SuitModule.values()) if (k.available() && k.fits(slot)) have.putIfAbsent(k, 0);
        if (have.isEmpty()) { wrap(g, font, "module.bring", x, y); return; }
        int i = 0;
        for (var e : have.entrySet()) {
            if (i >= 24) break; int bx = x + i % 8 * 19, by = y + i / 8 * 19; SuitModule k = e.getKey(); String no = Modules.refusal(s, slot, k); boolean ok = no == null && free; i++;
            g.fill(bx, by, bx + 18, by + 18, ok && in(mx, my, bx, by, 18, 18) ? Ui.ON : Ui.PANEL); g.renderOutline(bx, by, 18, 18, ok ? 0xFF000000 | Ui.mul(k.color, .6f) : Ui.LINE);
            ItemStack q = new ItemStack(Reg.MODULE.get(k).get(), Math.max(1, e.getValue())); g.renderItem(q, bx + 1, by + 1); g.renderItemDecorations(font, q, bx + 1, by + 1);
            if (!ok) { g.pose().pushPose(); g.pose().translate(0, 0, 250); g.fill(bx + 1, by + 1, bx + 17, by + 17, 0xB0090D12); g.pose().popPose(); }
            if (in(mx, my, bx, by, 18, 18)) { List<Component> t = new ArrayList<>(named(k)); t.add(no == null ? Component.translatable("screen.exoarmors.module.install").withColor(0x46D6C4) : Component.translatable("message.exoarmors.fail." + no).withColor(0xFF6B5A)); tip = t; }
            if (ok) zones.add(new Zone(bx, by, 18, 18, () -> send(Net.ModuleAction.INSTALL, pos, k)));
        }
    }
    static List<Component> named(SuitModule k) { List<Component> l = new ArrayList<>(); l.add(k.title().withColor(k.color)); l.addAll(ModuleItem.describe(k)); return l; }
    private static void small(GuiGraphics g, Font f, String s, int x, int y, int c) { g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(.75f, .75f, 1); g.drawString(f, s, 0, 0, c, false); g.pose().popPose(); }
    private static void wrap(GuiGraphics g, Font f, String k, int x, int y) { var l = f.split(Component.translatable("screen.exoarmors." + k), 150); for (int i = 0; i < l.size(); i++) g.drawString(f, l.get(i), x, y + 2 + i * 10, Ui.DIM, false); }
    boolean click(double mx, double my) {
        for (Zone z : List.copyOf(zones)) if (in(mx, my, z.x, z.y, z.w, z.h)) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); z.run.run(); return true; }
        return false;
    }
}

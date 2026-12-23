package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.block.RackBlockEntity;
import dev.exoarmors.client.*;
import dev.exoarmors.data.Paint;
import dev.exoarmors.net.Net;
import java.util.Optional;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Modulos da armadura vestida (pos nulo) ou da pendurada na Doca MK1, com a previa ao lado. */
public class ModuleScreen extends Screen {
    private static final int W = 266, H = 226;
    private final BlockPos pos; private final ModulePanel panel = new ModulePanel(); private int[] lock, access;
    public ModuleScreen(BlockPos p) { super(Component.translatable("screen.exoarmors.modules")); pos = p; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { if (pos != null && (rack() == null || minecraft.player.distanceToSqr(pos.getCenter()) > 100)) onClose(); }
    private RackBlockEntity rack() { return minecraft.level.getBlockEntity(pos) instanceof RackBlockEntity r ? r : null; }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        try { Ui.theme(pos != null || SuitType.like(Suit.type(minecraft.player.getItemBySlot(Suit.SLOTS[1])), SuitType.MK1)); if (pos == null && SuitType.like(Suit.type(minecraft.player.getItemBySlot(Suit.SLOTS[1])), SuitType.MK3)) Ui.neon(Hud.accent(minecraft.player)); body(g, mx, my); } finally { Ui.theme(false); }
    }
    private void body(GuiGraphics g, int mx, int my) {
        int x = (width - W) / 2, y = (height - H) / 2; RackBlockEntity r = pos == null ? null : rack(); if (pos != null && r == null) return;
        IntFunction<ItemStack> at = r == null ? i -> minecraft.player.getItemBySlot(Suit.SLOTS[i]) : i -> r.items.getStackInSlot(i);
        ItemStack face = at.apply(1); for (int i = 0; i < 4 && face.isEmpty(); i++) face = at.apply(i);
        int c = Suit.type(face) == null ? 0x46D6C4 : Paint.of(face).light();
        Ui.window(g, x, y, W, H, c); if (Ui.neon) Neon.title(g, title.getString(), x + 9, y + 7, c, 1); else g.drawString(font, title, Ui.steam ? x + W / 2 - font.width(title) / 2 : x + 8, y + 7, Ui.steam ? Ui.TEXT : c, false);
        if (Ui.steam) Steam.frame(g, Steam.WELL, x + 7, y + 19, 92, 200, 1); else { g.fill(x + 8, y + 20, x + 98, y + 218, 0xFF090D12); g.renderOutline(x + 7, y + 19, 92, 200, Ui.LINE); }
        if (r != null) { // pressao da doca num manometro, carga da armadura em valvulas
            float f = r.energy.getEnergyStored() / (float) Math.max(1, r.energy.getMaxEnergyStored()); long e = 0, m = 0; for (int i = 0; i < 4; i++) if (at.apply(i).getItem() instanceof dev.exoarmors.item.ExoArmorItem q) { e += dev.exoarmors.item.ExoArmorItem.energy(at.apply(i)); m += q.capacity(at.apply(i)); }
            Steam.gauge(g, x + 11, y + 23, 30, f + (f > 0 ? (float) Math.sin(System.currentTimeMillis() / 140d) * .006f : 0), 1); Steam.nixie(g, x + 58, y + 27, 18, m == 0 ? 0 : (int) (100 * e / m), 3, 1);
        }
        if (Suit.type(face) != null) SuitPreview.stacks(g, at, x + 53, r != null ? y + 118 : y + 112, r != null ? 54 : 62, (System.currentTimeMillis() % 14000) / 14000f * 360);
        lock = access = null;
        if (r != null) { // a Doca MK1 nao tem outra tela: o modo privado fica aqui
            boolean on = r.owner.locked, h = mx >= x + 12 && mx < x + 94 && my >= y + 183 && my < y + 198, k = mx >= x + 12 && mx < x + 94 && my >= y + 200 && my < y + 215; lock = new int[]{x + 12, y + 183}; access = new int[]{x + 12, y + 200};
            Ui.button(g, font, x + 12, y + 183, 82, 15, Component.translatable("screen.exoarmors.dock." + (on ? "private" : "public")), on, h);
            Ui.button(g, font, x + 12, y + 200, 82, 15, Component.translatable("screen.exoarmors.access"), false, k);
            if (h) setTooltipForNextRenderPass(Component.translatable("screen.exoarmors.dock.private.tip"));
        }
        panel.draw(g, font, x + 106, y + 20, at, pos, r == null || r.mode == 0, mx, my);
        if (!panel.tip.isEmpty()) g.renderComponentTooltip(font, panel.tip, mx, my);
    }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { return panel.scroll(v); }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (access != null && mx >= access[0] && mx < access[0] + 82 && my >= access[1] && my < access[1] + 15) { minecraft.setScreen(new AccessScreen(pos, this)); return true; }
        if (lock != null && mx >= lock[0] && mx < lock[0] + 82 && my >= lock[1] && my < lock[1] + 14) { PacketDistributor.sendToServer(new Net.ModuleAction(Net.ModuleAction.PRIVATE, Optional.of(pos), 0, dev.exoarmors.data.SuitModule.BATTERY)); return true; }
        return panel.click(mx, my) || super.mouseClicked(mx, my, b);
    }
}

package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.PacketDistributor;

/** Ajustes do Carregador sem Fio: o que carregar, quanta energia guardar e ate onde alcancar. */
public class ChargerScreen extends Screen {
    private static final int W = 232, H = 128, GOLD = 0xFFC23C; private int value, sent; private boolean drag;
    public ChargerScreen() { super(Component.translatable("config.exoarmors.charger")); value = sent = Charger.of(net.minecraft.client.Minecraft.getInstance().player); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { if (!Modules.of(minecraft.player.getItemBySlot(EquipmentSlot.LEGS)).levels().containsKey(SuitModule.WIRELESS)) onClose(); }
    private void send() { if (value != sent) PacketDistributor.sendToServer(new Net.ChargerSet(sent = value)); }
    private static Component t(String k, Object... a) { return Component.translatable("charger.exoarmors." + k, a); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); try { Ui.neon(GOLD); draw(g, mx, my); } finally { Ui.theme(false); } }
    private void draw(GuiGraphics g, int mx, int my) {
        int x = (width - W) / 2, y = (height - H) / 2, n = Modules.active(minecraft.player, SuitModule.WIRELESS), need = ExoConfig.get(ExoConfig.CHARGER_BLOCKS), max = ExoConfig.get(ExoConfig.CHARGER_RANGE); boolean far = Charger.blocks(minecraft.player);
        Ui.window(g, x, y, W, H, GOLD); g.drawString(font, title, x + 12, y + 9, GOLD, false); Component rate = t("rate", String.format("%,d", (long) SuitModule.WIRELESS.force(n))); g.drawString(font, rate, x + W - 12 - font.width(rate), y + 9, Ui.DIM, false);
        for (int i = 0; i < 2; i++) { boolean ok = i == 0 || far, h = in(mx, my, x + 12, y + 28 + i * 18, W - 24, 13); Ui.toggle(g, x + 12, y + 28 + i * 18, (value & 1 << i) != 0 && ok); g.drawString(font, i == 0 ? t("items") : ok ? t("blocks") : t("blocks.locked", need), x + 38, y + 30 + i * 18, !ok ? 0x6A6078 : h ? 0xFFFFFF : Ui.TEXT, false); }
        g.drawString(font, t("range", Charger.range(value)), x + 12, y + 68, far ? Ui.TEXT : 0x6A6078, false); for (int i = 0; i < max; i++) { boolean on = i < Charger.range(value) && far; g.fill(x + 120 + i * 100 / max, y + 67, x + 118 + (i + 1) * 100 / max, y + 77, on ? 0xFF000000 | GOLD : Ui.PANEL); }
        int v = Charger.reserve(value); g.drawString(font, t("reserve", v), x + 12, y + 90, Ui.TEXT, false); g.fill(x + 120, y + 92, x + 218, y + 95, Ui.LINE); int kx = x + 120 + v * 94 / 95; g.fill(x + 120, y + 92, kx, y + 95, 0xFF000000 | GOLD); g.fill(kx, y + 88, kx + 4, y + 99, 0xFFFFFFFF);
        var l = font.split(t("info"), W - 24); for (int i = 0; i < Math.min(1, l.size()); i++) g.drawString(font, l.get(i), x + 12, y + 108 + i * 10, Ui.DIM, false);
    }
    private boolean slide(double mx) { value = value & ~(255 << 8) | Mth.clamp((int) Math.round((mx - (width - W) / 2.0 - 121) / 94 * 19) * 5, 0, 95) << 8; return true; }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        int x = (width - W) / 2, y = (height - H) / 2, max = ExoConfig.get(ExoConfig.CHARGER_RANGE); boolean far = Charger.blocks(minecraft.player);
        for (int i = 0; i < 2; i++) if (in(mx, my, x + 12, y + 28 + i * 18, W - 24, 13) && (i == 0 || far)) { value ^= 1 << i; click(); return true; }
        if (far && in(mx, my, x + 120, y + 66, 100, 12)) { value = value & ~(15 << 16) | Mth.clamp((int) ((mx - x - 120) * max / 100) + 1, 1, max) << 16; click(); return true; }
        if (in(mx, my, x + 116, y + 86, 108, 14)) { drag = true; return slide(mx); } return super.mouseClicked(mx, my, b);
    }
    private void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); send(); }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return drag ? slide(mx) : super.mouseDragged(mx, my, b, dx, dy); }
    @Override public boolean mouseReleased(double mx, double my, int b) { if (drag) { drag = false; send(); } return super.mouseReleased(mx, my, b); }
    @Override public void onClose() { send(); super.onClose(); }
}

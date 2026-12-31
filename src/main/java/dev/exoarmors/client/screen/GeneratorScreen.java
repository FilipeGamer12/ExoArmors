package dev.exoarmors.client.screen;

import dev.exoarmors.block.*;
import dev.exoarmors.client.Steam;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Combustivel a esquerda, situacao no meio e a energia guardada a direita. O MK1 usa latao e manometro; os outros, as cores da armadura do nivel. */
public class GeneratorScreen extends AbstractContainerScreen<GeneratorMenu> {
    private static final int[] COLOR = {Steam.AMBER, 0x54E8FF, 0xB862FF, 0x3CFFB4}; private static final int GX = 150, GY = 20, GS = 42, PX = 64, PW = 80;
    private final int color;
    public GeneratorScreen(GeneratorMenu m, Inventory i, Component t) { super(m, i, t); color = COLOR[m.tier - 1]; imageWidth = 200; imageHeight = 180; }
    private static Component t(String k, Object... a) { return Component.translatable("screen.exoarmors.generator." + k, a); }
    private static String n(long v) { return String.format("%,d", v); }
    private void theme() { Ui.theme(menu.tier == 1); if (menu.tier == 3) Ui.neon(color); }
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        theme(); int x = leftPos, y = topPos, st = menu.status(), c = x + PX + PW / 2; boolean steam = menu.tier == 1;
        Ui.window(g, x, y, imageWidth, imageHeight, color); menu.slots.forEach(s -> Ui.slot(g, x + s.x, y + s.y)); int lamp = st == GeneratorBlockEntity.BURNING ? Ui.GOOD : st == GeneratorBlockEntity.FULL ? 0xFFC04A : Ui.BAD;
        if (steam) { Steam.frame(g, Steam.WELL, x + PX, y + 20, PW, 57, 1); Steam.bulb(g, c - 6, y + 24, 12, st == GeneratorBlockEntity.BURNING ? 1 : st == GeneratorBlockEntity.FULL ? 2 : 3, 1); }
        else { g.fill(x + PX, y + 20, x + PX + PW, y + 77, Ui.PANEL); g.renderOutline(x + PX, y + 20, PW, 57, Ui.LINE); g.fill(c - 12, y + 28, c + 12, y + 30, 0xFF000000 | lamp); g.fill(c - 12, y + 27, c + 12, y + 31, 0x30000000 | lamp & 0xFFFFFF); }
        Ui.center(g, font, t(st == GeneratorBlockEntity.BURNING ? "burning" : st == GeneratorBlockEntity.FULL ? "full" : "empty"), c, y + 38, PW - 6, Ui.TEXT, false);
        Ui.center(g, font, Component.literal("+" + n(menu.rate()) + " FE/t"), c, y + 49, PW - 6, menu.rate() > 0 ? color : Ui.DIM, false);
        int s = menu.burn() / 20; if (s > 0) Ui.center(g, font, t("time", String.format("%d:%02d", s / 60, s % 60)), c, y + 60, PW - 6, Ui.DIM, false);
        int h = Math.min(34, Math.round(34f * menu.burn() / menu.burnMax())); g.fill(x + 54, y + 20, x + 58, y + 56, steam ? 0xFF1A110A : 0xFF0A0E13); g.fillGradient(x + 55, y + 55 - h, x + 57, y + 55, steam ? 0xFFFFC860 : 0xFF000000 | color, steam ? 0xFFE05A1E : 0xFF000000 | Ui.mul(color, .5f));
        if (steam) Steam.gauge(g, x + GX, y + GY, GS, menu.energy() / (float) menu.capacity(), 1); else Ui.vbar(g, x + GX + 12, y + GY + 1, 18, 40, menu.energy() / (float) menu.capacity(), color);
        Ui.theme(false);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        theme(); Ui.left(g, font, title.getString(), 8, 6, imageWidth - 16, color); g.drawString(font, playerInventoryTitle, 20, 86, Ui.DIM, false); Ui.center(g, font, Component.literal(100L * menu.energy() / menu.capacity() + "%"), GX + GS / 2, 65, GS, Ui.TEXT, false); Ui.theme(false);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); renderTooltip(g, mx, my); if (!menu.getCarried().isEmpty()) return;
        if (isHovering(GX, GY, GS, GS + 12, mx, my)) g.renderTooltip(font, Component.literal(n(menu.energy()) + " / " + n(menu.capacity()) + " FE"), mx, my);
        for (int i = 0; i < menu.own(); i++) if (!menu.slots.get(i).hasItem() && isHovering(menu.slots.get(i).x, menu.slots.get(i).y, 16, 16, mx, my)) g.renderTooltip(font, font.split(t(i < menu.tier ? "fuel" : i == menu.tier ? "charge" : "muffler"), 170), mx, my);
    }
}

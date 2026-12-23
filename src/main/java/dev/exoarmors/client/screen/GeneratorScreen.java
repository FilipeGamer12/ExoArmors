package dev.exoarmors.client.screen;

import dev.exoarmors.block.GeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class GeneratorScreen extends AbstractContainerScreen<GeneratorMenu> {
    public GeneratorScreen(GeneratorMenu m, Inventory i, Component t) { super(m, i, t); }
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        Ui.window(g, leftPos, topPos, imageWidth, imageHeight, 0xFF962C);
        menu.slots.forEach(s -> Ui.slot(g, leftPos + s.x, topPos + s.y));
        int e = menu.data.get(0) & 0xFFFF, burn = menu.data.get(1), max = Math.max(1, menu.data.get(2));
        Ui.vbar(g, leftPos + 150, topPos + 20, 12, 52, e / 50_000f, 0xFF962C);
        g.fill(leftPos + 80, topPos + 60, leftPos + 96, topPos + 63, 0xFF241C16); g.fill(leftPos + 80, topPos + 60, leftPos + 80 + 16 * burn / max, topPos + 63, 0xFFFF962C);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0xFF962C, false); g.drawString(font, playerInventoryTitle, 8, 73, 0x8FA0B0, false);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); renderTooltip(g, mx, my);
        if (isHovering(150, 20, 12, 52, mx, my)) g.renderTooltip(font, Component.literal(String.format("%,d / 50.000 FE", menu.data.get(0) & 0xFFFF)), mx, my);
    }
}

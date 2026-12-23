package dev.exoarmors.client.screen;

import dev.exoarmors.block.CrateMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class CrateScreen extends AbstractContainerScreen<CrateMenu> {
    public CrateScreen(CrateMenu m, Inventory i, Component t) { super(m, i, t); }
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) { Ui.window(g, leftPos, topPos, imageWidth, imageHeight, 0x46D6C4); menu.slots.forEach(s -> Ui.slot(g, leftPos + s.x, topPos + s.y)); }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) { g.drawString(font, title, 8, 6, 0x46D6C4, false); g.drawString(font, playerInventoryTitle, 8, 73, Ui.DIM, false); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); renderTooltip(g, mx, my); }
}

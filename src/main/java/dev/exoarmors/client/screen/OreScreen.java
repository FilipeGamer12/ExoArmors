package dev.exoarmors.client.screen;

import dev.exoarmors.JervisServer;
import dev.exoarmors.client.JervisClient;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.common.Tags;

/** Qual minerio o Jervis deve procurar: um botao por tipo, somando as versoes de cada pedra. */
public class OreScreen extends Screen {
    private static final int COLS = 9, W = COLS * 22 + 20; private final List<ItemStack> ores = new ArrayList<>(); private int scroll;
    public OreScreen() { super(JervisClient.t("menu.ore")); }
    @Override protected void init() {
        ores.clear(); List<java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState>> have = new ArrayList<>();
        BuiltInRegistries.BLOCK.getTag(Tags.Blocks.ORES).ifPresent(t -> t.forEach(h -> { Block b = h.value(); if (b.asItem() == Items.AIR || have.stream().anyMatch(q -> q.test(b.defaultBlockState()))) return; have.add(JervisServer.same(b)); ores.add(new ItemStack(b)); }));
        if (ores.stream().noneMatch(s -> s.is(Items.ANCIENT_DEBRIS))) ores.add(new ItemStack(Items.ANCIENT_DEBRIS));
    }
    @Override public boolean isPauseScreen() { return false; }
    private int rows() { return (ores.size() + COLS - 1) / COLS; } private int shown() { return Math.min(8, Math.max(1, rows())); }
    private int left() { return (width - W) / 2; } private int top() { return (height - shown() * 22 - 36) / 2; }
    private int at(double mx, double my) { int x = (int) (mx - left() - 10), y = (int) (my - top() - 26); if (x < 0 || y < 0 || x >= COLS * 22 || y >= shown() * 22) return -1; int i = (y / 22 + scroll) * COLS + x / 22; return i < ores.size() ? i : -1; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt); try { Ui.neon(0xFFD27A); int x = left(), y = top(); Ui.window(g, x, y, W, shown() * 22 + 36, 0xFFD27A); g.drawString(font, title, x + 10, y + 9, 0xFFD27A, false); int hot = at(mx, my);
            for (int i = scroll * COLS; i < Math.min(ores.size(), (scroll + shown()) * COLS); i++) { int bx = x + 10 + i % COLS * 22, by = y + 26 + (i / COLS - scroll) * 22; g.fill(bx, by, bx + 20, by + 20, i == hot ? Ui.ON : Ui.PANEL); g.renderOutline(bx, by, 20, 20, i == hot ? Ui.ACC : Ui.LINE); g.renderItem(ores.get(i), bx + 2, by + 2); }
        } finally { Ui.theme(false); }
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); int i = at(mx, my); if (i >= 0) g.renderTooltip(font, ores.get(i).getHoverName(), mx, my); }
    @Override public boolean mouseClicked(double mx, double my, int b) { int i = at(mx, my); if (i < 0) return super.mouseClicked(mx, my, b); JervisClient.ask(JervisServer.ORE, BuiltInRegistries.ITEM.getKey(ores.get(i).getItem()).toString(), 1); onClose(); return true; }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, rows() - shown())); return true; }
    /** Para testes automaticos. */
    public int count() { return ores.size(); }
}

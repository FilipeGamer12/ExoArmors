package dev.exoarmors.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Desenhos dos menus de ferramentas e do Jervis: textures/gui/nano.png, brancos, coloridos na hora (tools/v11.py). */
public final class NanoIcons {
    private static final ResourceLocation TEX = ExoArmors.id("textures/gui/nano.png"); private static final int CELL = 24, W = 240, H = 144;
    public static final int AUTO = 0, OFF = 1, TOOL = 2, PRECISION = 10, ORE = 13, ENCHANT = 14, NAV = 15, PILOT = 16, SITE = 17, THREAT = 18, GUARD = 19, BUTLER = 20, STATUS = 21, CONFIG = 22, DOCK = 23, BED = 24, DEATH = 25, SHIFT = 26, MAP = 27, MARKS = 28, BUILD = 40, DRILL = 48, HARPOON = 50, PLAN = 52, ZIP = 54, LAMP = 55, SONAR_LOOP = 56;
    public static void draw(GuiGraphics g, int i, float x, float y, int size, int rgb, float a) {
        g.flush(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.setShaderColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, a); g.pose().pushPose(); g.pose().translate(x, y, 0); g.blit(TEX, 0, 0, size, size, i % 10 * CELL, i / 10 * CELL, CELL, CELL, W, H); g.pose().popPose(); RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    public static int of(Net.Place p) { return switch (p.kind()) { case 0 -> DOCK; case 1 -> BED; case 2 -> DEATH; case 3 -> SHIFT; case 5 -> MAP; default -> MARKS + Math.clamp(p.icon(), 0, dev.exoarmors.data.Jervis.ICONS - 1); }; }
    public static void place(GuiGraphics g, Net.Place p, float x, float y, int size, float a) { draw(g, of(p), x, y, size, ShieldFx.mixWhite(p.color(), .2f), a); }
    static dev.exoarmors.client.screen.RadialScreen.Icon radial(int i, int rgb) { return (g, x, y, hot) -> { int s = hot ? 28 : 24; draw(g, i, x - s / 2f, y - s / 2f, s, hot ? 0xFFFFFF : rgb, 1); }; }
    private NanoIcons() {}
}

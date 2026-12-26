package dev.exoarmors.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.DockBlockEntity;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.*;
import java.lang.Math;

/** Editor da MK2 e da MK3: a forma nao muda, mas cada bloco da armadura pode ter a propria cor. */
public class BlockPainter extends Screen {
    private static final int LEFT = 104, RIGHT = 122, BAR = 22;
    private record Zone(float x, float y, float w, float h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private record State(Map<Integer, Integer> cubes, Paint paint) {}
    private final BlockPos pos; private final Screen back; private final SuitType suit; private final ExoSuitModel model; private final List<ExoSuitModel.Block> blocks; private final int accent;
    private Map<Integer, Integer> cubes; private Paint paint; private String text; private final ArrayDeque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>(); private final List<Zone> zones = new ArrayList<>();
    /** 0 pintar, 1 apagar, 2 pegar a cor. */
    private int tool, channel = 3; private boolean mirror = true, whole; private int color = 0xE8402A; private float[] hsv = {0, 0, 1}; private Component tip, note; private long noteAt;
    /** 0 nada, 1 girar, 2 mover, 3 pintar arrastando, 4 quadro de cor, 5 matiz. */
    private int drag; private float yaw = 25, pitch = -8, zoom = 1, panX, panY; private final Set<Integer> done = new HashSet<>();

    public BlockPainter(BlockPos p, Screen back, ItemStack face) {
        super(Component.translatable("paint.exoarmors.title")); pos = p; this.back = back; suit = Suit.type(face); model = ExoSuitModel.get(suit); paint = Paint.of(face); cubes = new HashMap<>(BlockPaint.map(paint.design())); paint = paint.as(""); accent = 0xFF000000 | suit.color; model.neutral(); blocks = model.blocks(); sync(); readHsv();
    }
    private static Component t(String k, Object... a) { return Component.translatable("paint.exoarmors." + k, a); }
    /** Para testes. */ public int count() { return blocks.size(); } public int painted() { return cubes.size(); } public void brush(int c) { color = c; channel = 3; readHsv(); } public int[] spot(int i) { Vector3f v = project(blocks.get(i), .5f, .5f, .5f); return new int[]{(int) v.x, (int) v.y}; } public void turn(float y, float p) { yaw = y; pitch = p; } public void apply() { PacketDistributor.sendToServer(new Net.BlockColors(paint, text)); minecraft.setScreen(null); minecraft.player.closeContainer(); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(back); }
    @Override public void tick() { if (!(minecraft.level.getBlockEntity(pos) instanceof DockBlockEntity) || minecraft.player.distanceToSqr(pos.getCenter()) > 100) minecraft.setScreen(null); }

    // ------------------------------------------------------------------ alteracoes
    private void sync() { text = BlockPaint.text(cubes); }
    private void keep() { undo.push(new State(Map.copyOf(cubes), paint)); while (undo.size() > 80) undo.removeLast(); redo.clear(); }
    private void swap(ArrayDeque<State> a, ArrayDeque<State> b) { if (a.isEmpty()) return; b.push(new State(Map.copyOf(cubes), paint)); State s = a.pop(); cubes = new HashMap<>(s.cubes); paint = s.paint; sync(); readHsv(); }
    private void touch(int i) {
        if (i < 0 || !done.add(i)) return; if (tool == 2) { Integer c = cubes.get(i); if (c != null) { color = c; channel = 3; readHsv(); tool = 0; } return; }
        Set<Integer> all = new HashSet<>(); all.add(i); if (whole) for (ExoSuitModel.Block b : blocks) if (b.part().equals(blocks.get(i).part())) all.add(b.id()); if (mirror) for (int k : List.copyOf(all)) { int m = twin(k); if (m >= 0) all.add(m); }
        for (int k : all) if (tool == 1) cubes.remove(k); else cubes.put(k, color); sync(); minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.9f, .12f));
    }
    /** O bloco do outro lado do corpo. */
    private int twin(int i) { ExoSuitModel.Block a = blocks.get(i); Vector3f c = a.center(); int best = -1; float d = .35f; for (ExoSuitModel.Block b : blocks) { if (b.id() == i) continue; Vector3f q = b.center(); float e = new Vector3f(-c.x * 16, c.y * 16, c.z * 16).distance(q.x * 16, q.y * 16, q.z * 16) + 2 * Math.abs(a.volume() - b.volume()) / Math.max(a.volume(), .01f); if (e < d) { d = e; best = b.id(); } } return best; }
    private void say(Component c) { note = c; noteAt = net.minecraft.Util.getMillis(); }
    private int current() { return channel == 0 ? paint.primary() : channel == 1 ? paint.secondary() : channel == 2 ? paint.light() : color; }
    private void color(int c) { if (channel == 0) paint = new Paint(c, paint.secondary(), paint.light()); else if (channel == 1) paint = new Paint(paint.primary(), c, paint.light()); else if (channel == 2) paint = new Paint(paint.primary(), paint.secondary(), c); else color = c; }
    private void readHsv() { int c = current(); hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null); }
    private void slide(double mx, double my) { int x = width - RIGHT + 6; if (drag == 4) { hsv[1] = (float) Mth.clamp((mx - x) / 89, 0, 1); hsv[2] = 1 - (float) Mth.clamp((my - 42) / 59, 0, 1); } else hsv[0] = (float) Mth.clamp((my - 42) / 59, 0, .999); color(Mth.hsvToRgb(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF); }

    // ------------------------------------------------------------------ vista 3D
    private int cx() { return LEFT + (width - LEFT - RIGHT) / 2; } private int cy() { return (height - BAR) / 2 + 6; }
    private float size() { return Math.min((height - BAR) * .42f, (width - LEFT - RIGHT) * .42f) * zoom; }
    private Matrix4f view() { float s = size(); return new Matrix4f().translate(cx() + panX, cy() + panY, 300).scale(s, s, -s).rotateX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD).translate(0, -.5f, 0); }
    private Vector3f project(ExoSuitModel.Block b, float u, float v, float w) { return view().transformPosition(b.at(u, v, w)); }
    private static final int[][] FACES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
    private Vector3f[] corners(ExoSuitModel.Block b, Matrix4f m) { Vector3f[] p = new Vector3f[8]; for (int i = 0; i < 8; i++) p[i] = m.transformPosition(b.at(i & 1, i >> 1 & 1, i >> 2)); return p; }
    private int pick(double mx, double my) {
        int best = -1; float top = -1e9f; Matrix4f m = view();
        for (ExoSuitModel.Block b : blocks) { Vector3f[] p = corners(b, m); for (int[] f : FACES) for (int k = 1; k < 3; k++) { Vector3f a = p[f[0]], q = p[f[k]], r = p[f[k + 1]]; float det = (q.y - r.y) * (a.x - r.x) + (r.x - q.x) * (a.y - r.y); if (Math.abs(det) < 1e-4) continue; float u = (float) ((q.y - r.y) * (mx - r.x) + (r.x - q.x) * (my - r.y)) / det, v = (float) ((r.y - a.y) * (mx - r.x) + (a.x - r.x) * (my - r.y)) / det; if (u < 0 || v < 0 || u + v > 1) continue; float z = u * a.z + v * q.z + (1 - u - v) * r.z; if (z > top) { top = z; best = b.id(); } } }
        return best;
    }
    private void outline(GuiGraphics g, ExoSuitModel.Block b, int c) { Vector3f[] p = corners(b, view()); var v = g.bufferSource().getBuffer(RenderType.guiOverlay()); var m = g.pose().last().pose(); for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) if ((i & bit) == 0) { Vector3f a = p[i], q = p[i | bit]; float dx = q.x - a.x, dy = q.y - a.y, l = (float) Math.sqrt(dx * dx + dy * dy); if (l < .01f) continue; float nx = -dy / l * .6f, ny = dx / l * .6f; v.addVertex(m, a.x - nx, a.y - ny, 0).setColor(c); v.addVertex(m, a.x + nx, a.y + ny, 0).setColor(c); v.addVertex(m, q.x + nx, q.y + ny, 0).setColor(c); v.addVertex(m, q.x - nx, q.y - ny, 0).setColor(c); } }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        zones.clear(); tip = null; int x1 = width - RIGHT, y1 = height - BAR; g.fill(0, 0, width, height, 0xFF070B10); g.fillGradient(LEFT, 0, x1, y1, 0xFF0B1016, 0xFF141B24); for (int i = 0; i < 7; i++) { float r = size() * (.28f + i * .13f), y = cy() + panY + size() * .98f; g.fill((int) (cx() + panX - r), (int) (y + i * 2.4f), (int) (cx() + panX + r), (int) (y + i * 2.4f) + 1, (0x50 - i * 10) << 24 | accent & 0xFFFFFF); }
        g.enableScissor(LEFT, 0, x1, y1); g.flush(); PoseStack ps = g.pose(); ps.pushPose(); float s = size(); ps.translate(cx() + panX, cy() + panY, 300); ps.scale(s, s, -s); ps.mulPose(Axis.XP.rotationDegrees(pitch)); ps.mulPose(Axis.YP.rotationDegrees(yaw)); ps.translate(0, -.5f, 0); Lighting.setupForEntityInInventory(); model.neutral(); for (int i = 0; i < 4; i++) model.draw(ps, g.bufferSource(), LightTexture.FULL_BRIGHT, i, 1, false, paint.as(text)); g.flush(); Lighting.setupFor3DItems(); ps.popPose();
        ps.pushPose(); ps.translate(0, 0, 700); int h = drag == 0 || drag == 3 ? mx > LEFT && mx < x1 && my < y1 ? pick(mx, my) : -1 : -1; if (h >= 0) { if (whole) for (ExoSuitModel.Block b : blocks) if (b.part().equals(blocks.get(h).part()) && b.id() != h) outline(g, b, 0x60FFFFFF); int k = mirror ? twin(h) : -1; if (k >= 0) outline(g, blocks.get(k), 0x70000000 | accent & 0xFFFFFF); outline(g, blocks.get(h), 0xFFFFFFFF); }
        g.flush(); g.disableScissor(); g.fill(0, 0, LEFT, y1, 0xF00B1118); g.fill(x1, 0, width, y1, 0xF00B1118); g.fill(0, y1, width, height, 0xF50D141C); int ln = 0xFF000000 | Ui.mul(accent, .4f); g.fill(LEFT - 1, 0, LEFT, y1, ln); g.fill(x1, 0, x1 + 1, y1, ln); g.fill(0, y1, width, y1 + 1, ln);
        // ---- ferramentas
        g.drawString(font, title, 6, 7, accent, false); String[] n = {"brush", "erase", "pick"}; for (int i = 0; i < 3; i++) { int k = i; button(g, 4, 22 + i * 17, 96, 15, t(n[i]), tool == i, mx, my, () -> tool = k); if (in(mx, my, 4, 22 + i * 17, 96, 15)) tip = t(n[i] + ".tip"); }
        button(g, 4, 78, 96, 15, t("mirror"), mirror, mx, my, () -> mirror = !mirror); if (in(mx, my, 4, 78, 96, 15)) tip = t("mirror.tip"); button(g, 4, 95, 96, 15, t("whole"), whole, mx, my, () -> whole = !whole); if (in(mx, my, 4, 95, 96, 15)) tip = t("whole.tip"); button(g, 4, 117, 96, 15, t("clear"), false, mx, my, () -> { if (!cubes.isEmpty()) { keep(); cubes.clear(); sync(); } }); if (in(mx, my, 4, 117, 96, 15)) tip = t("clear.tip");
        g.drawString(font, t("count", cubes.size(), blocks.size()), 6, y1 - 14, 0x55707A, false);
        // ---- cores
        int x = x1 + 6; int[] c = {paint.primary(), paint.secondary(), paint.light(), color}; g.drawString(font, t("channel." + channel), x, 7, accent, false); for (int i = 0; i < 4; i++) { int k = i, bx = x + i * 22 + (i == 3 ? 22 : 0); g.fill(bx, 19, bx + 20, 33, 0xFF000000 | c[i]); g.renderOutline(bx, 19, 20, 14, channel == i ? 0xFFFFFFFF : 0xFF2A3A44); if (in(mx, my, bx, 19, 20, 14)) tip = t("channel." + i); zones.add(new Zone(bx, 19, 20, 14, () -> { channel = k; readHsv(); })); }
        for (int i = 0; i < 90; i += 2) for (int j = 0; j < 60; j += 2) g.fill(x + i, 42 + j, x + i + 2, 42 + j + 2, 0xFF000000 | Mth.hsvToRgb(hsv[0] % 1, i / 88f, 1 - j / 58f)); g.renderOutline(x - 1, 41, 92, 62, 0xFF2A3A44); int qx = x + Math.round(hsv[1] * 89), qy = 42 + Math.round((1 - hsv[2]) * 59); g.renderOutline(qx - 2, qy - 2, 5, 5, 0xFFFFFFFF); g.renderOutline(qx - 3, qy - 3, 7, 7, 0xFF000000);
        for (int j = 0; j < 60; j++) g.fill(x + 97, 42 + j, x + 108, 43 + j, 0xFF000000 | Mth.hsvToRgb(j / 60f, 1, 1)); int hy = 42 + Math.round(hsv[0] * 59); g.fill(x + 95, hy, x + 110, hy + 1, 0xFFFFFFFF); g.drawString(font, String.format("#%06X", current()), x, 107, 0x8AA0AA, false);
        int[] sw = {0xF2F4F6, 0x9AA2AC, 0x3A3E48, 0x15171C, 0x262E42, 0x264280, 0x2E6F9E, 0x2F5D50, 0x5C6B3A, 0xC9A24A, 0xB5562E, 0x9E1B22, 0x8C3A66, 0x5A3E8C, 0x3CFFB4, 0x54E8FF, 0xFFC23C, 0xFF6B4A, 0xFF4FA3, 0xB862FF}; for (int i = 0; i < sw.length; i++) { int bx = x + i % 10 * 11, by = 120 + i / 10 * 11, q = sw[i]; g.fill(bx, by, bx + 10, by + 10, 0xFF000000 | q); if (in(mx, my, bx, by, 10, 10)) g.renderOutline(bx, by, 10, 10, 0xFFFFFFFF); zones.add(new Zone(bx, by, 10, 10, () -> { if (channel < 3) keep(); color(q); readHsv(); })); }
        boolean ok = minecraft.level.getBlockEntity(pos) instanceof DockBlockEntity d && d.mode == 0 && !d.crate, hb = in(mx, my, x, y1 - 22, 110, 17); g.fill(x, y1 - 22, x + 110, y1 - 5, ok ? 0xFF000000 | Ui.mul(accent, hb ? .55f : .38f) : 0xFF161E26); g.renderOutline(x, y1 - 22, 110, 17, ok ? accent : 0xFF2A3440); Ui.center(g, font, t("apply"), x + 55, y1 - 17, 104, ok ? 0xFFFFFF : 0x55606C, true); if (ok) zones.add(new Zone(x, y1 - 22, 110, 17, this::apply));
        // ---- barra
        Object[][] b = {{"undo", (Runnable) () -> swap(undo, redo)}, {"redo", (Runnable) () -> swap(redo, undo)}, {"copy", (Runnable) () -> { minecraft.keyboardHandler.setClipboard(BlockPaint.share(suit.id, paint, text)); say(t("copied")); }}, {"paste", (Runnable) () -> { Paint p = BlockPaint.parse(suit.id, minecraft.keyboardHandler.getClipboard()); if (p == null) { say(t("bad")); return; } keep(); cubes = new HashMap<>(BlockPaint.map(p.design())); paint = p.as(""); sync(); readHsv(); say(t("pasted")); }}}; int px = 4; for (Object[] q : b) { Component k = t((String) q[0]); int w = font.width(k) + 12; button(g, px, y1 + 4, w, 14, k, false, mx, my, (Runnable) q[1]); px += w + 3; } button(g, width - 50, y1 + 4, 46, 14, t("back"), false, mx, my, this::onClose);
        if (note != null && net.minecraft.Util.getMillis() - noteAt < 2600) { int w = font.width(note) + 14; g.fill(cx() - w / 2, 8, cx() + w / 2, 22, 0xE0101820); g.renderOutline(cx() - w / 2, 8, w, 14, accent); g.drawCenteredString(font, note, cx(), 11, 0xFFFFFF); }
        { Component k = t("help"); float f = Math.min(1, (width - LEFT - RIGHT - 8f) / font.width(k)); ps.pushPose(); ps.translate(cx(), y1 - 11, 0); ps.scale(f, f, 1); g.drawCenteredString(font, k, 0, 0, 0x5A7A80); ps.popPose(); } ps.popPose();
    }
    private static boolean in(double mx, double my, float x, float y, float w, float h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private void button(GuiGraphics g, int x, int y, int w, int h, Component c, boolean on, int mx, int my, Runnable r) { boolean o = in(mx, my, x, y, w, h); g.fill(x, y, x + w, y + h, on ? 0xFF000000 | Ui.mul(accent, .35f) : o ? 0xFF1A2A32 : 0xFF111B24); g.renderOutline(x, y, w, h, on ? accent : o ? 0xFF4A5A66 : 0xFF1C2A34); float k = Math.min(1, (w - 4f) / font.width(c)); g.pose().pushPose(); g.pose().translate(x + w / 2f, y + h / 2f - 4 * k + .5f, 0); g.pose().scale(k, k, 1); g.drawCenteredString(font, c, 0, 0, on || o ? 0xFFFFFF : 0xB4C4CC); g.pose().popPose(); zones.add(new Zone(x, y, w, h, r)); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); if (tip != null) { g.pose().pushPose(); g.pose().translate(0, 0, 900); g.renderTooltip(font, font.split(tip, 170), mx, my); g.pose().popPose(); } }

    // ------------------------------------------------------------------ mouse e teclado
    @Override public boolean mouseClicked(double mx, double my, int b) {
        int x = width - RIGHT + 6; if (in(mx, my, x, 42, 90, 60)) { if (channel < 3) keep(); drag = 4; slide(mx, my); return true; } if (in(mx, my, x + 95, 42, 16, 60)) { if (channel < 3) keep(); drag = 5; slide(mx, my); return true; }
        for (Zone z : List.copyOf(zones).reversed()) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.5f)); z.run.run(); return true; } if (mx < LEFT || mx > width - RIGHT || my > height - BAR) return true;
        int h = b == 0 ? pick(mx, my) : -1; if (h >= 0) { if (tool < 2) keep(); done.clear(); drag = 3; touch(h); } else drag = b == 2 || b == 1 && hasShiftDown() ? 2 : 1; return true;
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { if (drag == 1) { yaw += (float) dx * .8f; pitch = Mth.clamp(pitch - (float) dy * .6f, -89, 89); } else if (drag == 2) { panX += (float) dx; panY += (float) dy; } else if (drag == 3) touch(pick(mx, my)); else if (drag > 3) slide(mx, my); return true; }
    @Override public boolean mouseReleased(double mx, double my, int b) { drag = 0; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) { zoom = Mth.clamp(zoom * (dy > 0 ? 1.12f : 1 / 1.12f), .5f, 5); return true; }
    @Override public boolean keyPressed(int k, int s, int m) { if (hasControlDown() && k == 90) { swap(undo, redo); return true; } if (hasControlDown() && k == 89) { swap(redo, undo); return true; } return super.keyPressed(k, s, m); }
}

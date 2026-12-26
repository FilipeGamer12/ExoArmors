package dev.exoarmors.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import dev.exoarmors.data.NanoDesign.Box;
import dev.exoarmors.net.Net;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;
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

/** Editor de nanotecnologia da Doca MK3. Simples: formas prontas por parte do corpo. Avancado: cada bloco pode ser movido, esticado, girado, pintado ou criado. */
public class NanoEditor extends Screen {
    private static final int MINT = 0x46FFC8, LEFT = 104, RIGHT = 122, BAR = 22; private static final int[] AXIS = {0xFF5A5A, 0x6CE86C, 0x5A9CFF};
    private record Zone(float x, float y, float w, float h, Runnable run) { boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; } }
    private record State(List<Box> boxes, Paint paint) {}
    private final BlockPos pos; private final Screen back;
    private List<Box> boxes; private Paint paint; private NanoModel model; private final NanoModel.Look look = new NanoModel.Look(); private boolean dirty = true; private long built;
    private final ArrayDeque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private static boolean advanced, mirror = true; private boolean flying, fighting, projects; private int group, variant = -1, selected = -1, tool; private final List<Zone> zones = new ArrayList<>(); private Component tip, note; private long noteAt;
    private float yaw = 25, pitch = -8, zoom = 1, panX, panY;
    /** 0 nada, 1 girar a vista, 2 mover a vista, 3 alca, 4 quadro de cor, 5 matiz, 6 a 8 escala do conjunto. */
    private int drag, axis, sign; private double grabX, grabY, moved; private Box from; private Box twinFrom; private int twin = -1; private boolean saved;
    /** Cor em edicao: 0 a 3 paleta (2 nao muda), 4 a propria do bloco. */
    private int channel; private float[] hsv = {0, 0, 1}; private List<Box> base = List.of(); private final float[] scale = {1, 1, 1}; private EditBox name; private int scroll; private String doomed; private final Map<Integer, NanoModel> tiles = new HashMap<>(); private int tileKey;

    public NanoEditor(BlockPos pos, Screen back, ItemStack face) { super(Component.translatable("nano.exoarmors.title")); this.pos = pos; this.back = back; Paint p = Paint.of(face); boxes = new ArrayList<>(NanoModel.design(p.design()).boxes()); paint = new Paint(p.primary(), p.secondary(), p.light()); group(0); }
    private static Component t(String k, Object... a) { return Component.translatable("nano.exoarmors." + k, a); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { if (projects) { projects = false; name.visible = false; return; } minecraft.setScreen(back); }
    @Override public void removed() { if (model != null) model.free(); model = null; tiles.values().forEach(NanoModel::free); tiles.clear(); dirty = true; }
    @Override public void tick() { if (!(minecraft.level.getBlockEntity(pos) instanceof dev.exoarmors.block.DockBlockEntity) || minecraft.player.distanceToSqr(pos.getCenter()) > 100) minecraft.setScreen(null); }
    @Override protected void init() { name = new EditBox(font, width / 2 - 90, 0, 118, 16, t("project.name")); name.setMaxLength(32); name.setHint(t("project.name").copy().withColor(0x7A8A96)); name.visible = projects; addWidget(name); readHsv(); }

    // ------------------------------------------------------------------ alteracoes
    private void keep() { undo.push(new State(List.copyOf(boxes), paint)); while (undo.size() > 80) undo.removeLast(); redo.clear(); }
    private void swap(ArrayDeque<State> a, ArrayDeque<State> b) { if (a.isEmpty()) return; b.push(new State(List.copyOf(boxes), paint)); State s = a.pop(); boxes = new ArrayList<>(s.boxes); paint = s.paint; selected = -1; group(group); dirty = true; readHsv(); }
    private void set(int i, Box b) { boxes.set(i, b.clean()); dirty = true; }
    private int twinOf(int i) { if (!mirror || i < 0) return -1; for (int k = 0; k < boxes.size(); k++) if (k != i && boxes.get(i).twin(boxes.get(k))) return k; return -1; }
    /** Muda o bloco escolhido e, com o espelho ligado, o par do outro lado. */
    private void edit(java.util.function.UnaryOperator<Box> f) { if (selected < 0) return; keep(); int k = twinOf(selected); Box b = f.apply(boxes.get(selected)); set(selected, b); if (k >= 0) set(k, boxes.get(selected).mirror()); }
    private void add(Box b) { if (boxes.size() + (mirror ? 2 : 1) > NanoDesign.LIMIT) { say(t("full")); return; } keep(); b = b.clean(); boxes.add(b); selected = boxes.size() - 1; Box m = b.mirror(); if (mirror && !(m.region() == b.region() && Math.abs(m.x() - b.x()) < .05)) boxes.add(m); dirty = true; readHsv(); }
    private void delete() { if (selected < 0) return; keep(); int k = twinOf(selected); if (k > selected) { boxes.remove(k); boxes.remove(selected); } else { boxes.remove(selected); if (k >= 0) boxes.remove(k); } selected = -1; dirty = true; }
    private static final int[] HOME = {NanoDesign.HEAD, NanoDesign.CHEST, NanoDesign.CHEST, NanoDesign.R_ARM, NanoDesign.R_ARM, NanoDesign.WAIST, NanoDesign.R_THIGH, NanoDesign.R_BOOT};
    private static final float[][] SPOT = {{-1, -10, -1}, {-3, 2, -4.5f}, {-3, 2, 3}, {-5, -4, -1}, {-5, 5, -1}, {-3, 11, -4}, {-1.5f, 2, -4}, {-1.5f, 8, -4}};
    private void create() { Box s = selected >= 0 ? boxes.get(selected) : null; int g = s == null ? group : s.group(); float[] p = SPOT[g]; add(new Box(s == null ? HOME[g] : s.region(), g, NanoDesign.PANEL, 0, 0, p[0], p[1], p[2], 2, 2, 2, 0, 0, 0)); }
    private void group(int g) { group = g; base = boxes.stream().filter(b -> b.group() == g).toList(); Arrays.fill(scale, 1); variant = -1; var l = NanoPresets.GROUPS.get(g); for (int i = 0; i < l.size(); i++) if (new HashSet<>(l.get(i).boxes()).equals(new HashSet<>(base))) variant = i; }
    private void variant(int i) { keep(); boxes.removeIf(b -> b.group() == group); boxes.addAll(NanoPresets.GROUPS.get(group).get(i).boxes()); selected = -1; group(group); dirty = true; }
    /** Estica o conjunto em volta do centro dele em cada parte do corpo. */
    private void rescale() {
        boxes.removeIf(b -> b.group() == group); selected = -1; Map<Integer, float[]> mid = new HashMap<>();
        for (Box b : base) { float[] m = mid.computeIfAbsent(b.region(), k -> new float[]{99, 99, 99, -99, -99, -99}); m[0] = Math.min(m[0], b.x()); m[1] = Math.min(m[1], b.y()); m[2] = Math.min(m[2], b.z()); m[3] = Math.max(m[3], b.x() + b.w()); m[4] = Math.max(m[4], b.y() + b.h()); m[5] = Math.max(m[5], b.z() + b.d()); }
        for (Box b : base) { float[] m = mid.get(b.region()); float x = (m[0] + m[3]) / 2, y = (m[1] + m[4]) / 2, z = (m[2] + m[5]) / 2; boxes.add(b.at(x + (b.x() - x) * scale[0], y + (b.y() - y) * scale[1], z + (b.z() - z) * scale[2]).size(b.w() * scale[0], b.h() * scale[1], b.d() * scale[2]).clean()); } dirty = true;
    }
    private void say(Component c) { note = c; noteAt = net.minecraft.Util.getMillis(); }
    private void apply() { boolean plain = new HashSet<>(boxes).equals(new HashSet<>(NanoPresets.DEFAULT.boxes())); PacketDistributor.sendToServer(new Net.Sculpt(paint, new NanoDesign(plain ? List.of() : boxes))); minecraft.setScreen(null); minecraft.player.closeContainer(); }

    // ------------------------------------------------------------------ cor
    private int current() { return channel == 0 ? paint.primary() : channel == 1 ? paint.secondary() : channel == 3 ? paint.light() : channel == 4 && selected >= 0 && boxes.get(selected).color() >= NanoDesign.OWN ? boxes.get(selected).color() & 0xFFFFFF : 0x20232A; }
    private void readHsv() { int c = current(); hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null); }
    private void color(int c) { if (channel == 0) paint = new Paint(c, paint.secondary(), paint.light()); else if (channel == 1) paint = new Paint(paint.primary(), c, paint.light()); else if (channel == 3) paint = new Paint(paint.primary(), paint.secondary(), c); else if (channel == 4 && selected >= 0) { int k = twinOf(selected); Box b = boxes.get(selected); set(selected, b.look(b.material(), b.when(), c | NanoDesign.OWN)); if (k >= 0) set(k, boxes.get(selected).mirror()); } else return; dirty = true; }
    private void channel(int i) { channel = i; if (advanced && selected >= 0) edit(b -> b.look(b.material(), b.when(), i == 4 ? NanoDesign.OWN | (b.color() >= NanoDesign.OWN ? b.color() & 0xFFFFFF : 0xFFFFFF) : i)); readHsv(); }

    // ------------------------------------------------------------------ vista 3D
    private int cx() { return LEFT + (width - LEFT - RIGHT) / 2; } private int cy() { return (height - BAR) / 2 + 6; }
    private float size() { return Math.min((height - BAR) * .42f, (width - LEFT - RIGHT) * .42f) * zoom; }
    private Matrix4f view(int region) { float s = size(); float[] p = NanoModel.pivot(region); return new Matrix4f().translate(cx() + panX, cy() + panY, 300).scale(s, s, -s).rotateX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD).translate(p[0] / 16, p[1] / 16 - .5f, p[2] / 16); }
    private static Vector3f project(Matrix4f m, float x, float y, float z) { return m.transformPosition(x / 16, y / 16, z / 16, new Vector3f()); }
    private boolean shown(Box b) { return b.when() == NanoDesign.ALWAYS || b.when() == NanoDesign.FLYING && flying || b.when() == NanoDesign.FIGHTING && fighting; }
    private int pick(double mx, double my) {
        int best = -1; float top = -1e9f;
        for (int i = 0; i < boxes.size(); i++) { Box b = boxes.get(i); if (!shown(b)) continue; Matrix4f m = view(b.region()); Vector3f[] c = NanoModel.corners(b), p = new Vector3f[8]; for (int k = 0; k < 8; k++) p[k] = project(m, c[k].x, c[k].y, c[k].z);
            for (int[] f : NanoModel.FACES) for (int k = 1; k < 3; k++) { Vector3f a = p[f[0]], q = p[f[k]], r = p[f[k + 1]]; float det = (q.y - r.y) * (a.x - r.x) + (r.x - q.x) * (a.y - r.y); if (Math.abs(det) < 1e-4) continue; float u = (float) ((q.y - r.y) * (mx - r.x) + (r.x - q.x) * (my - r.y)) / det, v = (float) ((r.y - a.y) * (mx - r.x) + (a.x - r.x) * (my - r.y)) / det; if (u < 0 || v < 0 || u + v > 1) continue; float z = u * a.z + v * q.z + (1 - u - v) * r.z; if (z > top) { top = z; best = i; } } }
        return best;
    }
    private static Quaternionf turn(Box b) { return new Quaternionf().rotationZYX(b.rz() * Mth.DEG_TO_RAD, b.ry() * Mth.DEG_TO_RAD, b.rx() * Mth.DEG_TO_RAD); }
    /** Ponta da alca na tela. Mover e girar usam os eixos do corpo; esticar, os do bloco. */
    private Vector3f handle(Box b, int ax, int sg) {
        Vector3f d = new Vector3f(ax == 0 ? sg : 0, ax == 1 ? sg : 0, ax == 2 ? sg : 0); float half = tool == 1 ? (ax == 0 ? b.w() : ax == 1 ? b.h() : b.d()) / 2 + .8f : Math.max(b.w(), Math.max(b.h(), b.d())) / 2 + 2.2f / Math.max(.7f, zoom); if (tool == 1) turn(b).transform(d);
        return project(view(b.region()), b.x() + b.w() / 2 + d.x * half, b.y() + b.h() / 2 + d.y * half, b.z() + b.d() / 2 + d.z * half);
    }
    private void line(GuiGraphics g, float x0, float y0, float x1, float y1, float w, int c) { float dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy); if (l < .01f) return; float nx = -dy / l * w / 2, ny = dx / l * w / 2; var v = g.bufferSource().getBuffer(RenderType.guiOverlay()); var m = g.pose().last().pose(); v.addVertex(m, x0 - nx, y0 - ny, 0).setColor(c); v.addVertex(m, x0 + nx, y0 + ny, 0).setColor(c); v.addVertex(m, x1 + nx, y1 + ny, 0).setColor(c); v.addVertex(m, x1 - nx, y1 - ny, 0).setColor(c); }
    private void outline(GuiGraphics g, Box b, int c, float w) { Matrix4f m = view(b.region()); Vector3f[] k = NanoModel.corners(b), p = new Vector3f[8]; for (int i = 0; i < 8; i++) p[i] = project(m, k[i].x, k[i].y, k[i].z); for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) if ((i & bit) == 0) line(g, p[i].x, p[i].y, p[i | bit].x, p[i | bit].y, w, c); }

    private void body(GuiGraphics g) {
        long now = net.minecraft.Util.getMillis(); if (dirty && (model == null || now - built > (drag > 2 ? 45 : 0))) { NanoModel old = model; model = new NanoModel(new NanoDesign(boxes), paint, old); if (old != null) old.free(); dirty = false; built = now; }
        look.fly = Mth.lerp(.2f, look.fly, flying ? 1 : 0); look.fight = Mth.lerp(.2f, look.fight, fighting ? 1 : 0); g.flush(); Lighting.setupForEntityInInventory(); PoseStack ps = g.pose();
        for (int r = 0; r < NanoDesign.REGIONS; r++) { float s = size(); float[] p = NanoModel.pivot(r); ps.pushPose(); ps.translate(cx() + panX, cy() + panY, 300); ps.scale(s, s, -s); ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(pitch)); ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw)); ps.translate(p[0] / 16, p[1] / 16 - .5f, p[2] / 16); model.draw(ps, g.bufferSource(), r, LightTexture.FULL_BRIGHT, 1, look); ps.popPose(); }
        g.flush(); Lighting.setupFor3DItems();
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        zones.clear(); tip = null; g.fill(0, 0, width, height, 0xFF070B10); int x1 = width - RIGHT, y1 = height - BAR; g.fillGradient(LEFT, 0, x1, y1, 0xFF0A1118, 0xFF0E1A20);
        for (int i = 0; i < 7; i++) { float r = size() * (.28f + i * .13f), y = cy() + panY + size() * .98f; g.fill((int) (cx() + panX - r), (int) (y + i * 2.4f), (int) (cx() + panX + r), (int) (y + i * 2.4f) + 1, (0x50 - i * 10) << 24 | MINT); }
        g.enableScissor(LEFT, 0, x1, y1); body(g);
        g.pose().pushPose(); g.pose().translate(0, 0, 700); if (advanced) { int h = drag == 0 && !projects && mx > LEFT && mx < x1 && my < y1 ? pick(mx, my) : -1; if (h >= 0 && h != selected) outline(g, boxes.get(h), 0x90FFFFFF, .8f); if (selected >= 0) { Box b = boxes.get(selected); int k = twinOf(selected); if (k >= 0) outline(g, boxes.get(k), 0x8046FFC8, .8f); outline(g, b, 0xFF46FFC8, 1.4f); gizmo(g, b, mx, my); } }
        g.flush(); g.disableScissor(); g.fill(0, 0, LEFT, y1, 0xF00B1118); g.fill(x1, 0, width, y1, 0xF00B1118); g.fill(0, y1, width, height, 0xF50D141C); g.fill(LEFT - 1, 0, LEFT, y1, 0xFF1E4A40); g.fill(x1, 0, x1 + 1, y1, 0xFF1E4A40); g.fill(0, y1, width, y1 + 1, 0xFF1E4A40);
        for (int i = 0; i < 2; i++) { boolean on = advanced == (i == 1); int k = i; button(g, 4 + i * 49, 4, 47, 14, t(i == 0 ? "simple" : "advanced"), on, mx, my, () -> { advanced = k == 1; selected = -1; channel = Math.min(channel, 3); group(group); }); }
        if (advanced) blocks(g, mx, my); else sets(g, mx, my); colors(g, x1 + 6, mx, my); bar(g, y1, mx, my); if (projects) library(g, mx, my);
        if (note != null && net.minecraft.Util.getMillis() - noteAt < 2600) { int w = font.width(note) + 14; g.fill(cx() - w / 2, 8, cx() + w / 2, 22, 0xE0102820); g.renderOutline(cx() - w / 2, 8, w, 14, 0xFF46FFC8); g.drawCenteredString(font, note, cx(), 11, 0xFFFFFF); }
        { Component c = t(advanced ? "help.advanced" : "help.simple"); float k = Math.min(1, (width - LEFT - RIGHT - 8f) / font.width(c)); g.pose().pushPose(); g.pose().translate(cx(), y1 - 11, 0); g.pose().scale(k, k, 1); g.drawCenteredString(font, c, 0, 0, 0x5A7A80); g.pose().popPose(); } g.pose().popPose();
    }
    private void gizmo(GuiGraphics g, Box b, int mx, int my) {
        Vector3f c = project(view(b.region()), b.x() + b.w() / 2, b.y() + b.h() / 2, b.z() + b.d() / 2);
        for (int a = 0; a < 3; a++) for (int s = 1; s >= (tool == 1 ? -1 : 1); s -= 2) { Vector3f h = handle(b, a, s); boolean hot = drag == 3 ? axis == a && sign == s : Math.hypot(mx - h.x, my - h.y) < 6; int col = 0xFF000000 | (hot ? 0xFFFFFF : AXIS[a]); if (tool != 1) line(g, c.x, c.y, h.x, h.y, hot ? 2 : 1.3f, col); float r = hot ? 3.6f : 2.6f; if (tool == 2) { for (int i = 0; i < 8; i++) { double q = i * Math.PI / 4, q1 = q + Math.PI / 4; line(g, h.x + (float) Math.cos(q) * r * 1.4f, h.y + (float) Math.sin(q) * r * 1.4f, h.x + (float) Math.cos(q1) * r * 1.4f, h.y + (float) Math.sin(q1) * r * 1.4f, 1.5f, col); } } else line(g, h.x - r, h.y, h.x + r, h.y, r * 2, col); }
    }

    // ------------------------------------------------------------------ painel da esquerda
    private void sets(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < NanoDesign.GROUPS; i++) { int k = i; button(g, 4 + i % 2 * 49, 24 + i / 2 * 15, 47, 13, t("group." + i), group == i, mx, my, () -> group(k)); }
        int y = 90, key = paint.hashCode(); if (key != tileKey) { tiles.values().forEach(NanoModel::free); tiles.clear(); tileKey = key; } var l = NanoPresets.GROUPS.get(group); int cell = Math.min(47, (height - BAR - y - 50) / 3);
        for (int i = 0; i < l.size(); i++) {
            int k = i, x = 4 + i % 2 * 49, yy = y + i / 2 * (cell + 2); boolean h = in(mx, my, x, yy, 47, cell); g.fill(x, yy, x + 47, yy + cell, variant == i ? 0xFF143A30 : h ? 0xFF16232C : 0xFF0E161E); g.renderOutline(x, yy, 47, cell, variant == i ? 0xFF46FFC8 : h ? 0xFF3A6A60 : 0xFF1C2A34); var v = l.get(i); if (h) tip = t("variant." + v.id());
            if (v.boxes().isEmpty()) g.drawCenteredString(font, "-", x + 23, yy + cell / 2 - 4, 0x55606C); else { NanoModel m = tiles.computeIfAbsent(group * 16 + i, q -> new NanoModel(new NanoDesign(v.boxes()), paint, null)); mini(g, m, v.boxes(), x + 23.5f, yy + cell / 2f, cell * .8f); }
            zones.add(new Zone(x, yy, 47, cell, () -> variant(k)));
        }
        int sy = height - BAR - 44; String[] n = {"width", "height", "depth"}; for (int i = 0; i < 3; i++) { int yy = sy + i * 14; Ui.left(g, font, t("scale." + n[i]).getString(), 5, yy, 40, 0x8AA0AA); g.fill(48, yy + 3, 98, yy + 5, 0xFF1C2A34); int kx = 48 + Math.round((scale[i] - .7f) / .6f * 50); g.fill(kx - 2, yy, kx + 2, yy + 8, drag == 6 + i || in(mx, my, 46, yy - 1, 54, 11) ? 0xFFFFFFFF : 0xFF46FFC8); }
    }
    private void mini(GuiGraphics g, NanoModel m, List<Box> l, float x, float y, float size) {
        float[] b = {99, 99, 99, -99, -99, -99}; for (Box q : l) { float[] p = NanoModel.pivot(q.region()); b[0] = Math.min(b[0], q.x() + p[0]); b[1] = Math.min(b[1], q.y() + p[1]); b[2] = Math.min(b[2], q.z() + p[2]); b[3] = Math.max(b[3], q.x() + q.w() + p[0]); b[4] = Math.max(b[4], q.y() + q.h() + p[1]); b[5] = Math.max(b[5], q.z() + q.d() + p[2]); }
        float s = size / Math.max(b[4] - b[1], Math.max(b[3] - b[0], b[5] - b[2]) * 1.15f) * 16, turn = group == NanoDesign.BACK ? 205 : 25; NanoModel.Look k = new NanoModel.Look(); k.fly = k.fight = 1; g.flush(); Lighting.setupForEntityInInventory(); PoseStack ps = g.pose();
        for (int r = 0; r < NanoDesign.REGIONS; r++) { float[] p = NanoModel.pivot(r); ps.pushPose(); ps.translate(x, y, 120); ps.scale(s, s, -s); ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-8)); ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(turn)); ps.translate((p[0] - (b[0] + b[3]) / 2) / 16, (p[1] - (b[1] + b[4]) / 2) / 16, (p[2] - (b[2] + b[5]) / 2) / 16); m.draw(ps, g.bufferSource(), r, LightTexture.FULL_BRIGHT, 1, k); ps.popPose(); }
        g.flush(); Lighting.setupFor3DItems();
    }
    private void blocks(GuiGraphics g, int mx, int my) {
        String[] n = {"move", "stretch", "rotate"}; for (int i = 0; i < 3; i++) { int k = i; button(g, 4 + i * 33, 24, 31, 14, t("tool." + n[i]), tool == i, mx, my, () -> tool = k); if (in(mx, my, 4 + i * 33, 24, 31, 14)) tip = t("tool." + n[i] + ".tip"); }
        button(g, 4, 41, 47, 13, t("new"), false, mx, my, this::create); button(g, 53, 41, 47, 13, t("copy"), false, mx, my, () -> { if (selected >= 0) { Box b = boxes.get(selected); add(b.at(b.x(), b.y() - 1, b.z())); } }); button(g, 4, 56, 47, 13, t("delete"), false, mx, my, this::delete); button(g, 53, 56, 47, 13, t("mirror"), mirror, mx, my, () -> mirror = !mirror); if (in(mx, my, 53, 56, 47, 13)) tip = t("mirror.tip");
        if (selected < 0) { var l = font.split(t("none"), LEFT - 12); for (int i = 0; i < l.size(); i++) g.drawString(font, l.get(i), 6, 78 + i * 10, 0x6A8088, false); g.drawString(font, t("count", boxes.size(), NanoDesign.LIMIT), 6, height - BAR - 14, 0x55707A, false); return; }
        Box b = boxes.get(selected); float[] v = {b.x(), b.y(), b.z(), b.w(), b.h(), b.d(), b.rx(), b.ry(), b.rz()}; String[] head = {"pos", "dim", "rot"}; int y = 74;
        for (int r = 0; r < 3; r++) { g.drawString(font, t("field." + head[r]), 5, y, 0x8AA0AA, false); for (int c = 0; c < 3; c++) { int k = r * 3 + c, x = 4 + c * 33; boolean h = in(mx, my, x, y + 10, 31, 12); g.fill(x, y + 10, x + 31, y + 22, h ? 0xFF1A2A32 : 0xFF0E161E); g.fill(x, y + 10, x + 1, y + 22, 0xFF000000 | AXIS[c]); String s = String.format(Locale.ROOT, r == 2 ? "%.0f" : "%.2f", v[k]); g.drawCenteredString(font, s, x + 16, y + 12, h ? 0xFFFFFF : 0xCFE0E4); if (h) tip = t("field.tip"); zones.add(new Zone(x, y + 10, 31, 12, () -> bump(k, hasShiftDown() ? -1 : 1))); } y += 25; }
        g.drawString(font, t("when"), 5, y, 0x8AA0AA, false); for (int i = 0; i < 3; i++) { int k = i; button(g, 4 + i * 33, y + 10, 31, 12, t("when." + i), b.when() == i, mx, my, () -> { edit(q -> q.look(q.material(), k, q.color())); if (k == 1) flying = true; if (k == 2) fighting = true; }); } y += 25;
        g.drawString(font, t("material"), 5, y, 0x8AA0AA, false); for (int i = 0; i < NanoDesign.MATERIALS; i++) { int k = i, x = 4 + i % 4 * 24, yy = y + 10 + i / 4 * 13; boolean h = in(mx, my, x, yy, 23, 12); g.fill(x, yy, x + 23, yy + 12, b.material() == i ? 0xFF1E5A4A : h ? 0xFF1A2A32 : 0xFF0E161E); g.renderOutline(x, yy, 23, 12, b.material() == i ? 0xFF46FFC8 : 0xFF1C2A34); swatch(g, i, x + 2, yy + 2); if (h) tip = t("material." + i); zones.add(new Zone(x, yy, 23, 12, () -> edit(q -> q.look(k, q.when(), q.color())))); }
    }
    /** Amostra do acabamento em 19x8. */
    private void swatch(GuiGraphics g, int m, int x, int y) {
        int c = 0xFF7A8894, d = 0xFF2A343C, l = 0xFF000000 | paint.light(); g.fill(x, y, x + 19, y + 8, m == NanoDesign.LIGHT ? l : m == NanoDesign.GLASS ? 0xFF122028 : m == NanoDesign.FIBER ? d : c);
        switch (m) { case NanoDesign.PANEL -> { g.fill(x, y + 5, x + 19, y + 6, d); g.fill(x + 1, y + 1, x + 2, y + 2, d); g.fill(x + 17, y + 1, x + 18, y + 2, d); } case NanoDesign.HEX -> { for (int i = 0; i < 4; i++) { g.fill(x + i * 5 + 1, y + 1, x + i * 5 + 2, y + 4, d); g.fill(x + i * 5 + 3, y + 4, x + i * 5 + 4, y + 7, d); } } case NanoDesign.VENTS -> { for (int i = 1; i < 8; i += 3) g.fill(x + 2, y + i, x + 17, y + i + 1, 0xFF0A0E12); } case NanoDesign.FIBER -> { for (int i = 0; i < 18; i += 2) g.fill(x + i, y + i % 8, x + i + 2, y + i % 8 + 1, 0xFF46525C); } case NanoDesign.GLASS -> g.fill(x, y + 6, x + 19, y + 7, l); case NanoDesign.CIRCUIT -> { g.fill(x + 1, y + 2, x + 12, y + 3, l); g.fill(x + 12, y + 2, x + 13, y + 6, l); g.fill(x + 12, y + 5, x + 18, y + 6, l); } default -> {} }
    }
    /** Um passo no campo: 0,25 de unidade ou 5 graus. */
    private void bump(int k, float d) { float s = d * (hasControlDown() ? .2f : 1), a = s * .25f, r = s * 5; edit(b -> switch (k) { case 0 -> b.at(b.x() + a, b.y(), b.z()); case 1 -> b.at(b.x(), b.y() + a, b.z()); case 2 -> b.at(b.x(), b.y(), b.z() + a); case 3 -> grow(b, 0, 0, a * 2); case 4 -> grow(b, 1, 0, a * 2); case 5 -> grow(b, 2, 0, a * 2); case 6 -> b.turn(b.rx() + r, b.ry(), b.rz()); case 7 -> b.turn(b.rx(), b.ry() + r, b.rz()); default -> b.turn(b.rx(), b.ry(), b.rz() + r); }); }
    /** Aumenta a medida de um eixo; side 0 cresce dos dois lados, 1 ou -1 deixa a face oposta parada. */
    private static Box grow(Box b, int ax, int side, float by) {
        float w = b.w(), h = b.h(), d = b.d(), old = ax == 0 ? w : ax == 1 ? h : d, now = Mth.clamp(old + by, .1f, 24), k = (now - old) / 2 * side; Vector3f c = turn(b).transform(new Vector3f(ax == 0 ? k : 0, ax == 1 ? k : 0, ax == 2 ? k : 0)).add(b.x() + w / 2, b.y() + h / 2, b.z() + d / 2);
        if (ax == 0) w = now; else if (ax == 1) h = now; else d = now; return b.size(w, h, d).at(c.x - w / 2, c.y - h / 2, c.z - d / 2);
    }

    // ------------------------------------------------------------------ cores e barra
    private void colors(GuiGraphics g, int x, int mx, int my) {
        g.drawString(font, t("colors"), x, 7, MINT, false); int[] c = {paint.primary(), paint.secondary(), 0x20232A, paint.light(), selected >= 0 && boxes.get(selected).color() >= NanoDesign.OWN ? boxes.get(selected).color() & 0xFFFFFF : 0xFFFFFF}; Box b = selected < 0 ? null : boxes.get(selected);
        for (int i = 0; i < 5; i++) { if (i == 2 && !advanced || i == 4 && (!advanced || b == null)) continue; int k = i, bx = x + (i > 1 && !advanced ? i - 1 : i) * 22; boolean on = channel == i, used = b != null && (b.color() == i || i == 4 && b.color() >= NanoDesign.OWN); g.fill(bx, 19, bx + 20, 33, 0xFF000000 | c[i]); g.renderOutline(bx, 19, 20, 14, on ? 0xFFFFFFFF : 0xFF2A3A44); if (used) g.fill(bx, 35, bx + 20, 36, 0xFF46FFC8); if (in(mx, my, bx, 19, 20, 14)) tip = t("color." + i); zones.add(new Zone(bx, 19, 20, 14, () -> channel(k))); }
        boolean can = channel != 2 && (channel != 4 || b != null); int py = 42; if (can) {
            for (int i = 0; i < 90; i += 2) for (int j = 0; j < 60; j += 2) g.fill(x + i, py + j, x + i + 2, py + j + 2, 0xFF000000 | Mth.hsvToRgb(hsv[0] % 1, i / 88f, 1 - j / 58f)); g.renderOutline(x - 1, py - 1, 92, 62, 0xFF2A3A44); int qx = x + Math.round(hsv[1] * 89), qy = py + Math.round((1 - hsv[2]) * 59); g.renderOutline(qx - 2, qy - 2, 5, 5, 0xFFFFFFFF); g.renderOutline(qx - 3, qy - 3, 7, 7, 0xFF000000);
            for (int j = 0; j < 60; j++) g.fill(x + 97, py + j, x + 108, py + j + 1, 0xFF000000 | Mth.hsvToRgb(j / 60f, 1, 1)); int hy = py + Math.round(hsv[0] * 59); g.fill(x + 95, hy, x + 110, hy + 1, 0xFFFFFFFF); g.drawString(font, String.format("#%06X", current()), x, py + 65, 0x8AA0AA, false);
        } else g.drawString(font, t("color.fixed"), x, py + 4, 0x6A8088, false);
        int[] sw = {0xF2F4F6, 0x9AA2AC, 0x3A3E48, 0x15171C, 0x262E42, 0x264280, 0x2E6F9E, 0x2F5D50, 0x5C6B3A, 0xC9A24A, 0xB5562E, 0x9E1B22, 0x8C3A66, 0x5A3E8C, 0x3CFFB4, 0x54E8FF, 0xFFC23C, 0xFF6B4A, 0xFF4FA3, 0xB862FF};
        for (int i = 0; i < sw.length; i++) { int bx = x + i % 10 * 11, by = py + 78 + i / 10 * 11, q = sw[i]; g.fill(bx, by, bx + 10, by + 10, 0xFF000000 | q); if (in(mx, my, bx, by, 10, 10)) g.renderOutline(bx, by, 10, 10, 0xFFFFFFFF); if (can) zones.add(new Zone(bx, by, 10, 10, () -> { keep(); color(q); readHsv(); })); }
        int y = py + 106; g.drawString(font, t("preview"), x, y, 0x8AA0AA, false); button(g, x, y + 10, 53, 13, t("preview.fly"), flying, mx, my, () -> flying = !flying); button(g, x + 57, y + 10, 53, 13, t("preview.fight"), fighting, mx, my, () -> fighting = !fighting);
        boolean ok = minecraft.level.getBlockEntity(pos) instanceof dev.exoarmors.block.DockBlockEntity d && d.mode == 0 && !d.crate; boolean h = in(mx, my, x, height - BAR - 22, 110, 17); g.fill(x, height - BAR - 22, x + 110, height - BAR - 5, ok ? h ? 0xFF2A8A6E : 0xFF1C6450 : 0xFF161E26); g.renderOutline(x, height - BAR - 22, 110, 17, ok ? 0xFF46FFC8 : 0xFF2A3440); Ui.center(g, font, t("apply"), x + 55, height - BAR - 17, 104, ok ? 0xFFFFFF : 0x55606C, true); if (ok) zones.add(new Zone(x, height - BAR - 22, 110, 17, this::apply));
    }
    private void bar(GuiGraphics g, int y, int mx, int my) {
        int x = 4; Object[][] b = {{"undo", (Runnable) () -> swap(undo, redo)}, {"redo", (Runnable) () -> swap(redo, undo)}, {"project", (Runnable) () -> { projects = !projects; name.visible = projects; doomed = null; }}, {"code.copy", (Runnable) () -> { minecraft.keyboardHandler.setClipboard(new NanoDesign(boxes).share(paint)); say(t("code.copied")); }}, {"code.paste", (Runnable) this::paste}, {"reset", (Runnable) () -> { keep(); boxes = new ArrayList<>(NanoPresets.DEFAULT.boxes()); paint = Paint.standard(SuitType.MK4); selected = -1; group(group); dirty = true; readHsv(); }}, {"view", (Runnable) () -> { yaw = 25; pitch = -8; zoom = 1; panX = panY = 0; }}};
        int all = 0; for (Object[] q : b) all += font.width(t((String) q[0])) + 12; float k = Math.min(1, (width - 60f) / (all + b.length * 3)); for (Object[] q : b) { Component c = t((String) q[0]); int w = (int) ((font.width(c) + 12) * k); button(g, x, y + 4, w, 14, c, q[0].equals("project") && projects, mx, my, (Runnable) q[1]); x += w + 3; }
        button(g, width - 50, y + 4, 46, 14, t("back"), false, mx, my, () -> { projects = false; minecraft.setScreen(back); });
    }
    private void paste() { NanoDesign.Shared s = NanoDesign.parse(minecraft.keyboardHandler.getClipboard()); if (s == null) { say(t("code.bad")); return; } load(s); say(t("code.pasted")); }
    private void load(NanoDesign.Shared s) { keep(); boxes = new ArrayList<>(s.design().boxes()); paint = s.paint(); selected = -1; group(group); dirty = true; readHsv(); }

    // ------------------------------------------------------------------ projetos salvos, um arquivo por projeto na pasta do jogo
    private Path folder() { return minecraft.gameDirectory.toPath().resolve("exoarmors").resolve("designs"); }
    private List<String> files() { try (var s = Files.list(folder())) { return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".txt")).map(n -> n.substring(0, n.length() - 4)).sorted(String.CASE_INSENSITIVE_ORDER).toList(); } catch (IOException e) { return List.of(); } }
    private List<String> list = List.of(); private long listed;
    private void library(GuiGraphics g, int mx, int my) {
        int w = 200, h = 150, x = (width - w) / 2, y = (height - BAR - h) / 2; if (net.minecraft.Util.getMillis() - listed > 700) { list = files(); listed = net.minecraft.Util.getMillis(); } zones.removeIf(z -> z.x < x + w && z.x + z.w > x && z.y < y + h && z.y + z.h > y);
        g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(x, y, x + w, y + h, 0xFF0B131A); g.renderOutline(x, y, w, h, 0xFF46FFC8); g.drawString(font, t("project"), x + 8, y + 7, MINT, false); name.setPosition(x + 8, y + 20); name.render(g, mx, my, 0); button(g, x + 131, y + 21, 61, 14, t("project.save"), false, mx, my, this::save); int rows = 6; scroll = Math.clamp(scroll, 0, Math.max(0, list.size() - rows));
        if (list.isEmpty()) g.drawString(font, t("project.empty"), x + 8, y + 46, 0x6A8088, false);
        for (int i = 0; i < Math.min(rows, list.size()); i++) { String n = list.get(i + scroll); int ry = y + 42 + i * 17; boolean o = in(mx, my, x + 8, ry, 128, 15); g.fill(x + 8, ry, x + 136, ry + 15, o ? 0xFF1A2A32 : 0xFF0E161E); g.drawString(font, font.plainSubstrByWidth(n, 120), x + 12, ry + 4, o ? 0xFFFFFF : 0xCFE0E4, false); zones.add(new Zone(x + 8, ry, 128, 15, () -> open(n))); boolean sure = n.equals(doomed); button(g, x + 139, ry, 53, 15, t(sure ? "project.sure" : "project.delete"), sure, mx, my, () -> { if (!sure) { doomed = n; return; } try { Files.deleteIfExists(folder().resolve(n + ".txt")); } catch (IOException e) { say(t("project.fail")); } doomed = null; listed = 0; }); }
        g.pose().popPose();
    }
    private void save() { String n = name.getValue().replaceAll("[^\\p{L}\\p{N} _-]", "").strip(); if (n.isEmpty()) { say(t("project.unnamed")); return; } try { Files.createDirectories(folder()); Files.writeString(folder().resolve(n + ".txt"), new NanoDesign(boxes).share(paint)); say(t("project.saved", n)); listed = 0; } catch (IOException e) { say(t("project.fail")); } }
    private void open(String n) { try { NanoDesign.Shared s = NanoDesign.parse(Files.readString(folder().resolve(n + ".txt"))); if (s == null) { say(t("code.bad")); return; } load(s); name.setValue(n); projects = false; name.visible = false; } catch (IOException e) { say(t("project.fail")); } }

    // ------------------------------------------------------------------ mouse e teclado
    private static boolean in(double mx, double my, float x, float y, float w, float h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private void button(GuiGraphics g, int x, int y, int w, int h, Component c, boolean on, int mx, int my, Runnable r) { boolean o = in(mx, my, x, y, w, h); g.fill(x, y, x + w, y + h, on ? 0xFF1E5A4A : o ? 0xFF1A2A32 : 0xFF111B24); g.renderOutline(x, y, w, h, on ? 0xFF46FFC8 : o ? 0xFF3A6A60 : 0xFF1C2A34); float k = Math.min(1, (w - 4f) / font.width(c)); g.pose().pushPose(); g.pose().translate(x + w / 2f, y + h / 2f - 4 * k + .5f, 0); g.pose().scale(k, k, 1); g.drawString(font, c, -font.width(c) / 2, 0, on || o ? 0xFFFFFF : 0x9FB4BC, false); g.pose().popPose(); zones.add(new Zone(x, y, w, h, r)); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); if (tip != null) { g.pose().pushPose(); g.pose().translate(0, 0, 900); g.renderTooltip(font, font.split(tip, 170), mx, my); g.pose().popPose(); } }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (projects && name.mouseClicked(mx, my, b)) { setFocused(name); name.setFocused(true); return true; } name.setFocused(false); grabX = mx; grabY = my; moved = 0; saved = false; int x = width - RIGHT + 6;
        if (!projects && in(mx, my, x, 42, 90, 60) && channel != 2) { keep(); drag = 4; paint(mx, my); return true; } if (!projects && in(mx, my, x + 95, 42, 16, 60) && channel != 2) { keep(); drag = 5; paint(mx, my); return true; }
        if (!advanced && !projects) for (int i = 0; i < 3; i++) if (in(mx, my, 46, height - BAR - 45 + i * 14, 54, 12)) { keep(); drag = 6 + i; slide(mx); return true; }
        for (Zone z : List.copyOf(zones).reversed()) if (z.in(mx, my)) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.5f)); z.run.run(); return true; }
        if (projects || mx < LEFT || mx > width - RIGHT || my > height - BAR) return true;
        if (advanced && b == 0 && selected >= 0) for (int a = 0; a < 3; a++) for (int s = 1; s >= (tool == 1 ? -1 : 1); s -= 2) { Vector3f h = handle(boxes.get(selected), a, s); if (Math.hypot(mx - h.x, my - h.y) < 6.5) { drag = 3; axis = a; sign = s; from = boxes.get(selected); twin = twinOf(selected); return true; } }
        drag = b == 2 || b == 1 && hasShiftDown() ? 2 : 1; return true;
    }
    @Override public boolean mouseReleased(double mx, double my, int b) { if (drag == 1 && b == 0 && moved < 4 && advanced) { selected = pick(mx, my); if (selected >= 0) { group = boxes.get(selected).group(); int c = boxes.get(selected).color(); channel = c >= NanoDesign.OWN ? 4 : c; readHsv(); minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.9f, .15f)); } } if (drag > 2) dirty = true; drag = 0; return super.mouseReleased(mx, my, b); }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        moved += Math.abs(dx) + Math.abs(dy);
        switch (drag) { case 1 -> { yaw += (float) dx; pitch = Mth.clamp(pitch - (float) dy * .7f, -85, 85); } case 2 -> { panX += (float) dx; panY += (float) dy; } case 3 -> pull(mx, my); case 4, 5 -> paint(mx, my); case 6, 7, 8 -> slide(mx); default -> { return super.mouseDragged(mx, my, b, dx, dy); } } return true;
    }
    private void pull(double mx, double my) {
        if (!saved) { keep(); saved = true; } Matrix4f m = view(from.region()); Vector3f u = new Vector3f(axis == 0 ? sign : 0, axis == 1 ? sign : 0, axis == 2 ? sign : 0); if (tool == 1) turn(from).transform(u); Vector3f a = project(m, 0, 0, 0), e = project(m, u.x, u.y, u.z); float ex = e.x - a.x, ey = e.y - a.y, len = ex * ex + ey * ey; double dx = mx - grabX, dy = my - grabY; float step = hasShiftDown() ? .05f : .25f; Box n;
        if (tool == 2) { float d = Math.round((dx - dy) * .8 / (hasShiftDown() ? 1 : 5)) * (hasShiftDown() ? 1 : 5); n = from.turn(from.rx() + (axis == 0 ? d : 0), from.ry() + (axis == 1 ? d : 0), from.rz() + (axis == 2 ? d : 0)); }
        else { if (len < .4f) return; float d = Math.round((dx * ex + dy * ey) / len / step) * step; n = tool == 0 ? from.at(from.x() + (axis == 0 ? d : 0), from.y() + (axis == 1 ? d : 0), from.z() + (axis == 2 ? d : 0)) : grow(from, axis, sign, d); }
        set(selected, n); if (twin >= 0) set(twin, boxes.get(selected).mirror());
    }
    private void paint(double mx, double my) { int x = width - RIGHT + 6; if (drag == 4) { hsv[1] = Mth.clamp((float) (mx - x) / 89, 0, 1); hsv[2] = 1 - Mth.clamp((float) (my - 42) / 59, 0, 1); } else hsv[0] = Mth.clamp((float) (my - 42) / 60, 0, .999f); color(Mth.hsvToRgb(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF); }
    private void slide(double mx) { scale[drag - 6] = Math.round((.7f + Mth.clamp((float) (mx - 48) / 50, 0, 1) * .6f) * 50) / 50f; rescale(); }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { if (projects) { scroll -= (int) Math.signum(v); return true; } if (advanced && selected >= 0 && mx < LEFT) { for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) if (in(mx, my, 4 + c * 33, 84 + r * 25, 31, 12)) { bump(r * 3 + c, (float) Math.signum(v)); return true; } } zoom = Mth.clamp(zoom * (float) Math.pow(1.12, v), .5f, 6); return true; }
    @Override public boolean keyPressed(int k, int s, int m) {
        if (name.isFocused() && name.visible) { if (k == 257 || k == 335) { save(); return true; } if (k != 256) return name.keyPressed(k, s, m) || true; }
        if (hasControlDown() && k == 90) { if (hasShiftDown()) swap(redo, undo); else swap(undo, redo); return true; } if (hasControlDown() && k == 89) { swap(redo, undo); return true; } if (hasControlDown() && k == 68 && selected >= 0) { Box b = boxes.get(selected); add(b.at(b.x(), b.y() - 1, b.z())); return true; }
        if (advanced && (k == 261 || k == 259)) { delete(); return true; } if (advanced && k >= 49 && k <= 51) { tool = k - 49; return true; }
        return super.keyPressed(k, s, m);
    }
    /** Para testes automaticos. */
    public void script(String what, int n) { switch (what) { case "advanced" -> { advanced = n == 1; group(group); } case "group" -> group(n); case "variant" -> variant(n); case "select" -> { selected = n; readHsv(); } case "tool" -> tool = n; case "fly" -> flying = n == 1; case "fight" -> fighting = n == 1; case "projects" -> { projects = n == 1; name.visible = projects; } case "move" -> edit(b -> b.at(b.x(), b.y() + n, b.z())); case "color" -> { channel = 0; keep(); color(n); } case "undo" -> swap(undo, redo); case "yaw" -> yaw = n; case "apply" -> apply(); case "save" -> { name.setValue("teste " + n); save(); } case "open" -> open("teste " + n); default -> throw new IllegalArgumentException(what); } }
    public float[] grip(int axis, int sign) { Vector3f h = handle(boxes.get(selected), axis, sign); return new float[]{h.x, h.y}; }
    public int blocks() { return boxes.size(); } public Box chosen() { return selected < 0 ? null : boxes.get(selected); } public String code() { return new NanoDesign(boxes).share(paint); }
}

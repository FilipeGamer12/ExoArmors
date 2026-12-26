package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.client.screen.RadialScreen;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.entity.BeeEntity;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;

/** A prancheta da Operaria. Construir: marca o inicio, estica uma linha e, com o botao direito, abre outra direcao, ate virar parede ou bloco macico. Colar mostra os blocos de verdade antes. */
public final class HiveClient {
    public static int mode = Hive.BUILD; /** Quebrar o que estiver no lugar dos blocos. */ public static boolean clear;
    private static int turns; private static Hive.Print print; static BlockPos from; private static BlockPos end; private static final EnumSet<Direction.Axis> USED = EnumSet.noneOf(Direction.Axis.class); private static boolean locked;
    private static final String[] NAMES = {"build", "replace", "copy", "cut", "paste", "undo", "stop"};
    static boolean on(LocalPlayer p) { return p != null && Hive.worn(p) && ClientEvents.selected == Net.Key.PRIMARY && !Suit.state(p).has(SuitState.DOCKED); }
    static void reset() { from = end = null; locked = false; USED.clear(); } static void clear() { reset(); print = turned = turnedOf = null; key = null; last = null; turns = 0; mode = Hive.BUILD; }
    /** Substituir, copiar e recortar marcam blocos que ja existem; construir marca o lugar vazio ao lado. */
    private static boolean solid() { return mode == Hive.REPLACE || mode == Hive.COPY || mode == Hive.CUT; }

    private static BlockPos aim(LocalPlayer p, boolean solid) {
        Vec3 a = p.getEyePosition(), look = p.getLookAngle(); int r = Hive.reach(); BlockHitResult h = p.level().clip(new ClipContext(a, a.add(look.scale(r)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p)); if (h.getType() == HitResult.Type.MISS) return null;
        return solid || p.level().getBlockState(h.getBlockPos()).canBeReplaced() ? h.getBlockPos() : h.getBlockPos().relative(h.getDirection());
    }
    /** Onde a copia vai ficar: no bloco da mira ou, apontando para longe, no ar a dez blocos. */
    private static BlockPos anchor(LocalPlayer p) { BlockPos q = aim(p, false); return q != null ? q : BlockPos.containing(p.getEyePosition().add(p.getLookAngle().scale(10))); }

    /** O outro canto. Cada direcao se abre num eixo ainda livre, o que passar mais perto do olhar. */
    static BlockPos to(LocalPlayer p) {
        if (from == null) return null; if (solid() && !locked) { BlockPos q = aim(p, true); Vec3 a = p.getEyePosition(); if (q == null) q = BlockPos.containing(a.add(p.getLookAngle().scale(Math.min(Hive.reach(), a.distanceTo(from.getCenter()))))); while (Hive.volume(from, q) > Hive.max()) { Direction.Axis big = Direction.Axis.X; int n = -1; for (Direction.Axis x : Direction.Axis.values()) { int k = Math.abs(q.get(x) - from.get(x)); if (k > n) { n = k; big = x; } } q = q.relative(big, q.get(big) > from.get(big) ? -1 : 1); } return q; }
        BlockPos base = end == null ? from : end; Vec3 a = p.getEyePosition(), d = p.getLookAngle(), o = base.getCenter(), w = o.subtract(a); long layer = Hive.volume(from, base); int room = (int) Math.min(64, Hive.max() / layer - 1); BlockPos best = base; double near = Double.MAX_VALUE;
        for (Direction.Axis x : Direction.Axis.values()) { if (USED.contains(x)) continue; Vec3 u = new Vec3(x == Direction.Axis.X ? 1 : 0, x == Direction.Axis.Y ? 1 : 0, x == Direction.Axis.Z ? 1 : 0); double b = u.dot(d), den = 1 - b * b; if (den < 1e-3) continue; double t = (b * w.dot(d) - w.dot(u)) / den, s = (w.dot(d) - b * w.dot(u)) / den; if (s < 0) continue; double far = o.add(u.scale(t)).distanceTo(a.add(d.scale(s))); if (far < near) { near = far; best = base.relative(x, (int) Math.clamp(Math.round(t), -room, room)); } }
        return best;
    }
    /** Botao direito: trava o que ja esta marcado e abre a proxima direcao; ao colar, gira a copia. */
    static void click(InputEvent.InteractionKeyMappingTriggered e) {
        LocalPlayer p = Minecraft.getInstance().player; if (!e.isUseItem() || !on(p) || p.isShiftKeyDown()) return; boolean paste = mode == Hive.PASTE && print != null; if (!paste && from == null) return; e.setSwingHand(false); e.setCanceled(true); if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (paste) { turns = turns + 1 & 3; tone(p, 1.2f); return; } BlockPos b = to(p); if (solid() && !locked) { locked = true; end = b; for (Direction.Axis x : Direction.Axis.values()) if (b.get(x) != from.get(x)) USED.add(x); if (USED.size() == 3) USED.clear(); tone(p, 1.2f); return; }
        BlockPos base = end == null ? from : end; Direction.Axis went = null; for (Direction.Axis x : Direction.Axis.values()) if (b.get(x) != base.get(x)) went = x; if (went == null || USED.size() >= 2) { tone(p, .7f); return; } USED.add(went); end = b; tone(p, 1.2f);
    }

    /** Tecla de uso: marca o inicio, depois confirma. Agachado, desiste da marcacao ou sai do modo de colar. */
    static void press(LocalPlayer p) {
        if (p.isShiftKeyDown() && (from != null || mode != Hive.BUILD)) { if (from == null) mode = Hive.BUILD; reset(); tone(p, .7f); p.displayClientMessage(Component.translatable("message.exoarmors.hive.cancel").withColor(0xB8C4D0), true); return; }
        if (mode == Hive.PASTE) { if (print == null) { note(p, "fail.nothing_copied"); return; } BlockPos q = corner(anchor(p)); send(Hive.PASTE, q, q); tone(p, 1.4f); return; }
        if ((mode == Hive.BUILD || mode == Hive.REPLACE) && !(p.getMainHandItem().getItem() instanceof BlockItem)) { note(p, "fail.need_block"); return; } if (from == null) { reset(); from = aim(p, solid()); if (from == null) note(p, "fail.too_far"); else tone(p, 1); return; }
        BlockPos b = to(p); send(mode, from, b); if (mode == Hive.COPY || mode == Hive.CUT) { Hive.Print q = Hive.read(p.level(), from, b); if (mode == Hive.CUT) q.cells().values().removeIf(BlockState::hasBlockEntity); if (!q.cells().isEmpty()) { print = q; turns = 0; mode = Hive.PASTE; } } reset(); tone(p, 1.4f);
    }
    /** A copia fica centrada na mira. */
    private static BlockPos corner(BlockPos q) { Vec3i s = turned().size(); return q.offset(-(s.getX() - 1) / 2, 0, -(s.getZ() - 1) / 2); }
    private static void send(int m, BlockPos a, BlockPos b) { PacketDistributor.sendToServer(new Net.Build(m, a, b, turns, clear)); }
    private static void note(LocalPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors." + k).withColor(0xFF6B5A), true); }
    private static void tone(LocalPlayer p, float pitch) { p.playSound(Reg.TICK.get(), .5f, pitch); }
    static void menu(Minecraft mc, LocalPlayer p, KeyMapping key) {
        int c = Hud.accent(p); List<RadialScreen.Entry> l = new ArrayList<>(); List<Runnable> go = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) { int m = i, k = m >= Hive.UNDO ? 0x9AA8B6 : c; if (m == Hive.PASTE && print == null) continue; l.add(new RadialScreen.Entry(Component.translatable("hive.exoarmors." + NAMES[m]), Component.translatable("hive.exoarmors." + NAMES[m] + ".info"), k, mode == m, NanoIcons.radial(NanoIcons.BUILD + m, k))); go.add(() -> { reset(); if (m >= Hive.UNDO) send(m, p.blockPosition(), p.blockPosition()); else { mode = m; ClientEvents.selected = Net.Key.PRIMARY; } }); }
        l.add(new RadialScreen.Entry(Component.translatable("hive.exoarmors.clear"), Component.translatable("hive.exoarmors.clear." + (clear ? "on" : "off")), 0xFF9A5C, clear, NanoIcons.radial(NanoIcons.BUILD + 7, clear ? 0xFF9A5C : 0x9AA8B6))); go.add(() -> { clear = !clear; tone(p, clear ? 1.3f : .8f); p.displayClientMessage(Component.translatable("hive.exoarmors.clear").append(": ").append(Component.translatable("hive.exoarmors.clear." + (clear ? "on" : "off"))).withColor(0xFF9A5C), true); });
        mc.setScreen(new RadialScreen(Component.translatable("ability.exoarmors.secondary.mk36"), l, key, false, i -> go.get(i).run()).neon(true));
    }

    // ------------------------------------------------------------------ previa
    /** O que vai nascer em cada lugar; valor nulo quando so ha a marcacao (copiar e recortar). */
    private static Plan plan(LocalPlayer p) {
        BlockPos a, b; if (mode == Hive.PASTE) { if (print == null) return NONE; a = b = corner(anchor(p)); } else { a = from == null ? aim(p, solid()) : from; b = from == null ? a : to(p); } if (a == null) return NONE;
        Object[] k = {mode, a, b, turns, print, clear, p.getMainHandItem().getItem(), p.level()}; long now = p.level().getGameTime(); if (Arrays.equals(k, key) && now - at < 5 && now >= at) return last; key = k; at = now; return last = work(p.level(), p, a, b); // a mira muda pouco: o trabalho pesado so se repete quando ela muda, ou a cada cinco ticks
    }
    private static Object[] key; private static long at; private static Plan last; private static final Plan NONE = new Plan(Map.of(), List.of(), List.of(), List.of(), List.of(), BlockPos.ZERO, BlockPos.ZERO);
    /** all: tudo o que a obra ocupa. show: os que aparecem de verdade; boxes: so um cubo colorido; bad: ha algo no lugar; swap: o que esta la sai. */
    private record Plan(Map<BlockPos, BlockState> all, List<BlockPos> show, List<BlockPos> boxes, List<BlockPos> bad, List<BlockPos> swap, BlockPos lo, BlockPos hi) { int size() { return all.size(); } boolean isEmpty() { return all.isEmpty(); } }
    private static Hive.Print turned, turnedOf; private static int turnedBy;
    private static Hive.Print turned() { if (turnedOf != print || turnedBy != turns) { turnedOf = print; turnedBy = turns; turned = Hive.turn(print, turns); } return turned; }
    private static Plan work(Level l, LocalPlayer p, BlockPos a, BlockPos b) {
        Map<BlockPos, BlockState> m = new LinkedHashMap<>(); if (mode == Hive.PASTE) turned().cells().forEach((k, s) -> m.put(a.offset(k), s)); else {
            BlockState s = p.getMainHandItem().getItem() instanceof BlockItem i ? i.getBlock().defaultBlockState() : null, old = l.getBlockState(a); for (BlockPos q : Hive.span(a, b)) if (mode == Hive.COPY || mode == Hive.CUT) m.put(q, null); else if (mode != Hive.REPLACE || l.getBlockState(q).is(old.getBlock())) m.put(q, s); }
        if (m.isEmpty()) return NONE; BlockPos lo = null, hi = null; boolean real = m.size() <= 700; List<BlockPos> show = new ArrayList<>(), boxes = new ArrayList<>(), bad = new ArrayList<>(), swap = new ArrayList<>();
        for (var e : m.entrySet()) { BlockPos q = e.getKey(); lo = lo == null ? q : BlockPos.min(lo, q); hi = hi == null ? q : BlockPos.max(hi, q); if (e.getValue() == null) continue; BlockState was = l.getBlockState(q); boolean full = !was.canBeReplaced() && was != e.getValue(); if (full && mode != Hive.REPLACE) { boolean can = clear && !was.hasBlockEntity() && was.getDestroySpeed(l, q) >= 0; (can ? swap : bad).add(q); if (!can) continue; }
            if (!real || e.getValue().getRenderShape() != RenderShape.MODEL) boxes.add(q); else if (!inside(l, m, q)) show.add(q); }
        return new Plan(m, show, boxes, bad, swap, lo, hi);
    }
    /** Cercado por blocos inteiros da propria obra: ninguem o veria. */
    private static boolean inside(Level l, Map<BlockPos, BlockState> m, BlockPos q) { for (Direction d : Direction.values()) { BlockState s = m.get(q.relative(d)); if (s == null || !s.isSolidRender(l, q)) return false; } return true; }
    static void render(PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, float age) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player; if (!on(p) || mc.screen != null && !(mc.screen instanceof RadialScreen)) return; Plan m = plan(p); if (m.isEmpty()) return; Level l = p.level(); float beat = .8f + .2f * Mth.sin(age * .15f); BlockPos lo = m.lo, hi = m.hi; RenderType type = RenderType.entityTranslucentCull(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS); var blocks = mc.getBlockRenderer(); VertexConsumer v;
        if (!m.show.isEmpty()) { VertexConsumer g = new Ghost(buf.getBuffer(type), .62f); for (BlockPos q : m.show) { BlockState s = m.all.get(q); int c = mc.getBlockColors().getColor(s, l, q, 0); ps.pushPose(); ps.translate(q.getX() - cam.x, q.getY() - cam.y, q.getZ() - cam.z); ps.translate(.5, .5, .5); float k = full(l, q) ? 1.006f : .996f; ps.scale(k, k, k); ps.translate(-.5, -.5, -.5); blocks.getModelRenderer().renderModel(ps.last(), g, s, blocks.getBlockModel(s), c < 0 ? 1 : (c >> 16 & 255) / 255f, c < 0 ? 1 : (c >> 8 & 255) / 255f, c < 0 ? 1 : (c & 255) / 255f, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null); ps.popPose(); } buf.endBatch(type); }
        v = Energy.to(buf); for (BlockPos q : m.boxes) cube(ps, v, cam, q, tint(l, q, m.all.get(q)), .24f * beat); for (BlockPos q : m.bad) cube(ps, v, cam, q, 0xFF3A2A, .34f * beat); for (BlockPos q : m.swap) cube(ps, v, cam, q, 0xFF9A3C, .16f * beat);
        int c = mode == Hive.CUT ? 0xFF7A5C : mode == Hive.COPY ? 0x7FD4FF : dev.exoarmors.data.Paint.light(p); ps.pushPose(); ps.translate(lo.getX() - cam.x, lo.getY() - cam.y, lo.getZ() - cam.z); frame(ps, v, hi.getX() - lo.getX() + 1, hi.getY() - lo.getY() + 1, hi.getZ() - lo.getZ() + 1, c, .9f * beat); ps.popPose();
    }
    private static boolean full(Level l, BlockPos q) { return !l.getBlockState(q).canBeReplaced(); }
    private static int tint(Level l, BlockPos q, BlockState s) { int c = s.getMapColor(l, q).col; return c == 0 ? 0xE8E8E8 : c; }
    private static void cube(PoseStack ps, VertexConsumer v, Vec3 cam, BlockPos q, int c, float a) { ps.pushPose(); ps.translate(q.getX() - cam.x, q.getY() - cam.y, q.getZ() - cam.z); Renderers.box(ps, v, -.01f, -.01f, -.01f, 1.01f, 1.01f, 1.01f, c, a); ps.popPose(); }
    private static void frame(PoseStack ps, VertexConsumer v, float x, float y, float z, int c, float a) { float t = .03f; for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) { Renderers.box(ps, v, -t, i * y - t, j * z - t, x + t, i * y + t, j * z + t, c, a); Renderers.box(ps, v, i * x - t, -t, j * z - t, i * x + t, y + t, j * z + t, c, a); Renderers.box(ps, v, i * x - t, j * y - t, -t, i * x + t, j * y + t, z + t, c, a); } }
    /** O bloco de verdade, translucido. */
    private record Ghost(VertexConsumer to, float alpha) implements VertexConsumer {
        public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; } public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(r, g, b, (int) (a * alpha)); return this; } public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; } public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; } public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }

    /** Embaixo da mira: o modo, o tamanho, se os blocos bastam e o que cada botao faz agora. */
    static void overlay(GuiGraphics g, Minecraft mc, LocalPlayer p, float a) {
        if (!on(p)) return; Plan m = plan(p); String s = Component.translatable("hive.exoarmors." + NAMES[mode]).getString(); int c = Hud.accent(p); if (from != null) { BlockPos b = to(p); s += "  " + (Math.abs(b.getX() - from.getX()) + 1) + " × " + (Math.abs(b.getY() - from.getY()) + 1) + " × " + (Math.abs(b.getZ() - from.getZ()) + 1); } if (!m.isEmpty()) s += "  (" + m.size() + ")";
        if (mode <= Hive.REPLACE && p.getMainHandItem().getItem() instanceof BlockItem && !p.isCreative()) { int have = 0; for (ItemStack i : p.getInventory().items) if (i.is(p.getMainHandItem().getItem())) have += i.getCount(); s += " / " + have; if (have < m.size()) c = 0xFFB45A; }
        String key = ClientEvents.USE.getTranslatedKeyMessage().getString(), mouse = mc.options.keyUse.getTranslatedKeyMessage().getString(); List<String> h = new ArrayList<>(); if (mode == Hive.PASTE) { h.add(tr("paste", key)); h.add(tr("turn", mouse)); } else if (from == null) h.add(tr("first", key)); else { h.add(tr("second", key)); if (USED.size() < 2 || solid() && !locked) h.add(tr("extend", mouse)); } if (from != null || mode != Hive.BUILD) h.add(tr("cancel", mc.options.keyShift.getTranslatedKeyMessage().getString(), key));
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 14; g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(.85f, .85f, 1); g.drawCenteredString(mc.font, s, 0, 0, Hud.shade(c, a)); g.pose().scale(.8f, .8f, 1); for (int i = 0; i < h.size(); i++) g.drawCenteredString(mc.font, h.get(i), 0, 13 + i * 10, Hud.shade(0xB8C4D0, a * .85f)); g.pose().popPose();
    }
    private static String tr(String k, Object... a) { return Component.translatable("hive.exoarmors.hint." + k, a).getString(); }

    // ------------------------------------------------------------------ som
    /** Motorzinho de cada abelha: sobe de tom quando ela corre e baixa quando leva um bloco. */
    static final class Hum extends AbstractTickableSoundInstance {
        private final BeeEntity b; Hum(BeeEntity b) { super(Reg.BEE_LOOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom()); this.b = b; looping = true; delay = 0; volume = .01f; x = b.getX(); y = b.getY(); z = b.getZ(); pitch = .94f + b.slot() * .05f; }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() { if (b.isRemoved()) { stop(); return; } x = b.getX(); y = b.getY(); z = b.getZ(); float go = (float) b.position().distanceTo(new Vec3(b.xo, b.yo, b.zo)); volume = Mth.approach(volume, .2f, .03f); pitch = Mth.lerp(.25f, pitch, .92f + b.slot() * .05f + Math.min(.5f, go * .42f) - (b.load().isAir() ? 0 : .08f)); }
    }
    private HiveClient() {}
}

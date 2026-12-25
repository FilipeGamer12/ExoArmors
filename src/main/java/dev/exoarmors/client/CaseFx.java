package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** A maleta da MK2.5: a cena de vestir e guardar, a pose do jogador e o desenho dela, no mundo e na mao. */
public final class CaseFx {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ExoArmors.id("case"), "main");
    private static final ResourceLocation TEX = skin(""), A = skin("_a"), B = skin("_b"), GLOW = skin("_glow"); private static ResourceLocation skin(String s) { return ExoArmors.id("textures/suit/case" + s + ".png"); }
    private static ModelPart root; private static Map<String, ModelPart> parts = Map.of();
    static void bake(EntityModelSet s) { root = s.bakeLayer(LAYER); Map<String, ModelPart> m = new HashMap<>(); for (String n : new String[]{"base", "lid", "handle", "plates", "wing_r", "wing_l"}) m.put(n, root.getChild(n)); parts = m; }
    static float ease(float v) { v = Mth.clamp(v, 0, 1); return v * v * (3 - 2 * v); }

    // ------------------------------------------------------------------ relogio
    /** Quando cada casca se forma, em fracao da cena: das maos para o peito, dali para os pes e, por ultimo, o capacete. */
    private static final Map<String, float[]> ON = Map.of("right_gauntlet", new float[]{.26f, .42f}, "left_gauntlet", new float[]{.28f, .44f}, "chest", new float[]{.53f, .62f}, "waist", new float[]{.58f, .67f}, "right_thigh", new float[]{.6f, .71f}, "left_thigh", new float[]{.62f, .73f}, "right_boot", new float[]{.65f, .77f}, "left_boot", new float[]{.67f, .79f}, "head", new float[]{.76f, .86f});
    /** As placas vem depois da malha: correm do ombro para a mao com os bracos abertos, descem pelas pernas e, por fim, baixa o visor. */
    private static final Map<String, float[]> PLATES = Map.of("right_gauntlet", new float[]{.57f, .75f}, "left_gauntlet", new float[]{.59f, .77f}, "chest", new float[]{.6f, .73f}, "waist", new float[]{.64f, .71f}, "right_thigh", new float[]{.67f, .8f}, "left_thigh", new float[]{.69f, .82f}, "right_boot", new float[]{.75f, .87f}, "left_boot", new float[]{.77f, .89f}, "head", new float[]{.82f, .96f});
    private static final Map<String, float[]> OFF = Map.of("head", new float[]{.06f, .24f}, "right_boot", new float[]{.1f, .28f}, "left_boot", new float[]{.12f, .3f}, "right_thigh", new float[]{.18f, .38f}, "left_thigh", new float[]{.2f, .4f}, "waist", new float[]{.28f, .46f}, "chest", new float[]{.36f, .6f}, "right_gauntlet", new float[]{.5f, .74f}, "left_gauntlet", new float[]{.48f, .72f});
    /** Na doca a maleta se abre no peito, e dali a armadura se espalha. */
    private static final Map<String, float[]> DOCK_ON = Map.of("chest", new float[]{.13f, .3f}, "waist", new float[]{.26f, .4f}, "right_gauntlet", new float[]{.26f, .44f}, "left_gauntlet", new float[]{.28f, .46f}, "right_thigh", new float[]{.36f, .5f}, "left_thigh", new float[]{.38f, .52f}, "right_boot", new float[]{.46f, .6f}, "left_boot", new float[]{.48f, .62f}, "head", new float[]{.6f, .76f});
    private static final Map<String, float[]> DOCK_OFF = Map.of("head", new float[]{.04f, .22f}, "right_boot", new float[]{.06f, .24f}, "left_boot", new float[]{.08f, .26f}, "right_thigh", new float[]{.18f, .36f}, "left_thigh", new float[]{.2f, .38f}, "right_gauntlet", new float[]{.22f, .44f}, "left_gauntlet", new float[]{.24f, .46f}, "waist", new float[]{.32f, .5f}, "chest", new float[]{.44f, .68f});
    /** Todas estas cascas ja envolvem o corpo? */
    static boolean shut(SuitAnim a, float t, String... s) { for (String n : s) if (part(a, n, t) < SuitAnim.SEALED) return false; return true; }
    static float progress(SuitAnim a, float pt) { return Mth.clamp((a.foldAge - 1 + pt) / CaseServer.time(a.foldMode, a.foldOff), 0, 1); }
    /** Quanto desta casca ja se formou (ou ainda resta), de 0 a 1. */
    static float part(SuitAnim a, String shell, float t) {
        float[] k = window(a, shell, false); float v = Mth.clamp((t - k[0]) / (k[1] - k[0]), 0, 1); return a.foldOff ? 1 - v : v;
    }
    private static float[] window(SuitAnim a, String shell, boolean plates) {
        boolean dock = a.foldMode == CaseServer.DOCK; Map<String, float[]> m = dock ? a.foldOff ? DOCK_OFF : DOCK_ON : a.foldOff ? OFF : ON; float[] k = m.getOrDefault(shell, m.get("chest")); float x = k[0], y = k[1];
        if (plates) if (a.foldOff) { y = Mth.lerp(.6f, x, y); x = Math.max(0, x - .05f); } else if (dock) { x = y - .03f; y = Math.min(.97f, y + .18f); } else { k = PLATES.getOrDefault(shell, k); x = k[0]; y = k[1]; }
        if (a.foldMode != CaseServer.GROUND && !dock) { float lo = a.foldOff ? .01f : .26f, hi = a.foldOff ? .74f : .96f, end = a.foldOff ? .8f : .97f; x = (x - lo) / (hi - lo) * end; y = (y - lo) / (hi - lo) * end; } return new float[]{x, y};
    }
    /** Uma placa por cima da malha. rank: a ordem dela na casca, de 0 a 1. */
    static float plate(SuitAnim a, String shell, float rank, float t) {
        float[] k = window(a, shell, true); float w = k[1] - k[0]; if (a.foldOff) return 1 - Mth.clamp((t - k[0] - w * .5f * (1 - rank)) / (w * .5f), 0, 1); return Mth.clamp((t - k[0] - w * .55f * rank) / (w * .45f), 0, 1);
    }
    private static final String[][] SLOTS = {{"head"}, {"chest", "right_gauntlet", "left_gauntlet"}, {"waist", "right_thigh", "left_thigh"}, {"right_boot", "left_boot"}};
    /** A peca inteira so conta como fechada quando a ultima casca dela fechou. */
    static float slot(SuitAnim a, int i, float t) { float m = 1; for (String s : SLOTS[i]) m = Math.min(m, Math.min(part(a, s, t), plate(a, s, 1, t))); return m; }

    // ------------------------------------------------------------------ primeira pessoa
    /** Verdadeiro enquanto o proprio corpo e desenhado para os olhos do jogador: sem cabeca, com os bracos a vista. */
    static boolean inside;
    private static SuitAnim mine(net.minecraft.world.entity.Entity e, boolean detached) { if (detached || !(e instanceof Player p) || e != Minecraft.getInstance().player || Minecraft.getInstance().getCameraEntity() != e) return null; SuitAnim a = SuitAnim.of(p); return a.foldAge >= 0 && a.foldMode != CaseServer.DOCK ? a : null; }
    /** Quanto o tronco esta dobrado sobre a maleta. */
    private static float bend(SuitAnim a, float t) { return a.foldMode != CaseServer.GROUND ? 0 : a.foldOff ? ease((t - .1f) / .22f) * (1 - ease((t - .8f) / .18f)) : ease((t - .16f) / .1f) * (1 - ease((t - .45f) / .1f)); }
    /** Os olhos vao junto com a cabeca do modelo; nulo fora da cena no chao. */
    public static Vec3 eye(net.minecraft.world.entity.Entity e, boolean detached, float pt) {
        SuitAnim a = mine(e, detached); if (a == null || a.foldMode != CaseServer.GROUND) return null; float c = bend(a, progress(a, pt)), lean = 1.28f * c, k = .9375f / 16; if (c <= 0) return null;
        return Vec3.directionFromRotation(0, a.foldYaw).scale((12 * Mth.sin(lean) * .5f + 1.4f * c) * k).add(0, (-12 * (1 - Mth.cos(lean)) - 4 * (1 - Mth.cos(.9f * c))) * k, 0);
    }
    /** O olhar segue a acao: a maleta caindo, as maos dentro dela, ela vindo ao peito e, por fim, os bracos. */
    static void gaze(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        SuitAnim a = mine(e.getCamera().getEntity(), e.getCamera().isDetached()); if (a == null || a.foldMode != CaseServer.GROUND) return; float t = progress(a, (float) e.getPartialTick()), k, to;
        if (a.foldOff) { k = ease(t / .14f) * (1 - ease((t - .84f) / .16f)); to = Mth.lerp(ease((t - .1f) / .2f), 30, 70); } else { k = ease(t / .07f) * (1 - ease((t - .8f) / .14f)); to = Mth.lerp(ease((t - .6f) / .08f), Mth.lerp(ease((t - .46f) / .09f), Mth.lerp(ease((t - .15f) / .1f), 56, 70), 50), 8); }
        e.setPitch(Mth.lerp(k, e.getPitch(), to)); e.setYaw(Mth.rotLerp(k, e.getYaw(), a.foldYaw));
    }
    /** O proprio corpo, sem a cabeca. */
    private static void self(MultiBufferSource buf, Minecraft mc, Vec3 cam, float pt) {
        if (mine(mc.player, mc.gameRenderer.getMainCamera().isDetached()) == null) return; Vec3 c = mc.player.getPosition(pt); PoseStack ps = new PoseStack(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
        var r = mc.getEntityRenderDispatcher().getRenderer(mc.player); var layers = r instanceof dev.exoarmors.mixin.LayersAccess k ? k.exoarmors$layers() : null; var all = layers == null ? null : List.copyOf(layers); if (layers != null) layers.removeIf(q -> !(q instanceof ExoSuitLayer)); // mochilas, capas e armaduras de outros mods tapariam a vista
        inside = true; try { r.render(mc.player, Mth.rotLerp(pt, mc.player.yRotO, mc.player.getYRot()), pt, ps, buf, LevelRenderer.getLightColor(mc.level, BlockPos.containing(c.x, c.y + 1, c.z))); } finally { inside = false; if (layers != null) { layers.clear(); layers.addAll(all); } }
    }
    private static Player bare; private static final ItemStack[] AWAY = new ItemStack[4];
    /** Durante o desenho, a armadura comum (do jogo ou de outro mod) sai das partes que a MK2.5 ainda cobre. So na copia do cliente, e so ate dress(). */
    static void strip(LivingEntity e, float pt) {
        dress(); if (!(e instanceof Player p)) return; SuitAnim a = SuitAnim.of(p); if (a.foldAge < 0) return; float t = progress(a, pt); boolean any = false;
        for (int i = 0; i < 4; i++) { ItemStack s = p.getItemBySlot(Suit.SLOTS[i]); AWAY[i] = null; if (s.isEmpty() || Suit.type(s) != null || !inside && a.foldOff && !left(a, i, t)) continue; AWAY[i] = s; p.getInventory().armor.set(Suit.SLOTS[i].getIndex(), ItemStack.EMPTY); any = true; }
        if (any) bare = p;
    }
    /** Algo da MK2.5 ainda esta sobre esta peca? */
    private static boolean left(SuitAnim a, int i, float t) { for (String s : SLOTS[i]) if (part(a, s, t) > 0) return true; return false; }
    static void dress() { if (bare == null) return; for (int i = 0; i < 4; i++) if (AWAY[i] != null) { if (bare.getInventory().armor.get(Suit.SLOTS[i].getIndex()).isEmpty()) bare.getInventory().armor.set(Suit.SLOTS[i].getIndex(), AWAY[i]); AWAY[i] = null; } bare = null; }
    /** A mao comum do jogo sai de cena. */
    static boolean busy() { Minecraft mc = Minecraft.getInstance(); return mc.player != null && mine(mc.player, false) != null; }
    /** O visor baixando: a vista escurece por um instante e volta com o painel ligado. */
    static void visor(net.minecraft.client.gui.GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance(); SuitAnim a = mc.player == null ? null : mine(mc.player, !mc.options.getCameraType().isFirstPerson()); if (a == null || a.foldOff) return; float t = progress(a, pt), x = Mth.clamp((t - .84f) / .12f, 0, 1); if (x <= 0 || x >= 1) return;
        int h = g.guiHeight(), w = g.guiWidth(); float shut = Mth.sin(x * Mth.PI); int y = (int) (h * .56f * ease(shut * 1.2f)); g.fill(0, 0, w, y, 0xFF08090C); g.fill(0, h - y, w, h, 0xFF08090C); int c = (a.foldPaint == null ? Paint.standard(SuitType.MK25) : a.foldPaint).light(); if (y > 2 && y < h / 2) { g.fill(0, y, w, y + 1, 0xFF000000 | c); g.fill(0, h - y - 1, w, h - y, 0xFF000000 | c); }
    }

    // ------------------------------------------------------------------ corpo
    /** No chao: abaixa, poe as maos na maleta e se ergue com a armadura subindo. Verdadeiro se a pose e toda daqui. */
    static boolean pose(SuitAnim a, HumanoidModel<?> m, float pt) {
        if (a.foldAge < 0) return false; float t = progress(a, pt);
        if (a.foldMode == CaseServer.DOCK) { // de pe, abre os bracos para a maleta trabalhar
            float k = a.foldOff ? ease(t / .14f) * (1 - ease((t - .5f) / .2f)) : ease(t / .16f) * (1 - ease((t - .62f) / .26f)); for (ModelPart q : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) q.xRot = q.yRot = q.zRot = 0;
            m.rightArm.zRot = 1.4f * k; m.leftArm.zRot = -1.4f * k; m.rightLeg.zRot = .08f * k; m.leftLeg.zRot = -.08f * k; m.hat.copyFrom(m.head); return true;
        }
        if (a.foldMode != CaseServer.GROUND) { // no ar: segura a frente, depois abre os bracos
            float u = a.foldOff ? 1 - t : t, k = Mth.clamp(u / .12f, 0, 1) * Mth.clamp((1 - u) / .18f, 0, 1), open = ease((u - .3f) / .25f); if (a.foldMode == CaseServer.RESCUE) open = 1;
            for (int s = -1; s <= 1; s += 2) { ModelPart q = s < 0 ? m.rightArm : m.leftArm; q.xRot = Mth.lerp(k, q.xRot, Mth.lerp(open, inside ? -1.3f : -1.05f, inside ? -1.45f : -.25f)); q.yRot = Mth.lerp(k, q.yRot, s * (1 - open) * .3f); q.zRot = Mth.lerp(k, q.zRot, -s * open * (inside ? .1f : 1.4f)); }
            if (open > 0) m.head.xRot = Mth.lerp(k * open * .5f, m.head.xRot, -.35f); return false;
        }
        float c = bend(a, t), wide = a.foldOff ? 0 : ease((t - .56f) / .07f) * (1 - ease((t - .78f) / .13f)), lift = a.foldOff ? 0 : ease((t - .45f) / .08f) * (1 - ease((t - .6f) / .06f)), kick = a.foldOff ? 0 : Mth.sin(Mth.clamp((t - .07f) / .1f, 0, 1) * Mth.PI); // a pisada que abre a maleta
        for (ModelPart q : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) q.xRot = q.yRot = q.zRot = 0;
        float lean = 1.28f * c, up = 12 * (1 - Mth.cos(lean)), fw = -12 * Mth.sin(lean), sy = 2 * Mth.cos(lean), sz = 2 * Mth.sin(lean); ClientEvents.leaned(m);
        m.body.xRot = lean - .1f * wide; m.body.y = up; m.body.z = fw; m.head.y = up; m.head.z = fw; m.head.xRot = .75f * c - .22f * wide + .45f * (a.foldOff ? 0 : ease(t / .05f) * (1 - ease((t - .16f) / .1f)));
        for (int s = -1; s <= 1; s += 2) { ModelPart q = s < 0 ? m.rightArm : m.leftArm; q.y = up + sy; q.z = fw + sz; q.xRot = -.12f * c - 1.0f * lift - (inside ? 1.5f : .2f) * wide; q.zRot = -s * ((inside ? .12f : 1.45f) * wide + .1f * c + .25f * kick); q.yRot = s * (.12f * lift - (inside ? .1f * wide : 0)); }
        m.rightLeg.xRot = .2f * c - .95f * kick; m.leftLeg.xRot = -.24f * c; m.rightLeg.zRot = .06f * (c + wide); m.leftLeg.zRot = -.06f * (c + wide); m.hat.copyFrom(m.head); return true;
    }

    // ------------------------------------------------------------------ a maleta no mundo
    /** Onde ela esta (direita, cima, frente do jogador), giro para ficar em pe, tamanho e o que esta aberto. */
    private record Look(float right, float up, float front, float stand, float size, float lid, float wing, float plates, float flap) {}
    private static boolean own;
    private static Look look(SuitAnim a, float t) {
        float reach = (float) CaseServer.REACH;
        if (a.foldMode != CaseServer.GROUND) {
            if (a.foldMode == CaseServer.RESCUE && !a.foldOff) { float g = ease(t / .6f); return new Look(0, Mth.lerp(g, .9f, 1.15f), Mth.lerp(g, .55f, .34f), -.8f * g, 1 - ease((t - .35f) / .25f), 1, 1, 1 - g, 1 - g); }
            float u = a.foldOff ? 1 - t : t, h = 1 - ease(u / .16f), g = ease((u - .34f) / .2f), rise = inside || own ? .3f : 0; return new Look(Mth.lerp(h, 0, .36f), Mth.lerp(g, Mth.lerp(h, .92f + rise, .62f), 1.15f + rise * .4f), Mth.lerp(g, Mth.lerp(h, .66f, .1f), .36f), Mth.lerp(h, Mth.lerp(g, .22f, -.85f), 1), 1 - ease((u - .5f) / .16f), ease((u - .1f) / .2f), ease((u - .22f) / .12f) * (1 - g), 1 - ease((u - .2f) / .34f), 1 - ease((u - .32f) / .14f));
        }
        float h, g, lid, wing, plates, size, flap;
        if (!a.foldOff) { h = 1 - Mth.clamp(t / .075f, 0, 1) * Mth.clamp(t / .075f, 0, 1); lid = ease((t - .125f) / .06f); wing = ease((t - .16f) / .06f); plates = 1 - ease((t - .27f) / .22f); g = ease((t - .455f) / .095f); size = 1 - ease((t - .55f) / .07f); flap = 1 - ease((t - .43f) / .09f); wing *= flap; }
        else { g = 1 - ease((t - .16f) / .18f); size = ease((t - .06f) / .1f); flap = ease((t - .24f) / .12f); plates = ease((t - .36f) / .38f); wing = 1 - ease((t - .74f) / .06f); lid = 1 - ease((t - .78f) / .08f); h = ease((t - .87f) / .13f); }
        return new Look(.36f * h, Mth.lerp(h, Mth.lerp(g, 0, 1.15f), .62f), Mth.lerp(h, Mth.lerp(g, reach, .36f), .06f), h > 0 ? h : -.88f * g, size, lid, wing, plates, flap);
    }
    /** Depois dos blocos: aparece tambem em primeira pessoa. */
    static void render(MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cam, float pt) {
        self(buf, mc, cam, pt);
        List<LivingEntity> all = new ArrayList<>(mc.level.players()); for (LivingEntity e : STANDS) if (e.isAlive() && e.level() == mc.level) all.add(e);
        for (LivingEntity p : all) {
            SuitAnim a = SuitAnim.of(p); if (a.foldAge < 0 || a.foldMode == CaseServer.DOCK || p.isInvisible()) continue; float t = progress(a, pt); own = mine(p, mc.gameRenderer.getMainCamera().isDetached()) != null; Look k = look(a, t); own = false; if (k.size < .03f) continue; boolean ground = a.foldMode == CaseServer.GROUND; Vec3 at = ground ? a.foldAt : p.getPosition(pt); float yaw = ground ? a.foldYaw : Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
            Vec3 f = Vec3.directionFromRotation(0, yaw), r = Vec3.directionFromRotation(0, yaw + 90), c = at.add(f.scale(k.front)).add(r.scale(k.right)).add(0, k.up, 0); int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(c.x, c.y + .3, c.z)); PoseStack ps = new PoseStack();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z); ps.mulPose(Axis.YP.rotationDegrees(-yaw)); ps.mulPose(Axis.YP.rotationDegrees(90 * k.stand * (k.right > .01f ? k.right / .36f : 0))); ps.mulPose(Axis.XP.rotation(Mth.HALF_PI * k.stand)); float s = .92f; ps.scale(-s * (.45f + .55f * k.size), -s * k.size, s * (.6f + .4f * k.size));
            Paint paint = a.foldPaint == null ? Paint.standard(SuitType.MK25) : a.foldPaint; flap = k.flap; draw(ps, buf, light, paint, 1, k.lid, k.wing, k.plates); flap = 1;
            if (k.lid > .1f) { ps.pushPose(); ps.translate(0, -.12, 0); ShieldFx.orb(ps, buf, .1f + .13f * k.lid * (.8f + .2f * Mth.sin(t * 90)), paint.light(), .55f * k.lid * k.size); ps.popPose(); }
        }
    }
    /** Na doca: a garra traz a maleta fechada, ela se abre, vira a armadura, e o braco volta vazio; ao retirar, o contrario. Devolve onde o braco segura, ou nulo. side: -1 pela frente, 1 pelas costas; x0: de que lado fica o braco. */
    static float[] dock(dev.exoarmors.block.DockBlockEntity d, PoseStack ps, MultiBufferSource buf, float t, int light, float x0, float z0, int side) {
        boolean dress = d.mode == dev.exoarmors.block.DockBlockEntity.DRESS; ItemStack face = d.face(d.selected); if (Suit.type(face) == SuitType.MK25) d.bagPaint = Paint.of(face); Paint paint = d.bagPaint == null ? Paint.standard(SuitType.MK25) : d.bagPaint;
        int at = dress ? d.times().lock()[1] : d.times().release()[1], run = CaseServer.time(CaseServer.DOCK, !dress); float f = Mth.clamp((t - at) / run, 0, 1), u = dress ? Mth.clamp((t - 4) / (at - 4), 0, 1) : t < at + run ? ease((t - 6) / 18) : 1 - Mth.clamp((t - at - run) / d.times().stow(), 0, 1);
        float lid, wing, plates, g; if (dress) { lid = ease(f / .14f); wing = ease((f - .08f) / .1f); plates = 1 - ease((f - .16f) / .4f); g = ease((f - .46f) / .28f); } else { g = 1 - ease((f - .2f) / .28f); plates = ease((f - .3f) / .42f); wing = 1 - ease((f - .74f) / .08f); lid = 1 - ease((f - .78f) / .14f); }
        float a = ease(u / .6f), c = ease((u - .5f) / .5f), z1 = side * Mth.lerp(g, 14.5f, 4), x = Mth.lerp(c, Mth.lerp(a, x0, x0 * .6f), 0), y = Mth.lerp(c, Mth.lerp(a, 12, -17), Mth.lerp(g, -16, -18)), z = Mth.lerp(c, Mth.lerp(a, z0, side * 17), z1); boolean there = dress || t >= at;
        if (there && g < .97f && u > .01f) {
            ps.pushPose(); ps.translate(x / 16, y / 16, z / 16); if (side > 0) ps.mulPose(Axis.YP.rotationDegrees(180)); ps.mulPose(Axis.XP.rotationDegrees(-90)); float s = .9f * (1 - g); ps.scale(s, s, s); ps.translate(0, 2.1f / 16, 0); draw(ps, buf, light, paint, 1, lid, wing, plates);
            if (lid > .1f) { ps.translate(0, -.2, 0); ShieldFx.orb(ps, buf, .1f + .14f * lid, paint.light(), .6f * lid); } ps.popPose();
        }
        if (dress ? f > .66f : t < 6) return null; return new float[]{x, y, (dress || t >= at) ? z + side * 2.6f * (1 - g) : z, there && g < .6f ? 1 : 0};
    }
    /** Suportes de armadura no meio da cena: o jogo so acompanha sozinho quem esta vestido. */
    private static final Set<LivingEntity> STANDS = Collections.newSetFromMap(new WeakHashMap<>());
    static boolean active(net.minecraft.world.entity.Entity e) { return !STANDS.isEmpty() && STANDS.contains(e); }
    /** Faiscas nas juntas enquanto as placas correm. */
    static void tick(LivingEntity e, SuitAnim a) {
        if (a.foldAge < 0) return; if (++a.foldAge > CaseServer.time(a.foldMode, a.foldOff)) { a.foldAge = -1; STANDS.remove(e); return; } float t = progress(a, 0); if (t < .15f || t > .85f || a.foldAge % 3 != 0 || e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return; var r = e.getRandom();
        for (int i = 0; i < 1; i++) e.level().addParticle(ParticleTypes.ELECTRIC_SPARK, e.getX() + r.nextGaussian() * .3, e.getY() + .3 + r.nextDouble() * 1.4, e.getZ() + r.nextGaussian() * .3, r.nextGaussian() * .12, r.nextDouble() * .1, r.nextGaussian() * .12);
    }
    static void begin(LivingEntity e, SuitAnim a, Vec3 spot, int mode, float yaw, boolean off) {
        if (!(e instanceof Player)) { STANDS.add(e); if (off && a.foldPaint == null) a.foldPaint = Paint.standard(SuitType.MK25); } a.foldMode = mode; a.foldOff = off; a.foldYaw = yaw; a.foldAge = 0; a.foldAt = mode == CaseServer.GROUND ? spot.subtract(Vec3.directionFromRotation(0, yaw).scale(CaseServer.REACH)) : e.position();
    }

    // ------------------------------------------------------------------ desenho
    private static float flap = 1;
    /** Origem no chao, embaixo do centro da base; y para baixo, alca para -z. */
    static void draw(PoseStack ps, MultiBufferSource buf, int light, Paint paint, float glow, float lid, float wing, float plates) {
        for (ModelPart p : parts.values()) { p.resetPose(); p.visible = true; p.xScale = p.yScale = p.zScale = 1; }
        parts.get("lid").xRot = -1.9f * lid; parts.get("lid").visible = flap > .02f; parts.get("lid").zScale = Math.max(.02f, flap); parts.get("wing_r").visible = parts.get("wing_l").visible = wing > .02f; parts.get("wing_r").zRot = Mth.lerp(wing, 2.9f, .12f); parts.get("wing_l").zRot = -parts.get("wing_r").zRot;
        ModelPart q = parts.get("plates"); q.visible = lid > .01f && plates > .02f; q.xScale = .55f + .45f * plates; q.zScale = Math.max(.05f, plates); q.y -= (1 - plates) * 5 * plates;
        layer(ps, buf, TEX, light, -1); layer(ps, buf, A, light, ExoSuitModel.tint(paint.primary())); layer(ps, buf, B, light, ExoSuitModel.tint(paint.secondary()));
        if (glow > 0) { int c = paint.light(); c = 0xFF000000 | (int) ((c >> 16 & 255) * glow) << 16 | (int) ((c >> 8 & 255) * glow) << 8 | (int) ((c & 255) * glow); var v = buf.getBuffer(RenderType.eyes(GLOW)); for (ModelPart p : parts.values()) if (p.visible) Meshes.glow(p, ps, v, GLOW, LightTexture.FULL_BRIGHT, c); }
    }
    private static void layer(PoseStack ps, MultiBufferSource buf, ResourceLocation tex, int light, int c) { var v = buf.getBuffer(RenderType.entityCutoutNoCull(tex)); for (ModelPart p : parts.values()) if (p.visible) Meshes.draw(p, ps, v, tex, light, c); }

    /** A maleta como item: em pe, com a alca para cima. */
    static final class Item extends BlockEntityWithoutLevelRenderer {
        private static Item it; static Item get() { return it == null ? it = new Item() : it; }
        private Item() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }
        @Override public void renderByItem(ItemStack s, ItemDisplayContext c, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
            LivingEntity who = c.firstPerson() ? Minecraft.getInstance().player : NanoToolRenderer.holder; boolean hand = c != ItemDisplayContext.GUI && c != ItemDisplayContext.GROUND && c != ItemDisplayContext.FIXED; if (hand && who != null && SuitAnim.of(who).foldAge >= 0) return; // ainda esta na cena
            NanoStore n = NanoStore.of(s); Paint p = Paint.of(n.peek(1)); if (n.peek(1).isEmpty()) p = Paint.standard(SuitType.MK25); boolean on = dev.exoarmors.item.NanoCoreItem.energy(s, false) > 0;
            ps.pushPose(); ps.translate(.5, .5, .5); ps.mulPose(Axis.XP.rotationDegrees(90)); ps.translate(0, -2.1 / 16, 0); ps.scale(-1, -1, 1); draw(ps, buf, light, p, on ? 1 : 0, 0, 0, 0); ps.popPose();
        }
    }
    private CaseFx() {}
}

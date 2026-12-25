package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.Paint;
import dev.exoarmors.item.ExoArmorItem;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Plataforma 3x3: alcapoes abrem, quatro bracos sobem, buscam as pecas e as encaixam no jogador. */
// publico de proposito: mods de desempenho leem getRenderBoundingBox por reflexao; sem acesso, assumem 1 bloco e a doca some ao olhar para cima
public final class DockModel implements BlockEntityRenderer<DockBlockEntity> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ExoArmors.id("dock"), "main");
    private static final ResourceLocation TEX = ExoArmors.id("textures/suit/dock.png"), GLOW = ExoArmors.id("textures/suit/dock_glow.png");
    private static final float K = .9375f; // escala com que o jogo desenha jogadores
    /** Peca transportada: nome, slot, centro em repouso (unidades do modelo) e indice do braco que a leva. Bracos: 0 e 1 frente (dir, esq), 2 e 3 tras. */
    private record Bit(String part, int slot, float x, float y, float z, int arm) {}
    private static final Bit[] BITS = {
            new Bit("right_boot", 3, -2, 21, 0, 0), new Bit("left_boot", 3, 2, 21, 0, 1),
            new Bit("right_thigh", 2, -2, 15, 0, 0), new Bit("left_thigh", 2, 2, 15, 0, 1), new Bit("waist", 2, 0, 11, 0, 2),
            new Bit("chest", 1, 0, 5, 0, 3), new Bit("right_arm", 1, -6, 6, 0, 0), new Bit("left_arm", 1, 6, 6, 0, 1), new Bit("head", 0, 0, -4, 0, 1)};
    static final ModelLayerLocation NANO = new ModelLayerLocation(ExoArmors.id("nano_dock"), "main");
    private final ModelPart root; private final NanoDockModel nano;
    DockModel(ModelPart root, ModelPart nano) { this.root = root; this.nano = new NanoDockModel(nano); }

    static float ease(float v) { v = Mth.clamp(v, 0, 1); return v * v * (3 - 2 * v); }
    private static float cx(int arm) { return (arm % 2 == 0 ? -1 : 1) * 16; }
    private static float cz(int arm) { return arm < 2 ? -16 : 16; }

    /** Progresso do transporte de um slot: 0 = guardada no alcapao, 1 = no corpo. */
    private static float carry(DockBlockEntity d, int slot, float t) {
        return d.mode == DockBlockEntity.DRESS ? (t - d.times().lock()[slot] + d.times().carry()) / d.times().carry() : 1 - (t - d.times().release()[slot] - DockBlockEntity.HANDOVER) / d.times().stow();
    }
    /** Deslocamento da peca em relacao ao corpo: sobe do alcapao, para ao lado e entao encosta. */
    private static float[] offset(Bit b, float u) {
        float hx = cx(b.arm) / K - b.x, hy = 30 - b.y, hz = cz(b.arm) / K - b.z;
        float sx = b.slot == 0 ? 0 : Math.abs(b.x) > 1 ? Math.signum(b.x) * 11 : 0, sy = b.slot == 0 ? -13 : -2, sz = b.slot == 0 ? -5 : Math.abs(b.x) > 1 ? -5 : 13;
        float a = ease(u / .55f), c = ease((u - .55f) / .45f);
        return new float[]{Mth.lerp(a, hx, sx) * (1 - c), Mth.lerp(a, hy, sy) * (1 - c), Mth.lerp(a, hz, sz) * (1 - c)};
    }

    @Override public void render(DockBlockEntity d, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var level = d.getLevel(); if (level == null) return; if (d.nano()) { nano.render(d, pt, ps, buf); return; }
        long now = SuitAnim.now(level); pt = SuitAnim.part(level, pt);
        float t = d.mode == 0 ? 0 : now - d.begun + pt, clock = now % 24000 + pt;
        boolean moves = d.mode == DockBlockEntity.DRESS || d.mode == DockBlockEntity.UNDRESS, paints = d.mode == DockBlockEntity.PAINT;
        float end = d.mode == DockBlockEntity.DRESS ? d.times().dress() : paints ? DockBlockEntity.PAINT_END : d.times().undress(), from = paints ? 34 : 0;
        float open = moves || paints ? ease((t - from) / 14) * ease((end - t) / 14) : 0, rise = moves || paints ? ease((t - from - 9) / 14) * ease((end - 9 - t) / 14) : 0;
        float dt = d.lastTime < 0 ? 0 : Mth.clamp(clock - d.lastTime, 0, 3); d.lastTime = clock;
        lift(d, level, now, dt);
        int l = LevelRenderer.getLightColor(level, d.getBlockPos().above());
        boolean power = d.energy.getEnergyStored() > 0 || d.mode != 0;

        ps.pushPose();
        ps.translate(.5, 5 / 16f, .5);
        ps.mulPose(Axis.YP.rotationDegrees(180 - d.getBlockState().getValue(MachineBlock.FACING).toYRot()));
        ps.scale(-1, -1, 1);
        part(ps, buf, root.getChild("platform"), l, power);
        float slide = ease(d.door * 1.6f - .6f) * 7.4f, sink = ease(d.door * 2.2f) * .9f; // piso central: desce um degrau e corre para os lados
        for (int s = 0; s < 2; s++) { ps.pushPose(); if (s == 1) ps.mulPose(Axis.YP.rotationDegrees(180)); ps.translate(-slide / 16, sink / 16, 0); part(ps, buf, root.getChild("door"), l, power); ps.popPose(); }
        for (int i = 0; i < 4; i++) { // alcapoes dos cantos, no mesmo movimento
            ps.pushPose(); ps.translate(cx(i) / 16, 0, cz(i) / 16);
            ModelPart h = root.getChild("hatch"), h2 = h.getChild("hatch2");
            float wide = d.bag && i != 0 ? 0 : open, o1 = ease(wide * 2.2f), o2 = ease(wide * 1.6f - .6f);
            h.resetPose(); h2.resetPose(); h.y = o1 * 1.1f; h.x = -o2 * 4.7f; h2.x = o2 * 9.4f; h2.y = 0;
            part(ps, buf, h, l, false); ps.popPose();
        }
        { ps.pushPose(); ps.translate(-21.5f / 16, 0, 0); part(ps, buf, root.getChild("mast"), l, power); ps.popPose(); }
        { ps.pushPose(); ps.translate(21.5f / 16, 0, 0); ps.mulPose(Axis.YP.rotationDegrees(turn(d, level, dt))); part(ps, buf, root.getChild("console"), l, power); screen(d, ps, buf, t, end, clock, power); ps.popPose(); }
        if (d.lift > 0) { // prato do elevador com a armadura ou o bau em cima
            float y = (1 - ease(d.lift)) * 46 / 16;
            ps.pushPose(); ps.translate(0, y, 0); part(ps, buf, root.getChild("plate"), l, power);
            if (d.shown == 1) {
                Paint now2 = null;
                if (paints && d.paint != null) { float k = Mth.clamp((t - 58) / (DockBlockEntity.PAINT_AT - 60f), 0, 1); now2 = mix(Paint.of(d.face(d.selected)), d.paint, k); }
                ps.scale(K, K, K); ps.translate(0, -1.501, 0);
                for (int i = 0; i < 4; i++) {
                    ItemStack s = d.get(d.shownBay, i);
                    if (!(s.getItem() instanceof ExoArmorItem a)) continue;
                    ExoSuitModel m = ExoSuitModel.get(a.suit); m.neutral(); m.draw(ps, buf, l, i, ExoSuitLayer.glow(s, clock), s.hasFoil(), now2 != null && a.suit.paint != null ? now2 : Paint.of(s));
                }
            } else if (d.shown == 2) {
                part(ps, buf, root.getChild("crate"), l, true); ModelPart lid = root.getChild("lid"); lid.resetPose(); lid.y = -9; lid.z = 5; lid.xRot = -ease((d.lift - .9f) * 10) * 1.2f; part(ps, buf, lid, l, true);
            }
            ps.popPose();
        }

        float[][] grip = new float[4][]; boolean[] hold = new boolean[4], weld = new boolean[4];
        if (moves && d.bag) { grip[0] = CaseFx.dock(d, ps, buf, t, l, cx(0), cz(0), -1); hold[0] = grip[0] != null && grip[0][3] > 0; }
        if (moves && !d.bag) for (Bit b : BITS) {
            if ((d.moving & 1 << b.slot) == 0) continue;
            boolean dress = d.mode == DockBlockEntity.DRESS;
            float u = carry(d, b.slot, t);
            ItemStack s = d.cur(b.slot);
            boolean flying = u > 0 && s.getItem() instanceof ExoArmorItem;
            float[] o = offset(b, Mth.clamp(u, 0, 1));
            if (flying) {
                ps.pushPose(); ps.scale(K, K, K); ps.translate(o[0] / 16, (o[1] - 24) / 16, o[2] / 16);
                ExoSuitModel m = ExoSuitModel.get(Suit.type(s)); m.neutral(); m.drawOnly(ps, buf, l, b.part, Paint.of(s), ExoSuitLayer.glow(s, clock)); ps.popPose();
            }
            // o braco segura do inicio do transporte ate um pouco depois do encaixe (ou antes, ao retirar)
            float tail = u >= 1 ? (u - 1) * (dress ? DockBlockEntity.CARRY : DockBlockEntity.STOW) : 0;
            if (u > (dress ? -.25f : 0) && u < 1 || tail > 0 && tail < (dress ? 9 : 14)) {
                float side = Math.abs(b.x) > 1 ? Math.signum(b.x) * 3.4f : 0, back = Math.abs(b.x) > 1 ? -1.5f : b.slot == 0 ? 0 : 4.5f, top = b.slot == 0 ? -5.5f : 0;
                grip[b.arm] = new float[]{(b.x + o[0] + side) * K, (b.y + o[1] + top - 24) * K, (b.z + o[2] + back) * K};
                hold[b.arm] = dress ? u < 1 : tail < 5; weld[b.arm] = dress ? tail > 0 : tail > DockBlockEntity.HANDOVER;
            }
        }
        if (paints && d.paint != null && t > 50 && t < end - 18) for (int i = 0; i < 4; i++) { // cada braco varre um lado do traje com o jato
            float an = (float) Mth.atan2(cx(i), cz(i)) + Mth.sin(clock * .16f + i) * .5f, y = -16 + Mth.sin(clock * .11f + i * 1.9f) * 11;
            grip[i] = new float[]{Mth.sin(an) * 14.5f, y, Mth.cos(an) * 14.5f}; hold[i] = true;
            float[] p = d.arms[i]; if (p == null || t < 58 || t > DockBlockEntity.PAINT_AT + 4) continue;
            int c = i % 2 == 0 ? d.paint.primary() : d.paint.secondary();
            ps.pushPose(); ps.translate(p[0] / 16, p[1] / 16, p[2] / 16); org.joml.Vector3f dir = ps.last().pose().transformDirection(new org.joml.Vector3f(-p[0], 0, -p[2]).normalize());
            for (int k = 0; k < 3; k++) ShieldFx.trail(ps, buf, new net.minecraft.world.phys.Vec3(dir.x, dir.y + Mth.sin(clock * 1.7f + k * 2) * .12, dir.z).scale(.55), .06f + .05f * k, c, .85f);
            ps.popPose();
        }
        if (rise > 0) for (int i = 0; i < (moves && d.bag ? 1 : 4); i++) arm(ps, buf, root, TEX, GLOW, l, i, cx(i), cz(i), rise, grip[i], hold[i], weld[i], clock, d.arms, dt);
        if (power) {
            if (open > .05f) for (int i = 0; i < (moves && d.bag ? 1 : 4); i++) ShieldFx.glowWell(ps, buf, cx(i), cz(i), 4.8f, 4.8f, 15, TEAL, .34f * open);
            float w = d.door * (1 - .75f * ease(d.lift)); if (w > .05f) ShieldFx.glowWell(ps, buf, 0, 0, 6.8f, 6.8f, 20, TEAL, .4f * w);
        }
        ps.popPose();
    }
    /** Estado da vaga selecionada: carga, casco, pecas, vagas ocupadas e energia da doca. Em operacao, o andamento. */
    static void screen(DockBlockEntity d, PoseStack ps, MultiBufferSource buf, float t, float end, float clock, boolean power) {
        if (!Meshes.near(d.getBlockPos(), 28)) return;
        ps.pushPose(); ps.translate(0, -12.4f / 16, 0); ps.mulPose(Axis.XP.rotationDegrees(-32)); ps.translate(-4.5f / 16, -2.8f / 16, -1.09f / 16); float k = .075f / 16; ps.scale(k, k, k); Canvas.show(d, d.getBlockPos(), ps, buf, (ps2, buf2) -> face(d, new Panel(ps2, buf2), t, end, clock, power)); ps.popPose(); // 120 x 75
    }
    private static void face(DockBlockEntity d, Panel q, float t, float end, float clock, boolean power) {
        int on = 0xFF7FF4E4, dim = 0xFF3E9C92, off = 0xFF12302E, hot = 0xFFFFC25A;
        if (!power) { String s = tr("bench.exoarmors.off"); q.text(s, 60 - q.font.width(s) / 2f, 33, 1, 0xFF000000 | Hud.mix(0x5A2A22, 0xE06A50, .5f + .5f * Mth.sin(clock * .15f))); return; } // sem energia: so o aviso, em luz fraca
        ItemStack f = d.face(d.selected); SuitType s = Suit.type(f); long fe = 0, max = 0; int dur = 0, dm = 0, n = d.pieces(d.selected), used = 0; for (int i = 0; i < d.bays; i++) if (d.pieces(i) > 0) used++;
        for (int i = 0; i < 4; i++) if (d.cur(i).getItem() instanceof ExoArmorItem a) { ItemStack c = d.cur(i); fe += ExoArmorItem.energy(c); max += a.capacity(c); dur += c.getMaxDamage() - c.getDamageValue(); dm += c.getMaxDamage(); }
        q.fit(s != null ? s.title().getString() : tr("dock.exoarmors.empty", d.selected + 1), 0, 0, 1, 98, on); q.right((d.selected + 1) + "/" + d.bays, 120, 1, .75f, dim); q.fill(0, 11, 120, 12, dim);
        String[] modes = {"", "dress", "undress", "pack", "paint", "undress"};
        if (d.mode > 0 && d.mode < modes.length) {
            q.text(tr("dock.exoarmors." + modes[d.mode]), 0, 24, 1, hot); q.bar(0, 38, 120, 8, end <= 0 ? 0 : t / end, hot, off); q.right(Math.round(100 * Mth.clamp(t / Math.max(1, end), 0, 1)) + "%", 120, 50, 1, hot);
        } else if (s != null) {
            float c = max == 0 ? 0 : fe / (float) max, h = dm == 0 ? 0 : dur / (float) dm;
            row(q, "rack.exoarmors.energy", c, 16, c < .2f && clock % 20 < 10 ? hot : on, dim, off); row(q, "rack.exoarmors.integrity", h, 28, h < .35f ? hot : on, dim, off);
            q.text(tr("rack.exoarmors.pieces"), 0, 41, .85f, dim); for (int i = 0; i < 4; i++) q.fill(76 + i * 11.4f, 41, 85.6f + i * 11.4f, 47, d.cur(i).isEmpty() ? off : on);
        } else { q.text(tr("dock.exoarmors.used"), 0, 22, .85f, dim); q.right(used + "/" + d.bays, 120, 22, .85f, on); }
        q.fill(0, 52, 120, 52.6f, off); float e = d.energy.getEnergyStored() / (float) d.energy.getMaxEnergyStored();
        if (d.mode == 0) { q.text(tr("dock.exoarmors.reserve"), 0, 56, .85f, dim); q.right(Hud.fmt(d.energy.getEnergyStored()) + " FE", 120, 56, .85f, e < .05f ? hot : on); q.text(tr("rack.exoarmors.link"), 0, 67, .85f, dim); q.right(tr(d.linked ? "dock.exoarmors.on" : "dock.exoarmors.off"), 120, 67, .85f, d.linked ? on : hot); }
    }
    private static void row(Panel q, String k, float v, float y, int c, int dim, int off) { q.text(tr(k), 0, y, .85f, dim); q.bar(44, y, 48, 6, v, c, off); q.right(Math.round(v * 100) + "%", 120, y, .85f, c); }
    private static String tr(String k, Object... a) { return net.minecraft.network.chat.Component.translatable(k, a).getString(); }
    /** A tela acompanha quem estiver a ate 3,5 blocos do centro e puder usar a doca; sem ninguem, volta para a frente. */
    static float turn(DockBlockEntity d, net.minecraft.world.level.Level level, float dt) {
        var c = d.stand(); net.minecraft.world.entity.player.Player who = null; double best = 3.5 * 3.5;
        for (var p : level.players()) { double x = p.getX() - c.x, z = p.getZ() - c.z, r = x * x + z * z; if (r <= best && Math.abs(p.getY() - c.y) < 3 && !p.isSpectator() && d.owner.allows(p)) { best = r; who = p; } }
        float want = DockBlockEntity.FRONT;
        if (who != null) { // do mundo para o espaco do modelo: desfaz o giro da doca e os eixos invertidos
            float a = (180 - d.getBlockState().getValue(MachineBlock.FACING).toYRot()) * Mth.DEG_TO_RAD; double x = who.getX() - c.x, z = who.getZ() - c.z;
            double mx = -(x * Mth.cos(a) - z * Mth.sin(a)) - 21.5 / 16, mz = x * Mth.sin(a) + z * Mth.cos(a);
            if (mx * mx + mz * mz > .04) want = (float) Math.toDegrees(Math.atan2(-mx, -mz)); else want = d.turn;
        }
        float go = Mth.wrapDegrees(want - d.turn) * (1 - (float) Math.pow(.84, dt)), max = 9 * dt; // motor: rapido, mas sem saltar
        return d.turn = Mth.wrapDegrees(d.turn + Mth.clamp(go, -max, max));
    }
    private static final int TEAL = 0x46D6C4;
    private static int mix(int a, int b, float k) { return (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(k, a & 255, b & 255); }
    static Paint mix(Paint a, Paint b, float k) { return new Paint(mix(a.primary(), b.primary(), k), mix(a.secondary(), b.secondary(), k), mix(a.light(), b.light(), k), k < .5f ? a.design() : b.design()); }

    /** Porta e elevador: decide o que deveria estar erguido e anda um pouco nessa direcao a cada quadro. */
    static void lift(DockBlockEntity d, net.minecraft.world.level.Level level, long now, float dt) {
        boolean busy = d.mode == DockBlockEntity.DRESS || d.mode == DockBlockEntity.UNDRESS;
        boolean near = level.players().stream().anyMatch(p -> !p.isSpectator() && p.position().distanceToSqr(d.stand()) < 1.7);
        int want = d.mode == DockBlockEntity.ABSORB ? 0 : d.crate || d.mode == DockBlockEntity.PACK ? 2 : d.mode == DockBlockEntity.PAINT ? 1 : d.display && !busy && !near && d.pieces(d.selected) > 0 ? 1 : 0;
        if (d.lift <= 0) { d.shown = want; d.shownBay = d.selected; }
        boolean up = want != 0 && d.shown == want && (want == 2 || d.shownBay == d.selected);
        if (up) { d.door = Math.min(1, d.door + dt * .1f); if (d.door >= 1) d.lift = Math.min(1, d.lift + dt * .026f); }
        else {
            d.lift = Math.max(0, d.lift - dt * (busy || near ? .09f : .04f));
            if (d.lift <= 0 && want == 0) d.door = Mth.clamp(d.door + (now - d.pulse < 50 && d.pulse > 0 ? .1f : -.08f) * dt, 0, 1);
        }
    }

    static void arm(PoseStack ps, MultiBufferSource buf, ModelPart root, ResourceLocation tex, ResourceLocation glow, int l, int i, float bx, float bz, float rise, float[] target, boolean hold, boolean weld, float clock, float[][] arms, float dt) {
        float[] p = arms[i];
        ModelPart a = root.getChild("arm"), u = a.getChild("upper"), f = u.getChild("fore"), g = f.getChild("grip");
        a.resetPose(); u.resetPose(); f.resetPose(); g.resetPose();
        float base = (1 - rise) * 34;
        float sway = Mth.sin(clock * .11f + i * 1.7f);
        float tx = target == null ? bx * .72f : target[0], ty = target == null ? -27 + sway * 1.5f : target[1], tz = target == null ? bz * .72f : target[2];
        // cada braco persegue o alvo com atraso, o que suaviza a troca de tarefas
        if (p == null) p = arms[i] = new float[]{tx, ty, tz};
        float k = 1 - (float) Math.pow(target == null ? .82 : .45, dt); p[0] += (tx - p[0]) * k; p[1] += (ty - p[1]) * k; p[2] += (tz - p[2]) * k;
        float dx = p[0] - bx, dz = p[2] - bz, flat = Mth.sqrt(dx * dx + dz * dz), h = -5 + base - p[1];
        float l1 = 18, l2 = 20.4f, dist = Mth.clamp(Mth.sqrt(flat * flat + h * h), 6, l1 + l2 - .2f);
        float alpha = (float) Math.acos(Mth.clamp((l1 * l1 + dist * dist - l2 * l2) / (2 * l1 * dist), -1, 1)), elbow = (float) Math.acos(Mth.clamp((l1 * l1 + l2 * l2 - dist * dist) / (2 * l1 * l2), -1, 1));
        a.x = bx; a.z = bz; a.y = base; a.yRot = (float) Math.atan2(-dx, -dz);
        u.xRot = (float) Math.atan2(flat, h) - alpha; f.xRot = Mth.PI - elbow;
        float grab = hold ? .1f : .5f + sway * .1f; g.getChild("claw1").zRot = -grab; g.getChild("claw2").zRot = grab;
        Meshes.draw(a, ps, buf.getBuffer(RenderType.entityCutoutNoCull(tex)), tex, l, -1); if (tex != TEX) Meshes.glow(a, ps, buf.getBuffer(RenderType.eyes(glow)), glow, LightTexture.FULL_BRIGHT, -1);
        if (weld) { // ponta acesa enquanto trava a peca
            float s = .7f + .3f * Mth.sin(clock * 5);
            if (tex == TEX) Meshes.glow(a, ps, buf.getBuffer(RenderType.eyes(glow)), glow, LightTexture.FULL_BRIGHT, -1);
            ps.pushPose(); ps.translate(p[0] / 16, p[1] / 16, p[2] / 16); ShieldFx.orb(ps, buf, .11f * s, tex == TEX ? 0xFFB050 : 0x8CFFDC, .9f); ps.popPose();
        }
    }

    private static void part(PoseStack ps, MultiBufferSource buf, ModelPart m, int l, boolean glow) {
        Meshes.draw(m, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, l, -1);
        if (glow) Meshes.glow(m, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1);
    }
    @Override public AABB getRenderBoundingBox(DockBlockEntity d) { return new AABB(d.getBlockPos()).inflate(1.6, 0, 1.6).expandTowards(0, 2.6, 0).expandTowards(0, -3, 0); }
    @Override public int getViewDistance() { return 96; }
}

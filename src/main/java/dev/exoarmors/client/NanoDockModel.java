package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.Paint;
import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Doca MK3: dois bracos rapidos atras e quatro ninhos de nanobos nos cantos. A MK4 nao usa os bracos: o enxame a traz. */
final class NanoDockModel {
    private static final ResourceLocation TEX = ExoArmors.id("textures/suit/nano_dock.png"), GLOW = ExoArmors.id("textures/suit/nano_dock_glow.png");
    private static final float K = .9375f, NEST = 18.5f; private static final int MINT = 0x46FFC8;
    /** Peca, slot, centro em repouso, braco (0 direito, 1 esquerdo) e instante em que encosta (vestir) ou sai (retirar). */
    private record Bit(String part, int slot, float x, float y, float z, int arm, int on, int off) {}
    private static final Bit[] BITS = {
            new Bit("right_boot", 3, -2, 21, 0, 0, 22, 78), new Bit("left_boot", 3, 2, 21, 0, 1, 22, 78), new Bit("right_thigh", 2, -2, 15, 0, 0, 34, 64), new Bit("left_thigh", 2, 2, 15, 0, 1, 34, 52), new Bit("waist", 2, 0, 11, 0, 0, 46, 52),
            new Bit("chest", 1, 0, 5, 0, 1, 48, 38), new Bit("right_arm", 1, -6, 6, 0, 0, 60, 24), new Bit("left_arm", 1, 6, 6, 0, 1, 62, 24), new Bit("head", 0, 0, -4, 0, 1, 76, 12)};
    private final ModelPart root;
    NanoDockModel(ModelPart root) { this.root = root; }
    private static float ax(int arm) { return arm == 0 ? -9 : 9; }
    private static final float AZ = 18;

    private static float[] offset(Bit b, float u) { // sai do poco, para ao lado e encosta
        float hx = ax(b.arm) / K - b.x, hy = 30 - b.y, hz = AZ / K - b.z, sx = b.slot == 0 ? 6 : Math.abs(b.x) > 1 ? Math.signum(b.x) * 10 : b.arm == 0 ? -6 : 6, sy = b.slot == 0 ? -10 : -1, sz = b.slot == 0 ? 6 : Math.abs(b.x) > 1 ? 5 : 12;
        float a = DockModel.ease(u / .55f), c = DockModel.ease((u - .55f) / .45f); return new float[]{Mth.lerp(a, hx, sx) * (1 - c), Mth.lerp(a, hy, sy) * (1 - c), Mth.lerp(a, hz, sz) * (1 - c)};
    }

    void render(DockBlockEntity d, float pt, PoseStack ps, MultiBufferSource buf) {
        var level = d.getLevel(); long now = SuitAnim.now(level); pt = SuitAnim.part(level, pt); var z = d.times();
        float t = d.mode == 0 ? 0 : now - d.begun + pt, clock = now % 24000 + pt; boolean dress = d.mode == DockBlockEntity.DRESS, moves = dress || d.mode == DockBlockEntity.UNDRESS, paints = d.mode == DockBlockEntity.PAINT, takes = d.mode == DockBlockEntity.ABSORB;
        float end = dress ? z.dress() : paints ? DockBlockEntity.PAINT_END : takes ? DockBlockEntity.ABSORB_END : d.mode == DockBlockEntity.PACK ? DockBlockEntity.PACK_END : z.undress(), from = paints ? 40 : 0; boolean arms = (moves || paints) && !d.bots, bots = (moves || paints || takes) && d.bots;
        float open = arms ? DockModel.ease((t - from) / 7) * DockModel.ease((end - t) / 8) : 0, rise = arms ? DockModel.ease((t - from - 4) / 8) * DockModel.ease((end - 4 - t) / 8) : 0, nest = bots ? DockModel.ease((t - from + 4) / 7) * DockModel.ease((end - t) / 10) : 0;
        float dt = d.lastTime < 0 ? 0 : Mth.clamp(clock - d.lastTime, 0, 3); d.lastTime = clock; DockModel.lift(d, level, now, dt * 1.7f);
        int l = LevelRenderer.getLightColor(level, d.getBlockPos().above()); boolean power = d.energy.getEnergyStored() > 0 || d.mode != 0;
        ps.pushPose(); ps.translate(.5, 5 / 16f, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - d.getBlockState().getValue(MachineBlock.FACING).toYRot())); ps.scale(-1, -1, 1);
        part(ps, buf, root.getChild("platform"), l, power);
        float slide = DockModel.ease(d.door * 1.6f - .6f) * 7.4f, sink = DockModel.ease(d.door * 2.2f) * .9f;
        for (int s = 0; s < 2; s++) { ps.pushPose(); if (s == 1) ps.mulPose(Axis.YP.rotationDegrees(180)); ps.translate(-slide / 16, sink / 16, 0); part(ps, buf, root.getChild("door"), l, power); ps.popPose(); }
        for (int i = 0; i < 2; i++) { ps.pushPose(); ps.translate(ax(i) / 16, 0, AZ / 16); ModelPart h = root.getChild("hatch"), h2 = h.getChild("hatch2"); float wide = d.bag && i != 0 ? 0 : open, o1 = DockModel.ease(wide * 2.2f), o2 = DockModel.ease(wide * 1.6f - .6f); h.resetPose(); h2.resetPose(); h.y = o1 * .9f; h.x = -o2 * 4.6f; h2.x = o2 * 9.2f; h2.y = 0; part(ps, buf, h, l, false); ps.popPose(); }
        for (int i = 0; i < 4; i++) { // mini portas: as duas metades afundam e correm
            float x = i % 2 == 0 ? -NEST : NEST, zz = i < 2 ? -NEST : NEST, o1 = DockModel.ease(nest * 2.4f), o2 = DockModel.ease(nest * 1.6f - .6f);
            for (int s = 0; s < 2; s++) { ps.pushPose(); ps.translate(x / 16, o1 * .7f / 16, zz / 16); if (s == 1) ps.mulPose(Axis.YP.rotationDegrees(180)); ps.translate(-o2 * 2.8f / 16, 0, 0); part(ps, buf, root.getChild("mini"), l, power); ps.popPose(); }
        }
        { ps.pushPose(); ps.translate(-21.5f / 16, 0, 0); part(ps, buf, root.getChild("mast"), l, power); ps.popPose(); }
        { ps.pushPose(); ps.translate(21.5f / 16, 0, 0); ps.mulPose(Axis.YP.rotationDegrees(DockModel.turn(d, level, dt))); part(ps, buf, root.getChild("console"), l, power); DockModel.screen(d, ps, buf, t, end, clock, power); ps.popPose(); }

        float morph = paints ? Mth.clamp((t - 58) / (DockBlockEntity.PAINT_AT - 60f), 0, 1) : 0;
        if (d.lift > 0) {
            float y = (1 - DockModel.ease(d.lift)) * 46 / 16; ps.pushPose(); ps.translate(0, y, 0); part(ps, buf, root.getChild("plate"), l, power);
            if (d.shown == 1) {
                Paint next = paints && d.paint != null ? DockModel.mix(Paint.of(d.face(d.selected)), d.paint, morph) : null; ps.scale(K, K, K); ps.translate(0, -1.501, 0);
                for (int i = 0; i < 4; i++) { ItemStack s = d.get(d.shownBay, i); if (!(s.getItem() instanceof ExoArmorItem a)) continue; ExoSuitModel m = ExoSuitModel.get(a.suit); m.neutral();
                    if (bots && m instanceof NanoSuitModel n && !(morph <= 0 || morph >= 1)) n.cover(i, Math.abs(morph * 2 - 1) * .8f); // desmancha ate a metade e volta com a forma nova
                    m.draw(ps, buf, l, i, ExoSuitLayer.glow(s, clock), s.hasFoil(), next != null && a.suit.paint != null ? next : Paint.of(s)); }
            } else if (d.shown == 2) { part(ps, buf, root.getChild("crate"), l, true); ModelPart lid = root.getChild("lid"); lid.resetPose(); lid.y = -9; lid.z = 5; lid.xRot = -DockModel.ease((d.lift - .9f) * 10) * 1.2f; part(ps, buf, lid, l, true); }
            ps.popPose();
        }

        float[][] grip = new float[2][]; boolean[] hold = new boolean[2], weld = new boolean[2];
        if (moves && d.bag) { grip[0] = CaseFx.dock(d, ps, buf, t, l, ax(0), AZ, 1); hold[0] = grip[0] != null && grip[0][3] > 0; }
        if (moves && !d.bots && !d.bag) for (Bit b : BITS) {
            if ((d.moving & 1 << b.slot) == 0) continue; ItemStack s = d.cur(b.slot); float u = dress ? (t - b.on + z.carry()) / z.carry() : 1 - (t - b.off - DockBlockEntity.HANDOVER) / z.stow(); float[] o = offset(b, Mth.clamp(u, 0, 1));
            if (u > 0 && s.getItem() instanceof ExoArmorItem) { ps.pushPose(); ps.scale(K, K, K); ps.translate(o[0] / 16, (o[1] - 24) / 16, o[2] / 16); ExoSuitModel m = ExoSuitModel.get(Suit.type(s)); m.neutral(); m.drawOnly(ps, buf, l, b.part, Paint.of(s), ExoSuitLayer.glow(s, clock)); ps.popPose(); }
            float tail = u >= 1 ? (u - 1) * (dress ? z.carry() : z.stow()) : 0; if (!(u > (dress ? -.1f : 0) && u < 1 || tail > 0 && tail < (dress ? 2 : 5))) continue;
            float side = Math.abs(b.x) > 1 ? Math.signum(b.x) * 3.4f : 0, back = Math.abs(b.x) > 1 ? 1.5f : b.slot == 0 ? 3 : 4.5f, top = b.slot == 0 ? -4f : 0;
            grip[b.arm] = new float[]{(b.x + o[0] + side) * K, (b.y + o[1] + top - 24) * K, (b.z + o[2] + back) * K}; hold[b.arm] = u < 1; weld[b.arm] = dress ? tail > 0 || u > .85f : tail > 0;
        }
        if (paints && !d.bots && d.paint != null && t > 50 && t < end - 10) for (int i = 0; i < 2; i++) { // cada braco cobre um lado, de tras para a frente
            float an = (i == 0 ? -1 : 1) * (1.55f + Mth.sin(clock * .2f + i) * 1.05f), y = -16 + Mth.sin(clock * .15f + i * 2.4f) * 12; grip[i] = new float[]{Mth.sin(an) * 14.5f, y, Mth.cos(an) * 14.5f}; hold[i] = true;
            float[] p = d.arms[i]; if (p == null || t < 57 || t > DockBlockEntity.PAINT_AT + 4) continue; int c = i == 0 ? d.paint.primary() : d.paint.secondary();
            ps.pushPose(); ps.translate(p[0] / 16, p[1] / 16, p[2] / 16); org.joml.Vector3f dir = ps.last().pose().transformDirection(new org.joml.Vector3f(-p[0], 0, -p[2]).normalize());
            for (int k = 0; k < 4; k++) ShieldFx.trail(ps, buf, new Vec3(dir.x, dir.y + Mth.sin(clock * 1.7f + k * 2) * .16, dir.z).scale(.6), .06f + .05f * k, c, .9f); ps.popPose();
        }
        if (rise > 0) for (int i = 0; i < (moves && d.bag ? 1 : 2); i++) DockModel.arm(ps, buf, root, TEX, GLOW, l, i, ax(i), AZ, rise, grip[i], hold[i], weld[i], clock, d.arms, dt * 2);
        if (nest > 0) { // jatos dos quatro cantos ate o corpo
            if (takes) absorb(d, ps, buf, t, end, clock, nest);
            Paint c = paints && d.paint != null ? d.paint : Paint.of(d.face(d.selected)); Vec3 on = dev.exoarmors.compat.Ships.real(level, d.stand()); if (moves && level.getNearestPlayer(on.x, on.y, on.z, 1.5, false) instanceof net.minecraft.world.entity.player.Player w && Suit.core(w) == SuitType.MK4) c = Paint.of(w.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
            float flow = Mth.clamp((t - from - 6) / 10, 0, 1) * Mth.clamp((end - 14 - t) / 10, 0, 1), k = Mth.clamp((t - from - 6) / Math.max(1, end - from - 24), 0, 1);
            if (!takes) for (int i = 0; i < 4; i++) { float x = i % 2 == 0 ? -NEST : NEST, zz = i < 2 ? -NEST : NEST, y = moves ? Mth.lerp(dress ? k : 1 - k, -.15f, -1.75f) : -1 + .7f * Mth.sin(clock * .12f + i * 1.6f); NanoFx.stream(ps, buf, new Vec3(x / 16, .15, zz / 16), new Vec3(Math.signum(x) * .2, y, Math.signum(zz) * .14), flow, clock, c.light(), i * 20, d.mode == DockBlockEntity.UNDRESS); ShieldFx.glowWell(ps, buf, x, zz, 2.9f, 2.9f, 13, MINT, .45f * nest); }
        }
        if (power) {
            if (open > .05f) for (int i = 0; i < (moves && d.bag ? 1 : 2); i++) ShieldFx.glowWell(ps, buf, ax(i), AZ, 4.8f, 4.8f, 13, MINT, .3f * open); float w = d.door * (1 - .75f * DockModel.ease(d.lift)); if (w > .05f) ShieldFx.glowWell(ps, buf, 0, 0, 6.8f, 6.8f, 20, MINT, .4f * w);
            halo(ps, buf, clock, d.mode != 0 ? 1 : d.lift > 0 ? .55f : .3f, d.mode != 0 ? t / Math.max(1, end) : -1);
        }
        ps.popPose();
    }
    /** Do corpo do jogador, onde ele estiver, ate os quatro ninhos. */
    private static void absorb(DockBlockEntity d, PoseStack ps, MultiBufferSource buf, float t, float end, float clock, float nest) {
        int c = Paint.of(d.face(d.selected)).light(); float flow = Mth.clamp((t - 4) / 8, 0, 1) * Mth.clamp((end - 12 - t) / 10, 0, 1); Vec3 w = d.source.subtract(Vec3.atBottomCenterOf(d.getBlockPos()).add(0, 5 / 16f, 0));
        var v = new org.joml.Vector3f((float) w.x, (float) w.y, (float) w.z).rotateY((float) -Math.toRadians(180 - d.getBlockState().getValue(MachineBlock.FACING).toYRot()));
        for (int i = 0; i < 4; i++) { float x = i % 2 == 0 ? -NEST : NEST, z = i < 2 ? -NEST : NEST; for (int k = 0; k < 2; k++) NanoFx.stream(ps, buf, new Vec3(-v.x + Mth.sin(clock * .2f + i) * .15, -v.y - .45 - .75 * k, v.z), new Vec3(x / 16, .15, z / 16), flow, clock * 1.3f, c, i * 20 + k * 90, false); ShieldFx.glowWell(ps, buf, x, z, 2.9f, 2.9f, 13, MINT, .45f * nest); }
    }
    /** Anel holografico girando rente ao piso; em operacao, um segundo anel percorre o corpo de baixo para cima. */
    private static void halo(PoseStack ps, MultiBufferSource buf, float clock, float a, float run) {
        VertexConsumer v = Energy.to(buf); ring(ps, v, -.035f, .83f, .86f, 48, clock * .012f, a * .8f, 3); ring(ps, v, -.05f, .9f, .915f, 48, -clock * .02f, a * .6f, 5);
        if (run >= 0) { float y = -1.05f + 1f * Mth.cos(run * Mth.TWO_PI * 2); ring(ps, v, y, .72f, .75f, 48, clock * .05f, .75f, 4); ring(ps, v, y - .03f, .78f, .79f, 48, -clock * .07f, .5f, 6); }
    }
    private static void ring(PoseStack ps, VertexConsumer v, float y, float r0, float r1, int n, float turn, float a, int gap) {
        var m = ps.last().pose(); int c = (int) (255 * Mth.clamp(a, 0, 1)) << 24 | MINT;
        for (int i = 0; i < n; i++) { if (i / 3 % gap == 0) continue; float a0 = turn + i * Mth.TWO_PI / n, a1 = a0 + Mth.TWO_PI / n; v.addVertex(m, Mth.cos(a0) * r0, y, Mth.sin(a0) * r0).setColor(c); v.addVertex(m, Mth.cos(a0) * r1, y, Mth.sin(a0) * r1).setColor(c); v.addVertex(m, Mth.cos(a1) * r1, y, Mth.sin(a1) * r1).setColor(c); v.addVertex(m, Mth.cos(a1) * r0, y, Mth.sin(a1) * r0).setColor(c); }
    }
    private static void part(PoseStack ps, MultiBufferSource buf, ModelPart m, int l, boolean glow) { Meshes.draw(m, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, l, -1); if (glow) Meshes.glow(m, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1); }
}

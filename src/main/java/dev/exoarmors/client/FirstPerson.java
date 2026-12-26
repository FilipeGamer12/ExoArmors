package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import net.minecraft.client.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** Os bracos da armadura em primeira pessoa durante os ataques: chamas, golpe de pistao, tiros alternados, feixe carregado, zangoes, escudo e decolagem. */
final class FirstPerson {
    /** Lugar e giro de um braco. x para fora, y para cima, z para a frente, em blocos; giros em radianos. */
    private static final class Pose {
        float x = .42f, y = -.46f, z = .02f, pitch, yaw = .16f, roll, show; void to(float k, float x, float y, float z, float pitch, float yaw, float roll) { this.x = Mth.lerp(k, this.x, x); this.y = Mth.lerp(k, this.y, y); this.z = Mth.lerp(k, this.z, z); this.pitch = Mth.lerp(k, this.pitch, pitch); this.yaw = Mth.lerp(k, this.yaw, yaw); this.roll = Mth.lerp(k, this.roll, roll); show = Math.max(show, k); }
    }
    private static float ease(float v) { v = Mth.clamp(v, 0, 1); return v * v * (3 - 2 * v); }

    static void hand(RenderHandEvent e) {
        if (CaseFx.busy()) { e.setCanceled(true); return; } LocalPlayer p = Minecraft.getInstance().player; SuitType t = p == null ? null : Suit.core(p); if (t == null || !ExoConfig.get(ExoConfig.FIRST_PERSON_ARM) || Suit.state(p).has(SuitState.DOCKED) || Ballistics.armed != null && Ballistics.armed.test(p)) return;
        SuitAnim a = SuitAnim.of(p); float pt = e.getPartialTick(), age = p.tickCount + pt; Pose r = new Pose(), l = new Pose(); float glow = pose(t, a, pt, age, r, l); if (r.show < .02f && l.show < .02f) return;
        boolean main = e.getHand() == InteractionHand.MAIN_HAND, bare = p.getMainHandItem().isEmpty(), dig = t == SuitType.MK15 && a.dig > .05f, righty = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT; if (main && bare && (dig || (righty ? r : l).show > .05f)) e.setCanceled(true); // o braco parado da lugar ao do ataque
        if (!main) return; // os dois saem juntos, uma vez por quadro
        ExoSuitModel m = ExoSuitModel.get(t); Paint paint = Paint.of(p.getItemBySlot(EquipmentSlot.CHEST)); int c = paint.light(); m.rightArm.resetPose(); m.leftArm.resetPose(); m.animate(a, pt, age); float power = ExoSuitLayer.glow(p.getItemBySlot(EquipmentSlot.CHEST), age);
        for (int i = 0; i < 2; i++) { boolean right = i == 0; Pose q = right ? r : l; if (q.show < .02f || !bare && right == righty) continue; arm(e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), m, q, right, power, paint, muzzle(t, a, right, pt), c); }
        if (glow > .02f) { PoseStack ps = e.getPoseStack(); ps.pushPose(); ps.translate(0, -.2, -1.02); float s = glow * (.92f + .08f * Mth.sin(age * 2.4f)); ShieldFx.orb(ps, e.getMultiBufferSource(), .035f + .13f * s, c, .8f); ShieldFx.orb(ps, e.getMultiBufferSource(), .02f + .055f * s, 0xFFFFFF, .95f); for (int i = 0; i < 6; i++) { float an = age * .35f + i * Mth.PI / 3, d = .34f * (1 - ((age * .06f + i * .37f) % 1)); ps.pushPose(); ps.translate(Mth.cos(an) * d, Mth.sin(an) * d, 0); ShieldFx.orb(ps, e.getMultiBufferSource(), .012f, c, glow); ps.popPose(); } ps.popPose(); } // energia se juntando entre as maos
    }
    /** Clarao na palma ao disparar. */
    private static float muzzle(SuitType t, SuitAnim a, boolean right, float pt) { return t == SuitType.MK15 || t == SuitType.MK36 ? 0 : SuitType.like(t, SuitType.MK1) ? right ? 0 : SuitAnim.l(pt, a.fireO, a.fire) * .5f : a.charge > 0 ? 0 : right ? SuitAnim.l(pt, a.kickRO, a.kickR) : SuitAnim.l(pt, a.kickLO, a.kickL); }

    /** Monta as duas poses; devolve o tamanho da esfera do feixe carregado. */
    private static float pose(SuitType t, SuitAnim a, float pt, float age, Pose r, Pose l) {
        float fire = ease(t == SuitType.MK15 ? Math.max(SuitAnim.l(pt, a.fireO, a.fire), SuitAnim.l(pt, a.digO, a.dig)) : SuitAnim.l(pt, a.fireO, a.fire)), slam = SuitAnim.l(pt, a.slamO, a.slam), kr = SuitAnim.l(pt, a.kickRO, a.kickR), kl = SuitAnim.l(pt, a.kickLO, a.kickL), ch = SuitAnim.l(pt, a.chargeO, a.charge), up = SuitAnim.l(pt, a.launchO, a.launch); boolean one = SuitType.like(t, SuitType.MK1);
        float zip = SuitAnim.l(pt, a.holdO, a.hold); if (zip > .02f) { float s = Mth.sin(age * .11f) * .012f; r.to(ease(zip), .52f + s, -.42f + s, .38f, -.98f, .3f, .1f + s); return 0; } // a mao no cabo, acima da vista
        if (one) {
            if (fire > .01f && t == SuitType.MK15) { float s = Mth.sin(age * 2.9f) * .012f, s2 = Mth.sin(age * 2.2f) * .012f; l.to(fire, .52f + s, -.62f + s2, .3f, -.2f + s, .3f, .1f); } // a broca chega ate a mira
            else if (fire > .01f) { float s = Mth.sin(age * 2.9f) * .008f, s2 = Mth.sin(age * 2.2f) * .008f; l.to(fire, .3f + s, -.36f + s2, .1f, .02f + s * 2, .2f, .12f); } // o jato sacode o braco
            if (slam > .01f) { // recua, dispara e volta devagar
                float u = 1 - slam, back = ease(u / .26f) * (1 - ease((u - .26f) / .12f)), hit = ease((u - .26f) / .1f) * (1 - ease((u - .55f) / .45f)); r.to(ease(u / .12f) * (1 - ease((u - .82f) / .18f)), .36f - .12f * hit, -.42f + .1f * back + .06f * hit, .02f - .34f * back + .42f * hit, -.35f * back + .06f * hit, .14f + .1f * hit, .5f * back); }
        } else if (fire > .01f) {
            float s = Mth.sin(age * 3.1f) * .006f * ch, in = ease(ch * 3); // em carga, as duas palmas se juntam na frente
            if (t != SuitType.MK26) r.to(fire, Mth.lerp(in, .36f, .26f) + s, Mth.lerp(in, -.36f, -.4f) - s, .12f - .2f * kr, -.3f * kr, Mth.lerp(in, .12f, .24f), Mth.lerp(in, 0, .7f)); l.to(fire, Mth.lerp(in, .36f, .26f) - s, Mth.lerp(in, -.36f, -.4f) + s, .12f - .2f * kl, -.3f * kl, Mth.lerp(in, .12f, .24f), Mth.lerp(in, 0, .7f));
        } else if (Math.max(kr, kl) > .03f) { r.to(ease(kr * 2), .36f, -.36f, .1f - .2f * kr, -.3f * kr, .12f, 0); l.to(ease(kl * 2), .36f, -.36f, .1f - .2f * kl, -.3f * kl, .12f, 0); }
        float bm = SuitAnim.l(pt, a.beamO, a.beam); if (!one && bm > .01f) { float u = 1 - bm, k = 1 - ease((u - .5f) / .5f), re = Mth.sin(ease(u / .35f) * Mth.PI) * .24f + .1f * (1 - ease(u * 2)); for (Pose q : new Pose[]{r, l}) q.to(k, .27f, -.38f + re * .4f, .14f - re, -re * 1.5f, .24f, .7f); } // coice do feixe
        float d = SuitAnim.l(pt, a.dronesO, a.drones); if (!one && d < .22f) { float u = d / .22f, k = ease(u / .25f) * (1 - ease((u - .6f) / .4f)); r.to(k, .34f, -.3f, .02f, -.5f + .35f * ease(u * 2), .05f, -1.1f); } // braco erguido solta os zangoes
        float sh = SuitAnim.l(pt, a.shieldO, a.shield); if (a.shield > a.shieldO && sh < 1) { float k = ease(sh / .25f) * (1 - ease((sh - .55f) / .45f)); l.to(k, .3f, -.3f, .02f, -.25f, .85f, .5f); } // antebraco cruzado na frente do rosto
        if (up > .01f && slam < .01f && fire < .05f) { float k = ease(up * 2.2f) * .9f; for (Pose q : new Pose[]{r, l}) q.to(k, .4f, -.5f - .1f * up, -.02f, .75f, .02f, .25f); } // empurra o chao na decolagem
        return one ? 0 : ch * fire;
    }
    private static void arm(PoseStack ps, MultiBufferSource buf, int light, ExoSuitModel m, Pose q, boolean right, float glow, Paint paint, float flash, int c) {
        float s = right ? 1 : -1; ModelPart g = right ? m.rightArm : m.leftArm; ps.pushPose(); ps.translate(s * q.x, q.y - (1 - q.show) * .55f, -q.z - .16f); ps.scale(-1, -1, 1); g.setPos(0, 0, 0); g.setRotation(-Mth.HALF_PI + q.pitch, 0, 0); ps.mulPose(com.mojang.math.Axis.YP.rotation(-s * q.yaw)); ps.mulPose(com.mojang.math.Axis.ZP.rotation(s * q.roll)); m.drawArm(ps, buf, light, right, glow, paint);
        if (flash > .04f) { g.translateAndRotate(ps); ps.translate(right ? -1 / 16f : 1 / 16f, 11.5f / 16, 0); ShieldFx.orb(ps, buf, .05f + .12f * flash, c, .9f * flash); ShieldFx.orb(ps, buf, .02f + .05f * flash, 0xFFFFFF, flash); } ps.popPose(); g.resetPose();
    }
    private FirstPerson() {}
}

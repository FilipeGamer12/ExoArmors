package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** O que se ve em volta de quem voa: jatos nas botas, que se alongam em impulso, onda de choque ao acelerar e poeira na decolagem. */
final class FlightFx {
    private record Shock(Vec3 at, Vec3 dir, int color, long born) {} private static final List<Shock> SHOCKS = new ArrayList<>();
    static void clear() { SHOCKS.clear(); }

    /** Um tick de voo de um jogador, ja com o SuitAnim em dia. */
    static void tick(Player p, SuitAnim a, boolean fly) {
        if (fly && a.launch == 1) dust(p); double top = Suit.core(p) == null ? 9 : ExoConfig.get(ExoConfig.of(Suit.core(p)).flightSpeed); if (fly && Suit.core(p) != SuitType.MK26 && a.boost > .82f && !a.boomed && a.speed > .3f && a.speed >= top * .96) { a.boomed = true; SHOCKS.add(new Shock(p.position().add(0, .9, 0), axis(p, a), Paint.light(p), p.level().getGameTime())); p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.PLAYERS, .7f, .55f, false); a.shake = Math.max(a.shake, .45f); } if (a.boost < .3f || a.speed < top * .6) a.boomed = false; // so ao chegar ao maximo
    }
    /** Eixo do corpo, dos pes a cabeca. */
    private static Vec3 axis(Player p, SuitAnim a) { return new Vec3(0, 1, 0).lerp(Vec3.directionFromRotation(a.nose, Float.isNaN(a.steerYaw) ? p.getYRot() : a.steerYaw), a.boost).normalize(); }
    /** A onda do empuxo varre o chao na decolagem. */
    private static void dust(Player p) {
        Level l = p.level(); HitResult h = l.clip(new ClipContext(p.position().add(0, .2, 0), p.position().add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); if (!(h instanceof BlockHitResult b) || h.getType() == HitResult.Type.MISS) return; var s = l.getBlockState(b.getBlockPos()); Vec3 c = dev.exoarmors.compat.Ships.hit(l, h); var r = p.getRandom();
        for (int i = 0; i < 26; i++) { double an = i * Math.PI * 2 / 26 + r.nextDouble() * .2, v = .16 + r.nextDouble() * .16; Vec3 d = new Vec3(Math.cos(an), 0, Math.sin(an)); l.addParticle(ParticleTypes.CLOUD, c.x + d.x * .4, c.y + .08, c.z + d.z * .4, d.x * v, .015, d.z * v); if (i % 2 == 0) l.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, s), c.x + d.x * .6, c.y + .1, c.z + d.z * .6, d.x * 2, .3, d.z * 2); }
    }

    /** Dois jatos por armadura, presos as pernas do modelo. */
    static void jets(PoseStack ps, MultiBufferSource buf, Player p, SuitAnim a, ModelPart right, ModelPart left, float pt, float age) {
        float w = SuitAnim.l(pt, a.wingsO, a.wings); if (w < .05f || !Suit.state(p).has(SuitState.FLIGHT)) return; float b = SuitAnim.l(pt, a.boostO, a.boost), up = Mth.clamp(SuitAnim.l(pt, a.riseO, a.rise) * 1.6f, -.25f, .5f), k = SuitAnim.l(pt, a.launchO, a.launch); int c = Paint.light(p);
        for (int i = 0; i < 2; i++) { // acompanha a canela dobrada
            ModelPart g = i == 0 ? right : left; float bend = a.knee(i == 0, pt), fl = .88f + .12f * Mth.sin(age * 2.7f + i * 2) * Mth.sin(age * 1.3f); ps.pushPose(); g.translateAndRotate(ps); ps.translate(0, 6.5f / 16, 0); ps.mulPose(com.mojang.math.Axis.XP.rotation(bend)); ps.translate(0, 6.2f / 16, 0);
            org.joml.Vector3f d = ps.last().pose().transformDirection(new org.joml.Vector3f(0, 1, 0)).normalize(); float len = w * fl * (.34f + b * (1.1f + Math.min(1.5f, a.speed * 1.3f)) + up * .5f * (1 - b) + k * .7f), wide = .1f + .06f * b + .05f * k; Vec3 v = new Vec3(d.x, d.y, d.z);
            ShieldFx.trail(ps, buf, v.scale(len), wide, c, .85f); ShieldFx.trail(ps, buf, v.scale(len * .68), wide * .72f, ShieldFx.mixWhite(c, .35f), .9f); ShieldFx.trail(ps, buf, v.scale(len * .4), wide * .5f, ShieldFx.mixWhite(c, .8f), .95f); // tres linguas de fogo, a de dentro mais quente
            ShieldFx.orb(ps, buf, .075f + .03f * b, ShieldFx.mixWhite(c, .4f), .8f * w); ps.popPose();
        }
    }
    static void render(MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cam, float pt) {
        if (SHOCKS.isEmpty()) return; long now = mc.level.getGameTime(); VertexConsumer v = Energy.to(buf);
        SHOCKS.removeIf(s -> now - s.born > 12 || now < s.born); for (Shock s : SHOCKS) { // anel aberto na direcao do voo, com o cone de vapor atras
            float t = (now - s.born + pt) / 12, r = .5f + 3.4f * (1 - (1 - t) * (1 - t)), al = (1 - t) * (1 - t) * .75f; Vec3 u = s.dir.cross(Math.abs(s.dir.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), w = s.dir.cross(u), c = s.at.subtract(cam); int pale = ShieldFx.mixWhite(s.color, .6f), n = 36;
            for (int i = 0; i < n; i++) { double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n; Vec3 d0 = u.scale(Math.cos(a0)).add(w.scale(Math.sin(a0))), d1 = u.scale(Math.cos(a1)).add(w.scale(Math.sin(a1))); quad(v, c.add(d0.scale(r)), c.add(d1.scale(r)), c.add(d1.scale(r * .72)).subtract(s.dir.scale(.5 * t)), c.add(d0.scale(r * .72)).subtract(s.dir.scale(.5 * t)), pale, al, 0); quad(v, c.add(d0.scale(r)), c.add(d1.scale(r)), c.add(d1.scale(r * 1.1)), c.add(d0.scale(r * 1.1)), s.color, al, 0); }
        }
        buf.endBatch(ShieldFx.ENERGY);
    }
    private static void quad(VertexConsumer v, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float a0, float a1) { int c0 = (int) (255 * Mth.clamp(a0, 0, 1)) << 24 | rgb, c1 = (int) (255 * Mth.clamp(a1, 0, 1)) << 24 | rgb; v.addVertex((float) a.x, (float) a.y, (float) a.z).setColor(c0); v.addVertex((float) b.x, (float) b.y, (float) b.z).setColor(c0); v.addVertex((float) c.x, (float) c.y, (float) c.z).setColor(c1); v.addVertex((float) d.x, (float) d.y, (float) d.z).setColor(c1); }
    private FlightFx() {}
}

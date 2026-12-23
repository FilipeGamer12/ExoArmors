package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Enxames de nanobos: cubos minusculos em trilhas curvas, com um rastro de luz. */
final class NanoFx {
    private static float rnd(int i, int k) { int h = i * 0x9E3779B9 + k * 0x85EBCA6B; h ^= h >>> 15; return ((h * 0x2C1B3C6D) >>> 8 & 0xFFFF) / 65535f; }
    private static void bot(PoseStack ps, VertexConsumer v, float x, float y, float z, float s, int rgb, float a) { Renderers.box(ps, v, x - s, y - s, z - s, x + s, y + s, z + s, rgb, a); }

    /** Em volta do corpo, subindo ou descendo dele. k: 0 a 1 do movimento; height: altura do corpo; y para cima, com a origem nos pes. */
    static void shroud(PoseStack ps, MultiBufferSource buf, float k, float clock, int rgb, float from, float height) {
        if (k <= 0 || k >= 1) return; VertexConsumer v = buf.getBuffer(ShieldFx.ENERGY); float fade = Mth.sin(k * Mth.PI);
        for (int i = 0; i < 130; i++) {
            float t = Mth.clamp(k * 1.7f - rnd(i, 1) * .7f, 0, 1), to = rnd(i, 2) * height, y = Mth.lerp(t * t * (3 - 2 * t), from, to), an = rnd(i, 3) * Mth.TWO_PI + clock * (.12f + rnd(i, 4) * .22f), r = .12f + .42f * Mth.sin(t * Mth.PI) + .16f + rnd(i, 5) * .1f;
            boolean lit = i % 4 == 0; bot(ps, v, Mth.cos(an) * r, y, Mth.sin(an) * r * .8f, .013f + rnd(i, 6) * .014f, lit ? ShieldFx.mixWhite(rgb, .4f) : i % 4 == 1 ? 0x10141C : 0x2A3242, fade * (lit ? 1 : .95f));
        }
    }
    /** Nuvem em voo: um nucleo denso que respira e uma cauda que se desfia para tras. back: contra o movimento, em blocos. */
    static void cloud(PoseStack ps, MultiBufferSource buf, Vec3 back, float clock, int rgb) {
        VertexConsumer v = buf.getBuffer(ShieldFx.ENERGY);
        for (int i = 0; i < 260; i++) {
            float tail = i < 130 ? 0 : (i - 130) / 130f, an = clock * (.16f + rnd(i, 1) * .3f) + rnd(i, 2) * Mth.TWO_PI, up = clock * (.11f + rnd(i, 3) * .2f) + rnd(i, 4) * Mth.TWO_PI, r = (.18f + .42f * rnd(i, 5)) * (1 + .18f * Mth.sin(clock * .2f + i)) * (1 - tail * .55f); boolean lit = i % 3 == 0;
            bot(ps, v, (float) (back.x * tail) + Mth.cos(an) * r, (float) (back.y * tail) + Mth.sin(up) * r * 1.25f, (float) (back.z * tail) + Mth.sin(an) * r, .014f + rnd(i, 6) * .022f, lit ? ShieldFx.mixWhite(rgb, .4f) : i % 3 == 1 ? 0x10141C : 0x2A3242, 1 - tail * .8f);
        }
    }
    /** Jato de um ponto a outro em arco, em blocos e com y para baixo (espaco da doca). phase: por onde a corrente ja passou, de 0 a 1; out: a volta. */
    static void stream(PoseStack ps, MultiBufferSource buf, Vec3 a, Vec3 b, float power, float clock, int rgb, int seed, boolean out) {
        if (power <= .01f) return; VertexConsumer v = buf.getBuffer(ShieldFx.ENERGY); Vec3 mid = a.add(b).scale(.5).add((a.x + b.x) * .28, -.9, (a.z + b.z) * .28);
        for (int i = 0; i < 70; i++) {
            float t = Mth.positiveModulo(clock * (.035f + rnd(i, seed) * .02f) + rnd(i, seed + 1), 1); if (out) t = 1 - t; float w = .05f + .2f * Mth.sin(t * Mth.PI), q = 1 - t;
            double x = a.x * q * q + 2 * mid.x * q * t + b.x * t * t, y = a.y * q * q + 2 * mid.y * q * t + b.y * t * t, z = a.z * q * q + 2 * mid.z * q * t + b.z * t * t; float an = clock * .3f + rnd(i, seed + 2) * Mth.TWO_PI; boolean lit = i % 3 == 0;
            bot(ps, v, (float) x + Mth.cos(an) * w * rnd(i, seed + 3), (float) y + Mth.sin(an * 1.3f) * w * .7f, (float) z + Mth.sin(an) * w * rnd(i, seed + 4), .012f + rnd(i, seed + 5) * .016f, lit ? ShieldFx.mixWhite(rgb, .4f) : i % 3 == 1 ? 0x10141C : 0x2A3242, power * Mth.clamp(rnd(i, seed + 6) * 4 + power * 4 - 3, 0, 1));
        }
    }
    private NanoFx() {}
}

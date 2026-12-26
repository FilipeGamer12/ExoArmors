package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** O que so as armaduras especialistas mostram: broca, garra, calor, sonar, arpao e abelhas. */
final class SpecialFx {
    static ModelLayerLocation layer(String n) { return new ModelLayerLocation(ExoArmors.id(n), "main"); }
    private static ResourceLocation tex(String n) { return ExoArmors.id("textures/suit/" + n + ".png"); }
    static void setup() {
        BeeEntity.hum = b -> Minecraft.getInstance().getSoundManager().play(new HiveClient.Hum(b));
        ExoSuitModel.animator(SuitType.MK15, (m, a, pt, age) -> {
            m.p("lamp").visible = a.lamp; m.p("drill").yRot += Mth.lerp(pt, a.spinO, a.spin); float dig = SuitAnim.l(pt, a.digO, a.dig); m.p("drill").y += Mth.sin(age * 2.7f) * .12f * dig; float grip = SuitAnim.l(pt, a.climbO, a.climb), slam = SuitAnim.l(pt, a.slamO, a.slam), open = grip * (.35f + .3f * Mth.sin(age * .5f)) + slam * .5f;
            for (int i = 0; i < 3; i++) { m.p("talon" + i).xRot -= open * .8f - (1 - grip) * .02f * Mth.sin(age * .08f + i); m.p("tip" + i).xRot += grip * .5f; float shut = SuitAnim.l(pt, a.holdO, a.hold); m.p("talon" + i).xRot += shut * .42f; m.p("tip" + i).xRot += shut * .75f; } // na tirolesa os dedos se fecham no cabo
        });
        ExoSuitModel.animator(SuitType.MK26, (m, a, pt, age) -> { m.p("lamp").visible = a.lamp; m.p("cannon").y -= SuitAnim.l(pt, a.kickLO, a.kickL) * 1.3f; float s = Mth.lerp(pt, a.spinO, a.spin); m.p("right_prop").yRot += s; m.p("left_prop").yRot -= s; m.p("dart").visible = a.kickR < .05f && !a.harpoon; float k = SuitAnim.l(pt, a.digO, a.dig); m.p("right_fin").zRot += k * .25f; m.p("left_fin").zRot -= k * .25f; m.p("right_flap").xRot += k * .3f * Mth.sin(age * .3f); m.p("left_flap").xRot -= k * .3f * Mth.sin(age * .3f); });
        ExoSuitModel.animator(SuitType.MK36, (m, a, pt, age) -> { for (int i = 0; i < Hive.BEES; i++) { ModelPart b = m.p("bee" + i); float show = SuitAnim.l(pt, a.beeO[i], a.bee[i]); b.xScale = b.yScale = b.zScale = Math.max(.001f, b.xScale * show); b.z += (1 - show) * 2 + Mth.sin(age * .11f + i * 1.7f) * .06f; } float w = SuitAnim.l(pt, a.digO, a.dig); m.p("right_blade").y += w * 1.8f; m.p("spool").xRot += Mth.lerp(pt, a.spinO, a.spin); });
    }
    /** Por entidade, a cada tick. */
    static void tick(LivingEntity e, SuitAnim a) {
        SuitType t = Suit.core(e); a.digO = a.dig; a.spinO = a.spin; a.climbO = a.climb; a.holdO = a.hold; a.hold = Mth.lerp(.35f, a.hold, e instanceof Player q && ZiplineEntity.riding(q) ? 1 : 0); System.arraycopy(a.bee, 0, a.beeO, 0, a.bee.length); boolean work = false; float top = 0;
        a.lamp = !(e instanceof Player w) || HeadLamp.on(w);
        if (t == SuitType.MK15 && e instanceof Player p) { Minecraft mc = Minecraft.getInstance(); work = Suit.state(p).has(SuitState.FIRING) || (p == mc.player ? mc.gameMode != null && mc.gameMode.isDestroying() : p.swinging && p.getMainHandItem().isEmpty()); top = 1.1f; boolean hang = !p.onGround() && !p.getAbilities().flying && (Mole.clings(p) || p != mc.player && Mole.wall(p) && Math.abs(p.getY() - p.yo) > .05 && !p.isInWater()); a.climb = Mth.lerp(.3f, a.climb, hang ? 1 : 0); if (hang) a.reach += (float) Math.abs(p.getY() - p.yo) * 3.4f; if (work && p.tickCount % 3 == 0 && p == mc.player && !Suit.state(p).has(SuitState.FIRING)) p.playSound(Reg.DRILL.get(), .35f, 1); }
        else a.climb = Mth.lerp(.3f, a.climb, 0);
        if (t == SuitType.MK26) { work = DeepClient.swims(e); top = 1.4f; a.harpoon = e instanceof Player p && e.tickCount % 2 == 0 ? HarpoonEntity.of(p) != null : a.harpoon; DeepClient.bubbles(e, a); }
        if (t == SuitType.MK36 && e instanceof Player p) { boolean[] out = new boolean[Hive.BEES]; for (BeeEntity b : BeeEntity.of(p)) if (b.slot() < out.length) { out[b.slot()] = true; work = true; } for (int i = 0; i < out.length; i++) a.bee[i] = out[i] ? 0 : Math.min(1, a.bee[i] + .25f); top = .5f; }
        a.dig = Mth.lerp(work ? .35f : .12f, a.dig, work ? 1 : 0); a.spin += top * a.dig; if (a.spin > 6.2832f * 64) { a.spin -= 6.2832f * 64; a.spinO -= 6.2832f * 64; }
    }
    /** Bracos da Toupeira: broca apontada ao cavar, garra e broca alternando na parede. */
    static void pose(Player p, net.minecraft.client.model.HumanoidModel<?> m, SuitAnim a, float pt) {
        if (Suit.core(p) != SuitType.MK15) return; float d = SuitAnim.l(pt, a.digO, a.dig), c = SuitAnim.l(pt, a.climbO, a.climb);
        if (d > .02f) { m.leftArm.xRot = Mth.lerp(d, m.leftArm.xRot, -Mth.HALF_PI + m.head.xRot); m.leftArm.yRot = Mth.lerp(d, m.leftArm.yRot, m.head.yRot + .1f); m.leftArm.zRot = Mth.lerp(d, m.leftArm.zRot, 0); m.rightArm.xRot = Mth.lerp(d, m.rightArm.xRot, -.3f); m.rightArm.yRot = Mth.lerp(d, m.rightArm.yRot, 0); m.rightArm.zRot = Mth.lerp(d, m.rightArm.zRot, .1f); m.body.yRot = Mth.lerp(d, m.body.yRot, 0); }
        if (c > .02f) { m.body.xRot = Mth.lerp(c, m.body.xRot, 0); m.body.y = Mth.lerp(c, m.body.y, 0); m.head.y = Mth.lerp(c, m.head.y, 0); m.rightArm.y = Mth.lerp(c, m.rightArm.y, 2); m.leftArm.y = Mth.lerp(c, m.leftArm.y, 2); m.rightLeg.y = m.leftLeg.y = Mth.lerp(c, m.rightLeg.y, 12); m.rightLeg.z = m.leftLeg.z = Mth.lerp(c, m.rightLeg.z, .1f); /* de corpo esticado, nao agachado */ float w = Mth.sin(a.reach) * .45f; m.rightArm.xRot = Mth.lerp(c, m.rightArm.xRot, -2.35f + w); m.leftArm.xRot = Mth.lerp(c * (1 - d), m.leftArm.xRot, -2.35f - w); m.rightArm.zRot = Mth.lerp(c, m.rightArm.zRot, -.1f); m.leftArm.zRot = Mth.lerp(c * (1 - d), m.leftArm.zRot, .1f); m.rightLeg.xRot = Mth.lerp(c, m.rightLeg.xRot, -.35f - w); m.leftLeg.xRot = Mth.lerp(c, m.leftLeg.xRot, -.35f + w); }
    }

    // ------------------------------------------------------------------ visao
    static void fog(ViewportEvent.RenderFog e) {
        if (!(e.getCamera().getEntity() instanceof Player p)) return; SuitType h = Suit.at(p, EquipmentSlot.HEAD); boolean lava = h == SuitType.MK15 && e.getType() == FogType.LAVA && Mole.heat(p) < 1, water = h == SuitType.MK26 && e.getType() == FogType.WATER; if (!lava && !water || Suit.energy(p) <= 0 && !p.isCreative()) return;
        e.setNearPlaneDistance(lava ? 0 : 4); e.setFarPlaneDistance(lava ? 18 : Math.min(Minecraft.getInstance().gameRenderer.getRenderDistance(), 112)); e.setCanceled(true);
    }
    private record Wave(Vec3 at, float range, int color, long born) {}
    private static final List<Wave> WAVES = new ArrayList<>(); private static final Map<Integer, Long> SEEN = new HashMap<>(); private static final int SHOW = 180;
    /** Abelhas pousadas na colmeia. */
    static int home(Player p) { int n = 0; for (float f : SuitAnim.of(p).bee) if (f >= .5f) n++; return n; }
    static void clear() { WAVES.clear(); SEEN.clear(); }
    static void sonar(LivingEntity e, float range, Vec3 at) {
        long now = e.level().getGameTime(); WAVES.add(new Wave(at.add(0, 1, 0), range, Paint.light(e), now)); if (e != Minecraft.getInstance().player) return; SEEN.clear();
        for (Entity x : Minecraft.getInstance().level.entitiesForRendering()) if (x instanceof LivingEntity l && x != e && l.isAlive() && !(l instanceof net.minecraft.world.entity.decoration.ArmorStand) && x.distanceTo(e) <= range) SEEN.put(x.getId(), now + (long) (x.distanceTo(e) / range * 20)); // o eco volta depois para quem esta longe
    }
    static void render(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cam, float pt) {
        HeadLamp.render(buf, mc, cam, pt); HiveClient.render(ps, buf, cam, mc.player == null ? 0 : mc.player.tickCount + pt); if (WAVES.isEmpty()) return; long now = mc.level.getGameTime(); WAVES.removeIf(w -> now - w.born > 24 || now < w.born); VertexConsumer v = Energy.to(buf);
        for (Wave w : WAVES) { float k = (now - w.born + pt) / 24, r = w.range * k, al = (1 - k) * .7f; int n = 40; for (int h = -1; h <= 1; h++) { float q = r * Mth.cos(h * .7f), y = r * Mth.sin(h * .7f); for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n; ShieldFx.ribbon(v, w.at.add(Math.cos(a) * q, y, Math.sin(a) * q).subtract(cam), w.at.add(Math.cos(b) * q, y, Math.sin(b) * q).subtract(cam), .12f + .5f * k, .12f + .5f * k, w.color, h == 0 ? al : al * .5f, h == 0 ? al : al * .5f); } } }
    }
    static void overlay(GuiGraphics g, Minecraft mc, LocalPlayer p, float pt, float a) {
        HiveClient.overlay(g, mc, p, a); long now = mc.level.getGameTime(); SEEN.values().removeIf(t -> now - t > SHOW);
        for (var e : SEEN.entrySet()) { if (now < e.getValue() || !(mc.level.getEntity(e.getKey()) instanceof LivingEntity l) || !l.isAlive()) continue; float k = Math.min(1, (SHOW - (now - e.getValue())) / 40f) * a; AABB b = l.getBoundingBox().move(l.getPosition(pt).subtract(l.position())); float[] r = Hud.rect(b, g); if (r == null || r[2] - r[0] > g.guiWidth() * .8f) continue; int c = l instanceof Enemy ? 0xFF6A4A : l instanceof Player ? 0xFFD27A : 0x60F0D6; float w = Math.max(5, r[2] - r[0]), h = Math.max(5, r[3] - r[1]);
            Neon.frame(g, r[0] - 1, r[1] - 1, w + 2, h + 2, Math.max(2, Math.min(w, h) * .3f), c, k); g.pose().pushPose(); g.pose().translate((r[0] + r[2]) / 2, r[3] + 3, 0); g.pose().scale(.7f, .7f, 1); g.drawCenteredString(mc.font, (int) l.distanceTo(p) + " m", 0, 0, Hud.shade(c, k)); g.pose().popPose(); }
        heat(g, mc, p, pt, a);
    }
    /** Mostrador de sobreaquecimento: segundos que restam, moldura quente nas bordas e, perto do fim, tudo pisca. */
    private static void heat(GuiGraphics g, Minecraft mc, LocalPlayer p, float pt, float a) {
        float h = Mole.heat(p); if (h <= 0 || !Mole.worn(p)) return; boolean in = p.isInLava(), hot = h > .55f; float beat = hot && in ? .55f + .45f * Mth.sin((p.tickCount + pt) * (h > .8f ? 1.1f : .6f)) : 1; int W = g.guiWidth(), H = g.guiHeight(), c = h >= 1 ? 0xFF3018 : hot ? 0xFF6A2A : 0xFFB040, edge = Hud.shade(c, a * h * .55f * beat), none = c & 0xFFFFFF, d = 14 + (int) (26 * h);
        g.fillGradient(0, 0, W, d, edge, none); g.fillGradient(0, H - d, W, H, none, edge); for (int i = 0; i < d; i += 2) { int s = Hud.shade(c, a * h * .55f * beat * (1 - i / (float) d)); g.fill(i, d, i + 2, H - d, s); g.fill(W - i - 2, d, W - i, H - d, s); }
        int w = 132, x = W / 2 - w / 2, y = H / 2 + 16; g.fill(x + 3, y + 3, x + w - 3, y + 27, Hud.shade(0x1A0E08, a * .75f)); Steam.frame(g, Steam.PLATE, x, y, w, 30, a); String s = Component.translatable(h >= 1 ? "hud.exoarmors.heat.over" : in ? "hud.exoarmors.heat.rise" : "hud.exoarmors.heat.cool").getString(), n = String.format(Locale.ROOT, "%.1f s", (1 - h) * Mole.limit() / 20f); float k = Math.min(1, (w - 46f) / mc.font.width(s)); g.pose().pushPose(); g.pose().translate(x + 8, y + 7, 0); g.pose().scale(k, k, 1); g.drawString(mc.font, s, 0, 0, Hud.shade(h >= 1 ? 0xFF5038 : hot ? 0xFFB070 : 0xFFE0A8, a), true); g.pose().popPose(); g.drawString(mc.font, n, x + w - 8 - mc.font.width(n), y + 7, Hud.shade(hot ? 0xFF6A4A : 0xFFE0A8, a * beat), true);
        g.fill(x + 8, y + 19, x + w - 8, y + 24, Hud.shade(0x2A1C10, a)); g.fill(x + 9, y + 20, x + 9 + Math.round((w - 18) * h), y + 23, Hud.shade(c, a));
    }
    static void alarm(LocalPlayer p) { float h = Mole.heat(p); if (Mole.worn(p) && p.isInLava() && h > .3f && h < 1 && p.tickCount % (h > .8f ? 6 : h > .55f ? 12 : 20) == 0) p.playSound(Reg.OVERHEAT.get(), .5f + h * .3f, .9f + h * .25f); }

    // ------------------------------------------------------------------ entidades
    private static void aim(PoseStack ps, Entity e, float pt) { ps.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(pt, e.yRotO, e.getYRot()) - 180)); ps.mulPose(Axis.XP.rotationDegrees(Mth.lerp(pt, e.xRotO, e.getXRot()))); }
    static final class Harpoon extends EntityRenderer<HarpoonEntity> {
        private final ModelPart part; private static final ResourceLocation TEX = tex("harpoon"), GLOW = tex("harpoon_glow");
        Harpoon(EntityRendererProvider.Context c) { super(c); part = c.bakeLayer(layer("harpoon")); }
        @Override public ResourceLocation getTextureLocation(HarpoonEntity e) { return TEX; }
        @Override public boolean shouldRender(HarpoonEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; } // o cabo aparece mesmo com a ponta fora da vista
        @Override public void render(HarpoonEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose(); aim(ps, e, pt); ps.scale(-1, -1, 1); Meshes.draw(part, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, light, -1); Meshes.glow(part, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1); ps.popPose();
            if (!(e.getOwner() instanceof Player p)) return; boolean self = p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson(); float turn = self ? p.getViewYRot(pt) : Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot); Vec3 hand = p.getPosition(pt).add(0, self ? p.getEyeHeight() - .32 : 1, 0).add(Vec3.directionFromRotation(0, turn + 90).scale(.38)).add(p.getViewVector(pt).scale(.5)), at = e.getPosition(pt); VertexConsumer v = Energy.to(buf); Vec3 o = Vec3.ZERO, to = hand.subtract(at); int n = 14, c = Paint.light(p); float slack = e.prey() == null ? .35f : .03f; ps.pushPose();
            for (int i = 1; i <= n; i++) { float k = i / (float) n; Vec3 q = to.scale(k).add(0, -Mth.sin(k * Mth.PI) * slack, 0); line(ps, v, o, q, .022f, c); o = q; } ps.popPose();
        }
    }
    /** Um trecho do cabo: caixa fina entre dois pontos. */
    private static void line(PoseStack ps, VertexConsumer v, Vec3 a, Vec3 b, float t, int c) { Vec3 d = b.subtract(a); float len = (float) d.length(); if (len < 1e-3) return; ps.pushPose(); ps.translate(a.x, a.y, a.z); ps.mulPose(new org.joml.Quaternionf().rotationTo(0, 0, 1, (float) d.x / len, (float) d.y / len, (float) d.z / len)); Renderers.box(ps, v, -t, -t, 0, t, t, len, c, .8f); ps.popPose(); }
    static final class Bee extends EntityRenderer<BeeEntity> {
        private final ModelPart part; private static final ResourceLocation TEX = tex("bee"), A = tex("bee_a"), B = tex("bee_b"), GLOW = tex("bee_glow");
        Bee(EntityRendererProvider.Context c) { super(c); part = c.bakeLayer(layer("bee")); shadowRadius = .15f; }
        @Override public ResourceLocation getTextureLocation(BeeEntity e) { return TEX; }
        @Override public void render(BeeEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            super.render(e, yaw, pt, ps, buf, light); float t = e.tickCount + pt + e.slot() * 7; Paint c = e.paint(); ps.pushPose(); ps.translate(0, .2 + Mth.sin(t * .4f) * .04, 0); ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yRotO, e.getYRot()))); ps.mulPose(Axis.XP.rotationDegrees((float) Mth.clamp(e.position().distanceTo(new Vec3(e.xo, e.yo, e.zo)) * -26, -26, 0)));
            if (!e.load().isAir()) { ps.pushPose(); ps.translate(0, -.36, 0); ps.scale(.4f, .4f, .4f); ps.translate(-.5, 0, -.5); Minecraft.getInstance().getBlockRenderer().renderSingleBlock(e.load(), ps, buf, light, OverlayTexture.NO_OVERLAY); ps.popPose(); }
            ps.scale(-1.15f, -1.15f, 1.15f); ModelPart b = part.getChild("body"); float w = Mth.sin(t * 2.6f) * .6f; b.getChild("right_wing").zRot = .15f + w; b.getChild("left_wing").zRot = -.15f - w;
            Meshes.draw(part, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, light, -1); Meshes.draw(part, ps, buf.getBuffer(RenderType.entityCutoutNoCull(A)), A, light, ExoSuitModel.tint(c.primary())); Meshes.draw(part, ps, buf.getBuffer(RenderType.entityCutoutNoCull(B)), B, light, ExoSuitModel.tint(c.secondary())); Meshes.glow(part, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, 0xFF000000 | c.light()); ps.popPose();
        }
    }
    private SpecialFx() {}
}

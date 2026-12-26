package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.entity.ZiplineEntity;
import dev.exoarmors.net.Net;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Pendurado no cabo: olhar e andar escolhem o sentido, pular ou agachar solta. Vale para qualquer jogador, com ou sem armadura. */
public final class ZipClient {
    private static ZiplineEntity on, seen; private static double at, speed; private static int want, wait; private static boolean auto;
    public static boolean riding() { return on != null; }
    static void clear() { on = null; seen = null; want = 0; }
    /** Acabou de disparar: segura o proprio cabo assim que o gancho prender. */
    static void fired() { want = 60; }

    static void grab(LocalPlayer p, ZiplineEntity z, boolean run) { on = z; at = z.along(p.position().add(0, ZiplineEntity.HANG, 0)); speed = 0; auto = run; wait = 5; want = 0; send(true); p.playSound(Reg.ZIP_GRAB.get(), .8f, 1); Minecraft.getInstance().getSoundManager().play(new Slide(p)); }
    static void release(LocalPlayer p, boolean leap) { if (on == null) return; Vec3 v = on.way().scale(speed); send(false); on = null; wait = 8; if (leap) p.setDeltaMovement(v.x, Math.max(.32, v.y + .3), v.z); }
    private static void send(boolean b) { PacketDistributor.sendToServer(new Net.Zip(on.getId(), b)); }
    /** O cabo na frente do olhar e ao alcance da mao. */
    private static ZiplineEntity aimed(LocalPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(); ZiplineEntity best = null; double near = .55; for (ZiplineEntity z : ZiplineEntity.near(p.level(), eye, 3.2)) for (double d = .4; d < 3.4; d += .2) { Vec3 q = eye.add(look.scale(d)); double far = z.at(z.along(q)).distanceTo(q); if (far < near) { near = far; best = z; } }
        if (best == null) for (ZiplineEntity z : ZiplineEntity.near(p.level(), eye, 1)) best = z; return best; // com a cabeca encostada no cabo nao e preciso mirar
    }
    static void click(InputEvent.InteractionKeyMappingTriggered e) { LocalPlayer p = Minecraft.getInstance().player; if (!e.isUseItem() || p == null || on != null || p.isShiftKeyDown() || seen == null) return; grab(p, seen, false); e.setSwingHand(false); e.setCanceled(true); }

    static void tick(Minecraft mc, LocalPlayer p) {
        if (wait > 0) wait--; seen = on != null || p.isPassenger() || p.isSpectator() || wait > 0 ? null : aimed(p);
        if (want > 0 && --want >= 0) for (ZiplineEntity z : ZiplineEntity.near(p.level(), p.position().add(0, 1.8, 0), 2.5)) if (p.getUUID().equals(z.owner()) && z.tickCount < 80) { grab(p, z, true); break; }
        if (on == null) return; if (on.isRemoved() || !p.isAlive() || p.isPassenger() || on.level() != p.level() || wait == 0 && !ZiplineEntity.riding(p)) { on = null; return; }
        boolean jump = p.input.jumping && wait == 0; if (jump || p.input.shiftKeyDown) { release(p, jump); return; } double len = on.length(); Vec3 way = on.way(); float go = p.input.forwardImpulse; if (go != 0) auto = false;
        double side = p.getLookAngle().dot(way) >= 0 ? 1 : -1, to = auto ? .55 : go * side * .55; to -= Math.signum(to) * Math.signum(to) * way.y * .28; /* descer e mais rapido, subir mais lento */ speed = Mth.lerp(to == 0 ? .25 : .14, speed, to); double next = Math.clamp(at + speed, .5, len - .7); if (speed > 0 && next >= len - .7 || speed < 0 && next <= .5) { speed = 0; auto = false; } at = next; // so para na ponta para onde vai
        Vec3 goal = on.at(at).subtract(0, ZiplineEntity.HANG, 0), d = goal.subtract(p.position()); double far = d.length(); if (far > 3) { release(p, false); return; } if (p.horizontalCollision && far > .8) { at = on.along(p.position().add(0, ZiplineEntity.HANG, 0)); speed = 0; auto = false; }
        p.setDeltaMovement(far > .9 ? d.scale(.9 / far) : d); p.resetFallDistance();
    }
    /** Uma mao so no cabo, a direita; o outro braco e as pernas pendem soltos, cada um no seu ritmo. */
    static void pose(Player p, HumanoidModel<?> m, float age) {
        if (!ZiplineEntity.riding(p)) return; float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), go = SuitAnim.l(pt, SuitAnim.of(p).fwdO, SuitAnim.of(p).fwd), a = Mth.sin(age * .11f), b = Mth.sin(age * .11f + 1.3f), c = Mth.sin(age * .085f + 2.1f); m.body.xRot = m.body.yRot = 0;
        m.rightArm.xRot = -Mth.PI - (float) lean(p, pt)[1] * Mth.DEG_TO_RAD * .35f; m.rightArm.yRot = 0; m.rightArm.zRot = .05f; m.leftArm.xRot = .12f + go * .5f + b * .09f; m.leftArm.yRot = 0; m.leftArm.zRot = -.2f - c * .05f; m.rightLeg.xRot = .1f + go * .45f + a * .1f; m.leftLeg.xRot = -.18f + go * .3f + b * .12f; m.rightLeg.yRot = m.leftLeg.yRot = 0; m.rightLeg.zRot = .05f + c * .03f; m.leftLeg.zRot = -.09f + c * .03f; m.head.zRot = 0; m.hat.copyFrom(m.head);
    }
    /** Quanto o corpo inteiro balanca em volta da mao: de lado e para tras do movimento, em graus. */
    private static double[] lean(Player p, float pt) { SuitAnim a = SuitAnim.of(p); float age = p.tickCount + pt; return new double[]{Mth.clamp(SuitAnim.l(pt, a.sideO, a.side) * 48, -30, 30) + Mth.sin(age * .09f) * 3.5 + 3, Mth.clamp(SuitAnim.l(pt, a.fwdO, a.fwd) * 48, -30, 30) + Mth.sin(age * .11f) * 3}; }
    /** Poe a mao direita exatamente no cabo e pendura o resto dela. Falso se o jogador nao esta num. */
    static boolean hang(Player p, PoseStack ps, float pt) {
        if (!ZiplineEntity.riding(p)) return false; double[] k = lean(p, pt); float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot); double reach = Suit.core(p) == SuitType.MK15 ? 2.12 : Suit.core(p) != null ? 1.95 : 1.88; // a garra e mais comprida que uma mao
        ps.translate(0, ZiplineEntity.HANG, 0); ps.mulPose(Axis.YP.rotationDegrees(-yaw)); ps.mulPose(Axis.ZP.rotationDegrees((float) k[0])); ps.mulPose(Axis.XP.rotationDegrees((float) k[1])); ps.translate(.33, -reach, 0); ps.mulPose(Axis.YP.rotationDegrees(yaw)); return true;
    }
    static void overlay(GuiGraphics g, Minecraft mc) { if (mc.player == null || mc.options.hideGui || mc.screen != null || seen == null && on == null) return; Component c = Component.translatable(on != null ? "hud.exoarmors.zip.ride" : "hud.exoarmors.zip.grab", on != null ? mc.options.keyJump.getTranslatedKeyMessage() : mc.options.keyUse.getTranslatedKeyMessage()); if (on != null && Math.abs(speed) > .1) return; int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 30; int w = mc.font.width(c) / 2 + 5; g.fill(x - w, y - 3, x + w, y + 11, 0x90100C08); g.drawCenteredString(mc.font, c, x, y, 0xFFE0A8); }

    /** A roldana correndo no cabo: sobe de tom com a velocidade. */
    private static final class Slide extends AbstractTickableSoundInstance {
        private final LocalPlayer p; Slide(LocalPlayer p) { super(Reg.ZIP_SLIDE.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom()); this.p = p; looping = true; delay = 0; volume = .001f; x = p.getX(); y = p.getY() + 2; z = p.getZ(); } @Override public boolean canStartSilent() { return true; }
        @Override public void tick() { if (on == null || p.isRemoved()) { stop(); return; } float k = (float) Math.min(1, Math.abs(speed) / .6); x = p.getX(); y = p.getY() + 2; z = p.getZ(); volume = Mth.lerp(.3f, volume, k * .6f + .001f); pitch = .7f + k * .7f; }
    }
    static final class Render extends EntityRenderer<ZiplineEntity> {
        private final ModelPart part; private static final ResourceLocation TEX = ExoArmors.id("textures/suit/zipline.png"), GLOW = ExoArmors.id("textures/suit/zipline_glow.png");
        Render(EntityRendererProvider.Context c) { super(c); part = c.bakeLayer(SpecialFx.layer("zipline")); }
        @Override public ResourceLocation getTextureLocation(ZiplineEntity e) { return TEX; }
        @Override public void render(ZiplineEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            Vec3 way = e.way(); float len = (float) e.length() * e.grown(pt), turn = (float) Mth.atan2(way.x, way.z), tilt = (float) -Math.asin(Mth.clamp(way.y, -1, 1)); ps.pushPose(); ps.mulPose(Axis.YP.rotation(turn)); ps.pushPose(); ps.scale(-1, -1, 1); draw(ps, buf, light, "post"); ps.popPose();
            ps.translate(0, ZiplineEntity.POST, 0); ps.mulPose(Axis.XP.rotation(tilt)); int far = LevelRenderer.getLightColor(e.level(), net.minecraft.core.BlockPos.containing(e.b())); int n = Math.max(1, Mth.ceil(len / 4)); for (int i = 0; i < n; i++) { float a = i * len / n, k = len / n; ps.pushPose(); ps.translate(0, 0, a); ps.scale(1, 1, k); draw(ps, buf, i * 2 < n ? light : far, "cable"); ps.popPose(); } // em trechos, para a luz acompanhar
            ps.translate(0, 0, len); ps.scale(-1, -1, 1); draw(ps, buf, far, "hook"); ps.popPose();
        }
        private void draw(PoseStack ps, MultiBufferSource buf, int light, String n) { ModelPart p = part.getChild(n); Meshes.draw(p, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, light, -1); if (!n.equals("cable")) Meshes.glow(p, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1); }
    }
    private ZipClient() {}
}

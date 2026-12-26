package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;

/** O que a DeepSea faz no cliente: voo que embala aos poucos, bolhas nas turbinas e nado de bracos esticados. */
public final class DeepClient {
    private static Vec3 vel = Vec3.ZERO;
    /** Para testes: velocidade do voo, em km/h. */
    public static double kmh() { return vel.length() * 72; }
    static void rest(LocalPlayer p) { vel = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo); if (vel.length() > 1.2) vel = Vec3.ZERO; }
    /** Ate 40 km/h ganha velocidade depressa; dali ate 70, bem mais devagar. So para a frente ela chega la. dash: com o corpo deitado (Ctrl), ela segue o olhar, sem passar do teto. */
    static void fly(LocalPlayer p, boolean dash) {
        double top = ExoConfig.get(ExoConfig.of(SuitType.MK26).flightSpeed), sp = vel.length(); float f = p.input.forwardImpulse, l = p.input.leftImpulse; Vec3 push = Vec3.ZERO; if (p.horizontalCollision) vel = vel.scale(.5);
        if (f == 0 && l == 0) vel = sp < .02 ? Vec3.ZERO : vel.scale(.87); else {
            Vec3 d = Vec3.directionFromRotation(0, p.getYRot()).scale(f).add(Vec3.directionFromRotation(0, p.getYRot() - 90).scale(l)).normalize(); double max = f > 0 ? top : Math.min(top, .28), along = Math.max(0, vel.dot(d)), go = along < Deep.CRUISE ? along + .028 : along + .0045; if (along > max) go = Math.max(max, along - .03); else go = Math.min(max, go);
            vel = (sp < .03 ? d : vel.normalize().lerp(d, .22).normalize()).scale(go); push = d.scale(p.getAbilities().getFlyingSpeed() * (p.isSprinting() ? 2 : 1) * Math.min(1, Math.sqrt(f * f + l * l))); // o jogo soma isto logo depois
        }
        float lift = p.input.jumping ? p.getAbilities().getFlyingSpeed() * 3 : 0; double room = Deep.ceiling() - Deep.height(p, Deep.ceiling() + 8), up = room < 0 ? -Math.min(.35, .05 - room * .05) : Math.min(.2, room * .1); double y = Math.clamp(p.getDeltaMovement().y, -.4, Math.max(-.4, up - lift)), flat = 1; if (dash) { Vec3 look = p.getLookAngle(); flat = Math.max(.15, look.horizontalDistance()); y = Math.min(look.y * vel.length(), up - lift); } p.setDeltaMovement(vel.x * flat - push.x, y, vel.z * flat - push.z); p.resetFallDistance();
    }

    // ------------------------------------------------------------------ nado
    public static boolean swims(LivingEntity e) { return e.isInWater() && (e.isSwimming() || !e.onGround()) && e.position().distanceTo(new Vec3(e.xo, e.yo, e.zo)) > .1; }
    /** No fundo, o jogo deixa o jogador deitado mesmo parado; aqui, soltar as teclas encostado no chao encerra o nado. */
    static void settle(LocalPlayer p) { if (Deep.worn(p) && p.isSwimming() && p.onGround() && Math.abs(p.input.forwardImpulse) < 1e-3 && Math.abs(p.input.leftImpulse) < 1e-3) p.setSprinting(false); }
    /** Onde cada helice esta desenhada agora, no mundo; e dali que as bolhas saem. */
    static void mark(PoseStack ps, ExoSuitModel m, LivingEntity e, SuitAnim a) {
        if (!Meshes.world || Meshes.shadow()) return; Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(); a.propAt = e.level().getGameTime();
        for (int i = 0; i < 2; i++) { String s = i == 0 ? "right" : "left"; ps.pushPose(); m.body.translateAndRotate(ps); for (String n : new String[]{"chest", "pack", s + "_tank", s + "_prop"}) m.p(n).translateAndRotate(ps); var q = ps.last().pose().transformPosition(0, 1.5f / 16, 0, new org.joml.Vector3f()); var d = ps.last().pose().transformDirection(0, 1, 0, new org.joml.Vector3f()).normalize(); a.prop[i] = new Vec3(q.x, q.y, q.z).add(cam); a.wash[i] = new Vec3(d.x, d.y, d.z); ps.popPose(); }
    }
    /** Para testes. */ public static int emitted;
    static void bubbles(LivingEntity e, SuitAnim a) {
        if (!swims(e) || e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return; /* de dentro do capacete elas so atrapalhariam a vista; os outros continuam vendo */ if (e == Minecraft.getInstance().player) emitted++; boolean seen = e.level().getGameTime() - a.propAt < 3; Vec3 look = e.getLookAngle(), side = Vec3.directionFromRotation(0, e.yBodyRot + 90); var r = e.getRandom(); Vec3 go = e.position().subtract(e.xo, e.yo, e.zo);
        for (int i = 0; i < 2; i++) { Vec3 at = seen ? a.prop[i] : e.position().add(0, .35, 0).subtract(look.scale(.45)).add(side.scale(i == 0 ? .17 : -.17)), d = seen ? a.wash[i] : look.scale(-1); for (int k = 0; k < 2; k++) { double t = .7 + (k + r.nextDouble()) / 2; e.level().addParticle(ParticleTypes.BUBBLE, at.x + go.x * t + r.nextGaussian() * .03, at.y + go.y * t + r.nextGaussian() * .03, at.z + go.z * t + r.nextGaussian() * .03, go.x * 3.5 + d.x * .3, go.y * 3.5 + d.y * .3, go.z * 3.5 + d.z * .3); } } // saem com o embalo da armadura e vao ficando para tras
    }
    /** Deitada na agua: os dois bracos esticados para a frente e so os pes batendo. */
    static void pose(Player p, HumanoidModel<?> m, float pt, float age) {
        if (!Deep.worn(p) || !p.isInWater()) return; float k = p.getSwimAmount(pt); if (k < .01f) return; float beat = age * .85f, kick = .05f + .17f * Math.min(1, p.walkAnimation.speed(pt) * 1.6f); m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -Mth.PI); m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, -Mth.PI); m.rightArm.y -= 3.5f * k; m.leftArm.y -= 3.5f * k; m.rightArm.yRot = m.leftArm.yRot = 0; m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, -.14f); m.leftArm.zRot = Mth.lerp(k, m.leftArm.zRot, .14f);
        m.rightLeg.xRot = Mth.lerp(k, m.rightLeg.xRot, Mth.sin(beat) * kick); m.leftLeg.xRot = Mth.lerp(k, m.leftLeg.xRot, -Mth.sin(beat) * kick); m.rightLeg.yRot = m.leftLeg.yRot = 0; m.rightLeg.zRot = Mth.lerp(k, m.rightLeg.zRot, .03f); m.leftLeg.zRot = Mth.lerp(k, m.leftLeg.zRot, -.03f); m.body.yRot = Mth.lerp(k, m.body.yRot, 0);
    }

    // ------------------------------------------------------------------ ar
    /** O jogador ja gasta o proprio folego; uma folga de um segundo, porque o cliente desconta antes de o servidor repor. */
    private static boolean lungs(LocalPlayer p) { return p.getAirSupply() < p.getMaxAirSupply() - 20; }
    /** O mostrador aparece debaixo d'agua e enquanto a reserva se enche. */
    static boolean shows(LocalPlayer p) { SuitState s = Suit.state(p); boolean wet = p.isUnderWater(); return s.airMax != 0 && Suit.at(p, net.minecraft.world.entity.EquipmentSlot.HEAD) != null && !p.isCreative() && !p.isSpectator() && (wet || s.airMax > 0 && s.air > 0); }
    /** Enquanto o capacete da conta, as bolhas do jogo dao lugar ao mostrador do HUD. */
    static void bubblesOff(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) { LocalPlayer p = Minecraft.getInstance().player; if (e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.AIR_LEVEL) && p != null && ExoConfig.get(ExoConfig.HUD_ENABLED) && Hud.Module.AIR.on && !lungs(p) && shows(p)) e.setCanceled(true); }
    private DeepClient() {}
}

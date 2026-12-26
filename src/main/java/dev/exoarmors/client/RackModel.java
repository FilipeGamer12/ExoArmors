package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.item.ExoArmorItem;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Doca MK1: poste, painel com o status e a armadura pendurada, que se abre em portas para o jogador entrar. */
// publico de proposito: mods de desempenho leem getRenderBoundingBox por reflexao; sem acesso, assumem 1 bloco e a doca some ao olhar para cima
public final class RackModel implements BlockEntityRenderer<RackBlockEntity> {
    static final ModelLayerLocation FRAME = new ModelLayerLocation(ExoArmors.id("rack"), "main"), OPEN = new ModelLayerLocation(ExoArmors.id("mk1_open"), "main"), OPEN_MOLE = new ModelLayerLocation(ExoArmors.id("mk15_open"), "main");
    /** A armadura cortada em portas, com as texturas dela, e quanto os bracos giram e se afastam ao abrir. */
    record Shell(ModelPart part, ResourceLocation skin, ResourceLocation glow, float turn, float away) { static Shell of(ModelPart p, String n) { return new Shell(p, ExoArmors.id("textures/suit/" + n + "_open.png"), ExoArmors.id("textures/suit/" + n + "_open_glow.png"), n.equals("mk15") ? 1.7f : 1.35f, n.equals("mk15") ? 3.4f : 2.6f); } }
    private static final ResourceLocation TEX = ExoArmors.id("textures/suit/rack.png"), GLOW = ExoArmors.id("textures/suit/rack_glow.png");
    static final float K = .9375f;
    static final String[][] SHELLS = {{"head"}, {"chest", "right_gauntlet", "left_gauntlet"}, {"waist", "right_thigh", "left_thigh"}, {"right_boot", "left_boot"}};
    private final ModelPart frame; private final Shell suit, mole;
    RackModel(ModelPart frame, ModelPart suit, ModelPart mole) { this.frame = frame; this.suit = Shell.of(suit, "mk1"); this.mole = Shell.of(mole, "mk15"); }

    @Override public void render(RackBlockEntity d, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (d.getLevel() == null) return;
        long now = SuitAnim.now(d.getLevel()); pt = SuitAnim.part(d.getLevel(), pt);
        float t = d.mode == 0 ? 0 : now - d.begun + pt, clock = now % 24000 + pt, open = RackBlockEntity.open(d.mode, t);
        int l = LevelRenderer.getLightColor(d.getLevel(), d.getBlockPos().above());
        boolean power = d.energy.getEnergyStored() > 0;
        ps.pushPose(); ps.translate(.5, 0, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - d.facing().toYRot())); ps.scale(-1, -1, 1);
        boolean any = false; for (int i = 0; i < 4; i++) any |= !d.items.getStackInSlot(i).isEmpty();
        // o traje balanca de leve no gancho; ao ser usado, desce e firma no chao
        float hang = switch (d.mode) { case RackBlockEntity.OPENED -> 1 - Mth.clamp(t / 5, 0, 1); case RackBlockEntity.DRESS -> 0; case RackBlockEntity.UNDRESS -> 0; case RackBlockEntity.CLOSING -> Mth.clamp((t - 18) / 6, 0, 1); default -> 1; }, sway = Mth.sin(clock * .045f) * .012f * hang;
        Meshes.draw(frame, ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), TEX, l, -1);
        if (power) Meshes.glow(frame, ps, buf.getBuffer(RenderType.eyes(GLOW)), GLOW, LightTexture.FULL_BRIGHT, -1);
        if (any) {
            ps.pushPose(); ps.translate(0, -(2 + 1.1f * hang) / 16, -RackBlockEntity.HANG); ps.scale(K, K, K); ps.translate(0, -1.501, 0); ps.mulPose(Axis.ZP.rotation(sway)); ps.mulPose(Axis.XP.rotation(sway * .6f));
            shells(d.kind() == SuitType.MK15 ? mole : suit, i -> !d.items.getStackInSlot(i).isEmpty(), open, ps, buf, l);
            ps.popPose();
        }
        panel(d, ps, buf, power, any, clock);
        ps.popPose();
    }

    /** A armadura abrindo em portas; a mesma da Doca MK1 e da que fica parada no mundo. */
    static void shells(Shell shell, java.util.function.IntPredicate has, float open, PoseStack ps, MultiBufferSource buf, int l) {
        ModelPart suit = shell.part;
        for (int i = 0; i < 4; i++) for (String s : SHELLS[i]) {
            boolean on = has.test(i);
            if (s.equals("head")) { ModelPart m = suit.getChild("head"); m.resetPose(); m.visible = on; m.xRot = -1.15f * open; m.y -= 1.5f * open; continue; }
            for (String side : new String[]{"_l", "_r", "_b"}) {
                ModelPart m = suit.getChild(s + side); m.resetPose(); m.visible = on;
                // pernas abrem primeiro e fecham primeiro; o peito e o ultimo a travar
                float o = Mth.clamp(open * 1.35f - (i == 1 ? 0 : i == 2 ? .12f : .25f), 0, 1); o = o * o * (3 - 2 * o);
                boolean arm = s.endsWith("gauntlet");
                if (!side.equals("_b")) m.yRot = (side.equals("_l") ? -1 : 1) * o * (arm ? shell.turn : i == 3 ? 1.2f : 1.75f);
                if (arm) m.x += (s.startsWith("right") ? -1 : 1) * o * shell.away; // os bracos afastam para dar passagem
            }
        }
        Meshes.draw(suit, ps, buf.getBuffer(RenderType.entityCutoutNoCull(shell.skin)), shell.skin, l, -1);
        Meshes.glow(suit, ps, buf.getBuffer(RenderType.eyes(shell.glow)), shell.glow, LightTexture.FULL_BRIGHT, ExoSuitModel.gray(.55f + .45f * open));
    }
    private void panel(RackBlockEntity d, PoseStack ps, MultiBufferSource buf, boolean power, boolean any, float clock) {
        Font f = Minecraft.getInstance().font;
        ps.pushPose(); ps.translate(-6.2f / 16, -45.3f / 16, 1.88f / 16); ps.scale(.0094f, .0094f, .0094f); // 82 x 41 pixels
        int amber = 0xFFFF9E3C, dim = 0xFF8A5A2A;
        if (!power) text(f, ps, buf, Component.translatable("rack.exoarmors.off").getString(), 0, 16, 0xFF5A4028);
        else {
            long fe = 0, max = 0; int dur = 0, dm = 0, n = 0;
            for (int i = 0; i < 4; i++) { ItemStack s = d.items.getStackInSlot(i); if (s.getItem() instanceof ExoArmorItem a) { fe += ExoArmorItem.energy(s); max += a.capacity(s); dur += s.getMaxDamage() - s.getDamageValue(); dm += s.getMaxDamage(); n++; } }
            text(f, ps, buf, Component.translatable(d.mode == RackBlockEntity.OPENED ? "rack.exoarmors.enter" : d.mode != 0 ? "rack.exoarmors.busy" : any ? d.kind().lang("suit") : "rack.exoarmors.empty").getString(), 0, 0, amber);
            if (any && max > 0) {
                float k = fe / (float) max;
                line(f, ps, buf, "rack.exoarmors.energy", (int) (100 * k) + "%", 11, dim, amber);
                line(f, ps, buf, "rack.exoarmors.integrity", dm == 0 ? "-" : 100 * dur / dm + "%", 21, dim, amber);
                line(f, ps, buf, "rack.exoarmors.pieces", n + "/4", 31, dim, k < 1 && clock % 20 < 10 ? 0xFFFFE0A0 : amber);
            } else line(f, ps, buf, "rack.exoarmors.link", d.linked ? "OK" : "--", 14, dim, amber);
        }
        ps.popPose();
    }
    private static void line(Font f, PoseStack ps, MultiBufferSource buf, String k, String v, int y, int c1, int c2) { text(f, ps, buf, Component.translatable(k).getString(), 0, y, c1); text(f, ps, buf, v, 83 - f.width(v), y, c2); }
    private static void text(Font f, PoseStack ps, MultiBufferSource buf, String s, float x, float y, int c) { f.drawInBatch(s, x, y, c, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT); }

    @Override public AABB getRenderBoundingBox(RackBlockEntity d) { return new AABB(d.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 2.4, 0); }
}

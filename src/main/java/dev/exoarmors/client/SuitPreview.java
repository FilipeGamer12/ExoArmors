package dev.exoarmors.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.SuitType;
import dev.exoarmors.data.Paint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;

/** Desenha uma armadura completa em 3D dentro de uma tela, centrada em (x, y). */
public final class SuitPreview {
    public static void draw(GuiGraphics g, SuitType t, Paint paint, int x, int y, float scale, float angle) {
        PoseStack ps = g.pose();
        ps.pushPose(); ps.translate(x, y, 150); ps.scale(scale, scale, -scale);
        ps.mulPose(Axis.XP.rotationDegrees(-10)); ps.mulPose(Axis.YP.rotationDegrees(angle)); ps.translate(0, -.5, 0);
        Lighting.setupForEntityInInventory();
        ExoSuitModel m = ExoSuitModel.get(t); m.neutral();
        for (int i = 0; i < 4; i++) m.draw(ps, g.bufferSource(), LightTexture.FULL_BRIGHT, i, 1, false, paint);
        g.flush(); Lighting.setupFor3DItems(); ps.popPose();
    }
    /** As pecas de uma vaga da doca, com a pintura de cada uma. */
    public static void stacks(GuiGraphics g, java.util.function.IntFunction<net.minecraft.world.item.ItemStack> at, int x, int y, float scale, float angle) {
        PoseStack ps = g.pose();
        ps.pushPose(); ps.translate(x, y, 150); ps.scale(scale, scale, -scale);
        ps.mulPose(Axis.XP.rotationDegrees(-10)); ps.mulPose(Axis.YP.rotationDegrees(angle)); ps.translate(0, -.5, 0);
        Lighting.setupForEntityInInventory();
        for (int i = 0; i < 4; i++) { var s = at.apply(i); SuitType t = dev.exoarmors.Suit.type(s); if (t == null) continue; ExoSuitModel m = ExoSuitModel.get(t); m.neutral(); m.draw(ps, g.bufferSource(), LightTexture.FULL_BRIGHT, i, 1, false, Paint.of(s)); }
        g.flush(); Lighting.setupFor3DItems(); ps.popPose();
    }
    private SuitPreview() {}
}

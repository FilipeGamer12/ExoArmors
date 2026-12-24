package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Items;

/** Capa do jogador por cima da armadura. */
public final class Capes {
    /** Verdadeiro se a capa ja foi resolvida aqui (escondida ou desenhada). */
    /** Para testes: textura no lugar da do perfil. */ public static net.minecraft.resources.ResourceLocation sample;
    public static boolean render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m, float limb, float amount, float pt, float age) {
        if (Suit.core(p) == null) return false; if (ExoConfig.get(ExoConfig.HIDE_CAPE)) return true; var tex = sample != null ? sample : p.getSkin().capeTexture(); if (tex == null || p.isInvisible() || !p.isModelPartShown(PlayerModelPart.CAPE) || p.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) return true;
        // presa ao tronco do modelo, vale para qualquer pose: agachado, pousando, deitado no impulso
        SuitAnim a = SuitAnim.of(p); float w = SuitAnim.l(pt, a.wingsO, a.wings), b = SuitAnim.l(pt, a.boostO, a.boost), walk = Math.min(1, amount) * (1 - w), wind = Mth.clamp(Math.abs(SuitAnim.l(pt, a.fwdO, a.fwd)) * 40, 0, 26) * w * (1 - b), flutter = Mth.sin(age * (.09f + .5f * b)) * (1.2f + 1.6f * b + walk * 2);
        float back = SuitType.like(Suit.core(p), SuitType.MK1) ? .33f : .27f, up = 6 + walk * 34 + wind + b * 5 + flutter; ps.pushPose(); m.body.translateAndRotate(ps); ps.translate(0, 0, back); ps.mulPose(Axis.XP.rotationDegrees(up)); ps.mulPose(Axis.ZP.rotationDegrees(-SuitAnim.l(pt, a.bankO, a.bank) * .12f + Mth.sin(limb * .6662f) * walk * 3)); ps.mulPose(Axis.YP.rotationDegrees(180)); m.renderCloak(ps, buf.getBuffer(RenderType.entitySolid(tex)), light, OverlayTexture.NO_OVERLAY); ps.popPose(); return true;
    }
    private Capes() {}
}

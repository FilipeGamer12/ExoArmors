package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.exoarmors.*;
import dev.exoarmors.data.Paint;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Manoplas nos golpes em primeira pessoa do playerAnimator, que o Better Combat usa: naquele quadro ele so desenha camadas de item na mao, entao esta se apresenta como uma. */
final class AnimatorArms<T extends net.minecraft.world.entity.player.Player, M extends EntityModel<T> & ArmedModel & HeadedModel> extends PlayerItemInHandLayer<T, M> {
    AnimatorArms(LivingEntityRenderer<T, M> r) { super(r, Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer()); }

    @Override public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float amount, float pt, float age, float yaw, float pitch) {
        SuitType t = FirstPersonMode.isFirstPersonPass() ? Suit.core(e) : null; if (t == null || !ExoConfig.get(ExoConfig.FIRST_PERSON_ARM) || !(getParentModel() instanceof HumanoidModel<?> body)) return;
        ExoSuitModel m = ExoSuitModel.get(t); SuitAnim a = SuitAnim.of(e); ItemStack c = e.getItemBySlot(EquipmentSlot.CHEST); m.rightArm.copyFrom(body.rightArm); m.leftArm.copyFrom(body.leftArm); m.animate(a, pt, age); float glow = ExoSuitLayer.glow(c, age);
        if (!(e instanceof dev.kosmx.playerAnim.impl.IAnimatedPlayer q)) return; var show = q.playerAnimator_getAnimation().getFirstPersonConfiguration(); // a visibilidade do modelo nao serve: a armadura ja esconde o braco da skin
        if (show.isShowRightArm()) m.drawArm(ps, buf, light, true, glow, Paint.of(c)); if (show.isShowLeftArm()) m.drawArm(ps, buf, light, false, glow, Paint.of(c));
    }
}

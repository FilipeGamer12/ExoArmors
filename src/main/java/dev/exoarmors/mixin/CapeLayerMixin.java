package dev.exoarmors.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.exoarmors.client.Capes;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Com a armadura no corpo, a capa some ou passa a seguir as costas do traje. */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private void exoarmors$cape(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float amount, float pt, float age, float yaw, float pitch, CallbackInfo ci) {
        if (Capes.render(ps, buf, light, p, ((RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) (Object) this).getParentModel(), limb, amount, pt, age)) ci.cancel();
    }
}

package dev.exoarmors.mixin;

import dev.exoarmors.client.ClientEvents;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses de voo, disparo e golpe aplicadas ao corpo do jogador; a armadura copia dele. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void exoarmors$pose(LivingEntity e, float limb, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (e instanceof Player p) ClientEvents.pose(p, (HumanoidModel<?>) (Object) this, age, pitch);
    }
}

package dev.exoarmors.mixin;

import dev.exoarmors.Mole;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Com a garra da Toupeira, a parede vale como escada. */
@Mixin(LivingEntity.class)
public abstract class ClimbMixin {
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void exoarmors$claw(CallbackInfoReturnable<Boolean> c) { if (Mole.clings((LivingEntity) (Object) this)) c.setReturnValue(true); }
}

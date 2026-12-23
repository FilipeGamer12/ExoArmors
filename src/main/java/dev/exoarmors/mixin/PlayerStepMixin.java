package dev.exoarmors.mixin;

import dev.exoarmors.SuitSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Com as botas exo o passo do bloco da lugar ao da armadura. */
@Mixin(Player.class)
public abstract class PlayerStepMixin {
    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void exoarmors$step(BlockPos q, BlockState b, CallbackInfo c) { if (SuitSteps.step((Player) (Object) this)) c.cancel(); }
}

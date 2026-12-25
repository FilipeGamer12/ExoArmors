package dev.exoarmors.mixin;

import dev.exoarmors.client.ClientEvents;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No pouso pesado os olhos descem junto com o corpo. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Inject(method = "setup", at = @At("TAIL"))
    private void exoarmors$dip(BlockGetter l, Entity e, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        var s = dev.exoarmors.client.CaseFx.eye(e, detached, pt); if (s != null) { var q = ((Camera) (Object) this).getPosition().add(s); setPosition(q.x, q.y, q.z); }
        float d = ClientEvents.dip(e, detached, pt); if (d <= 0) return;
        var p = ((Camera) (Object) this).getPosition(); setPosition(p.x, p.y - d, p.z);
    }
}

package dev.exoarmors.mixin;

import dev.exoarmors.client.Hud;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The One Probe nao tem evento para isto: quando o mod esta presente, o painel dele e pulado na origem. */
@Pseudo @Mixin(targets = "mcjty.theoneprobe.rendering.OverlayRenderer", remap = false)
public abstract class ProbeMixin {
    @Inject(method = "renderHUD", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exoarmors$hide(CallbackInfo ci) { if (Hud.covers()) ci.cancel(); }
}

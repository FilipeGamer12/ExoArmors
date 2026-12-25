package dev.exoarmors.mixin;

import java.util.List;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** As camadas desenhadas sobre o corpo; na cena da maleta em primeira pessoa so a nossa fica. */
@Mixin(LivingEntityRenderer.class)
public interface LayersAccess {
    @Accessor("layers") List<RenderLayer<?, ?>> exoarmors$layers();
}

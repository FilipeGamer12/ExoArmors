package dev.exoarmors.mixin;

import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Os blocos de um modelo, para pintar um a um. */
@Mixin(ModelPart.class)
public interface ModelPartAccess {
    @Accessor("cubes") List<ModelPart.Cube> exoarmors$cubes();
    @Accessor("children") Map<String, ModelPart> exoarmors$children();
}

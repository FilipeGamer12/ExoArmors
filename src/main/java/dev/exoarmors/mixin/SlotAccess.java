package dev.exoarmors.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lugar de um espaco na tela: a janela da bancada muda de tamanho com o monitor. */
@Mixin(Slot.class)
public interface SlotAccess {
    @Mutable @Accessor("x") void exoarmors$x(int v);
    @Mutable @Accessor("y") void exoarmors$y(int v);
}

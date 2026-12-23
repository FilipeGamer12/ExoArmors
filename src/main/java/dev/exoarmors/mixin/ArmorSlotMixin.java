package dev.exoarmors.mixin;

import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A armadura vestida nao sai pelo inventario, nem no criativo: so na doca ou pela tecla de chamar. */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public abstract class ArmorSlotMixin {
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void exoarmors$locked(Player p, CallbackInfoReturnable<Boolean> c) { if (((Slot) (Object) this).getItem().getItem() instanceof ExoArmorItem) c.setReturnValue(false); }
}

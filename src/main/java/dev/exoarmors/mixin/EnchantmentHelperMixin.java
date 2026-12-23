package dev.exoarmors.mixin;

import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Para o jogo e para as telas de outros mods, a armadura vestida se comporta como presa ao corpo. */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @Inject(method = "has", at = @At("HEAD"), cancellable = true)
    private static void exoarmors$bound(ItemStack s, DataComponentType<?> t, CallbackInfoReturnable<Boolean> c) { if (t == EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE && s.getItem() instanceof ExoArmorItem) c.setReturnValue(true); }
}

package dev.exoarmors.compat;

import dev.exoarmors.*;
import dev.exoarmors.item.ExoArmorItem;
import mekanism.api.radiation.capability.IRadiationShielding;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.*;

/** Blindagem contra radiacao. O conjunto MK3 completo e energizado protege totalmente; o MK2, 60%. */
final class MekanismCompat {
    private static final ItemCapability<IRadiationShielding, Void> SHIELD =
            ItemCapability.createVoid(ResourceLocation.fromNamespaceAndPath("mekanism", "radiation_shielding"), IRadiationShielding.class);

    static void capabilities(RegisterCapabilitiesEvent e) {
        for (var a : Reg.armor()) {
            if (SuitType.like(a.get().suit, SuitType.MK1)) continue;
            double part = switch (a.get().getType()) { case HELMET -> .25; case CHESTPLATE -> .4; case LEGGINGS -> .2; default -> .15; };
            double k = SuitType.like(a.get().suit, SuitType.MK3) ? 1 : a.get().suit == SuitType.MK25 ? .3 : .6;
            e.registerItem(SHIELD, (s, c) -> () -> ExoArmorItem.energy(s) > 0 ? part * k : 0, a.get());
        }
    }
}

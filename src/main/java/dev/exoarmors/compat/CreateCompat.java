package dev.exoarmors.compat;

import com.simibubi.create.content.equipment.goggles.GogglesItem;
import dev.exoarmors.*;
import net.minecraft.world.entity.EquipmentSlot;

/** Capacetes MK2 e MK3 funcionam como os oculos de engenheiro (estresse, velocidade, fluidos). */
final class CreateCompat {
    static void setup() {
        GogglesItem.addIsWearingPredicate(p -> { SuitType t = Suit.at(p, EquipmentSlot.HEAD); return t != null && !SuitType.like(t, SuitType.MK1) && Suit.energy(p) > 0; });
    }
}

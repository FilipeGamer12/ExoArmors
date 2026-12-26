package dev.exoarmors.compat;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import dev.exoarmors.*;
import dev.exoarmors.block.Moved;
import net.minecraft.world.entity.EquipmentSlot;

/** Capacetes MK2 e MK3 funcionam como os oculos de engenheiro (estresse, velocidade, fluidos). */
final class CreateCompat {
    static void setup() {
        BlockMovementChecks.registerAttachedCheck((s, l, p, d) -> Moved.together(l, p, p.relative(d)) ? BlockMovementChecks.CheckResult.SUCCESS : BlockMovementChecks.CheckResult.PASS); // a maquina inteira vai no trem ou no navio
        GogglesItem.addIsWearingPredicate(p -> { SuitType t = Suit.at(p, EquipmentSlot.HEAD); return t != null && !SuitType.like(t, SuitType.MK1) && Suit.energy(p) > 0; });
    }
}

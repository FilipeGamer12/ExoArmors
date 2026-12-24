package dev.exoarmors.compat;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.exoarmors.*;
import java.lang.reflect.Field;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

/** Timeless and Classics Zero: le o calibre de cada bala para a blindagem das armaduras. */
final class TaczCompat {
    /** Fracao do dano que ignora armadura. Acima de 80% a municao e perfurante: na .50 BMG, so com o acessorio encamisado (FMJ). */
    private static final Field PIERCE = field();
    private static Field field() { try { Field f = EntityKineticBullet.class.getDeclaredField("armorIgnore"); f.setAccessible(true); return f; } catch (ReflectiveOperationException | RuntimeException e) { ExoArmors.LOG.warn("TaCZ mudou: a municao perfurante conta como comum", e); return null; } }
    private static Ballistics.Shot shot(EntityKineticBullet b) {
        float ap = 0; try { if (PIERCE != null) ap = PIERCE.getFloat(b); } catch (IllegalAccessException e) { /* conta como comum */ }
        return new Ballistics.Shot(b.getAmmoId(), b.getDamage(b.position()), ap >= .8f);
    }
    static void setup() {
        Ballistics.reader = src -> src.getDirectEntity() instanceof EntityKineticBullet b ? shot(b) : null; // vale para a bala e para a explosao dela
        Ballistics.armed = com.tacz.guns.api.item.IGun::mainHandHoldGun;
        NeoForge.EVENT_BUS.addListener((EntityHurtByGunEvent.Pre e) -> {
            if (e.getHurtEntity() instanceof ServerPlayer p && e.getBullet() instanceof EntityKineticBullet b && Ballistics.stops(p, shot(b), e.getAmount(), b.position().subtract(b.getDeltaMovement()))) e.setCanceled(true);
        });
    }
    private TaczCompat() {}
}

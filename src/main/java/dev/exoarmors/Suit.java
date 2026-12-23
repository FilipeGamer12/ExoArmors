package dev.exoarmors;

import dev.exoarmors.data.SuitState;
import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Consultas sobre o que esta vestido e a energia somada das pecas. */
public final class Suit {
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static SuitType type(ItemStack s) { return s.getItem() instanceof ExoArmorItem a ? a.suit : null; }
    public static SuitType at(LivingEntity e, EquipmentSlot s) { return type(e.getItemBySlot(s)); }
    /** O peitoral e o nucleo: define qual armadura esta ativa. */
    public static SuitType core(LivingEntity e) { return at(e, EquipmentSlot.CHEST); }

    public static boolean wearing(LivingEntity e) {
        for (EquipmentSlot s : SLOTS) if (at(e, s) != null) return true;
        return false;
    }

    public static boolean full(LivingEntity e) {
        SuitType t = core(e);
        if (t == null) return false;
        for (EquipmentSlot s : SLOTS) if (at(e, s) != t) return false;
        return true;
    }

    public static boolean canFly(Player p) {
        SuitType t = core(p);
        return t != null && ExoConfig.get(ExoConfig.of(t).flightSpeed) > 0 && at(p, EquipmentSlot.FEET) == t;
    }

    public static long energy(LivingEntity e) {
        long v = 0;
        for (EquipmentSlot s : SLOTS) if (at(e, s) != null) v += ExoArmorItem.energy(e.getItemBySlot(s));
        return v;
    }

    public static long capacity(LivingEntity e) {
        long v = 0;
        for (EquipmentSlot s : SLOTS) if (e.getItemBySlot(s).getItem() instanceof ExoArmorItem a) v += a.capacity(e.getItemBySlot(s));
        return v;
    }

    /** Gasta energia de qualquer peca vestida. So consome se o total for suficiente. */
    public static boolean drain(Player p, int amount) {
        if (p.isCreative() || amount <= 0) return true;
        if (energy(p) < amount) return false;
        int left = amount;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD}) {
            ItemStack st = p.getItemBySlot(s);
            if (left <= 0 || type(st) == null) continue;
            int have = ExoArmorItem.energy(st), take = Math.min(have, left);
            if (take > 0) { st.set(Reg.ENERGY.get(), have - take); left -= take; }
        }
        return true;
    }

    public static SuitState state(Player p) { return p.getData(Reg.SUIT_STATE); }

    private Suit() {}
}

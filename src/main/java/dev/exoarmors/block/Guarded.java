package dev.exoarmors.block;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;

/** Repasse de um inventario que se fecha para automacao quando a doca esta privada. */
record Guarded(IItemHandler in, Owner owner) implements IItemHandler {
    public int getSlots() { return in.getSlots(); }
    public ItemStack getStackInSlot(int s) { return owner.locked ? ItemStack.EMPTY : in.getStackInSlot(s); }
    public ItemStack insertItem(int s, ItemStack st, boolean sim) { return owner.locked ? st : in.insertItem(s, st, sim); }
    public ItemStack extractItem(int s, int n, boolean sim) { return owner.locked ? ItemStack.EMPTY : in.extractItem(s, n, sim); }
    public int getSlotLimit(int s) { return in.getSlotLimit(s); }
    public boolean isItemValid(int s, ItemStack st) { return !owner.locked && in.isItemValid(s, st); }
}

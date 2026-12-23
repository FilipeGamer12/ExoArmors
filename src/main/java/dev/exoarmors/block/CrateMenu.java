package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;

/** Bau do elevador: as quatro pecas da vaga selecionada. */
public class CrateMenu extends AbstractContainerMenu {
    public final BlockPos pos; private final DockBlockEntity dock;
    public CrateMenu(int id, Inventory inv, BlockPos p) { this(id, inv, p, null); }
    public CrateMenu(int id, Inventory inv, BlockPos p, DockBlockEntity d) {
        super(Reg.CRATE_MENU.get(), id); pos = p; dock = d;
        IItemHandler h = d == null ? new ItemStackHandler(4) : new net.neoforged.neoforge.items.wrapper.RangedWrapper(d.items, d.selected * 4, d.selected * 4 + 4);
        for (int i = 0; i < 4; i++) addSlot(new SlotItemHandler(h, i, 53 + i * 18, 34) { @Override public boolean mayPlace(ItemStack s) { return dock != null && super.mayPlace(s); } });
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 8 + i * 18, 142));
    }
    @Override public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i); if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), old = st.copy();
        if (i < 4 ? !moveItemStackTo(st, 4, slots.size(), true) : !moveItemStackTo(st, 0, 4, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return old;
    }
    @Override public boolean stillValid(Player p) { return p.distanceToSqr(pos.getCenter()) < 64 && p.level().getBlockState(pos).getBlock() instanceof DockBlock && (dock == null || dock.crate); }
}

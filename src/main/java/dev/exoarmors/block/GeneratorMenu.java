package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;

public class GeneratorMenu extends AbstractContainerMenu {
    public final BlockPos pos;
    public final ContainerData data;
    public GeneratorMenu(int id, Inventory inv, BlockPos p) { this(id, inv, p, new ItemStackHandler(1), new SimpleContainerData(3)); }
    public GeneratorMenu(int id, Inventory inv, BlockPos p, IItemHandler h, ContainerData d) {
        super(Reg.GENERATOR_MENU.get(), id);
        pos = p; data = d;
        addSlot(new SlotItemHandler(h, 0, 80, 40));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 8 + i * 18, 142));
        addDataSlots(d);
    }
    @Override public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i);
        if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), old = st.copy();
        if (i == 0 ? !moveItemStackTo(st, 1, slots.size(), true) : !moveItemStackTo(st, 0, 1, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return old;
    }
    @Override public boolean stillValid(Player p) { return p.distanceToSqr(pos.getCenter()) < 64 && p.level().getBlockState(pos).is(Reg.GENERATOR.get()); }
}

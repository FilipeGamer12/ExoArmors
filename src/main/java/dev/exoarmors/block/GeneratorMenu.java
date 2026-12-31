package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.*;

public class GeneratorMenu extends AbstractContainerMenu {
    static final int DATA = 12;
    /** Lugar das vagas de combustivel na tela, por nivel. */
    private static final int[][][] FUEL = {{{23, 29}}, {{14, 29}, {32, 29}}, {{14, 20}, {32, 20}, {23, 38}}, {{14, 20}, {32, 20}, {14, 38}, {32, 38}}};
    public final BlockPos pos; public final int tier; private final ContainerData data; private final GeneratorBlockEntity own;
    public GeneratorMenu(int id, Inventory inv, BlockPos p) { this(id, inv, p, GeneratorBlock.tier(inv.player.level().getBlockState(p)), new ItemStackHandler(4), new ItemStackHandler(1) { @Override public boolean isItemValid(int s, ItemStack st) { var e = st.getCapability(Capabilities.EnergyStorage.ITEM); return e != null && e.canReceive(); } @Override public int getSlotLimit(int s) { return 1; } }, new ItemStackHandler(1) { @Override public boolean isItemValid(int s, ItemStack st) { return GeneratorBlockEntity.muffler(st); } @Override public int getSlotLimit(int s) { return 1; } }, new SimpleContainerData(DATA), null); }
    public GeneratorMenu(int id, Inventory inv, BlockPos p, int tier, IItemHandler fuel, IItemHandler cell, IItemHandler mods, ContainerData d, GeneratorBlockEntity own) {
        super(Reg.GENERATOR_MENU.get(), id);
        pos = p; data = d; this.tier = tier; this.own = own;
        for (int i = 0; i < tier; i++) addSlot(new SlotItemHandler(fuel, i, FUEL[tier - 1][i][0], FUEL[tier - 1][i][1]) { @Override public boolean mayPlace(ItemStack s) { return GeneratorBlockEntity.fuel(s) > 0; } }); addSlot(new SlotItemHandler(cell, 0, tier > 1 ? 14 : 23, 61)); if (tier > 1) addSlot(new SlotItemHandler(mods, 0, 32, 61));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, 20 + i % 9 * 18, 98 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 20 + i * 18, 156));
        addDataSlots(d);
    }
    /** Vagas da propria maquina: combustivel, carga e, do MK2 em diante, o abafador. */
    public int own() { return tier + (tier > 1 ? 2 : 1); }
    private int value(int i) { return data.get(i * 2) & 0xFFFF | data.get(i * 2 + 1) << 16; }
    public int energy() { return value(0); } public int capacity() { return Math.max(1, value(1)); } public int burn() { return value(2); } public int burnMax() { return Math.max(1, value(3)); } public int rate() { return value(4); } public int status() { return value(5); }
    @Override public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i);
        if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), old = st.copy(); int bar = slots.size() - 9, OWN = own();
        if (i < OWN ? !moveItemStackTo(st, OWN, slots.size(), true) : !moveItemStackTo(st, 0, OWN, false) && !(i < bar ? moveItemStackTo(st, bar, slots.size(), false) : moveItemStackTo(st, OWN, bar, false))) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return old;
    }
    @Override public boolean stillValid(Player p) { return p.distanceToSqr(pos.getCenter()) < 64 && (own == null ? p.level().getBlockState(pos).getBlock() instanceof GeneratorBlock : p.level().getBlockEntity(pos) == own); }
}

package dev.exoarmors.data;

import dev.exoarmors.*;
import dev.exoarmors.item.*;
import java.util.*;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** A grade do reator, guardada no peitoral: varetas e celulas. A posicao conta: varetas vizinhas se reforcam e esquentam mais; celula encostada em vareta resfria. */
public final class ReactorGrid {
    public static final int COLS = 9, ROWS = 4, SIZE = COLS * ROWS;
    /** Colunas liberadas: 3, e mais uma por nivel de Tanque. */
    public static int cols(net.minecraft.world.entity.LivingEntity e) { return Math.min(COLS, 2 + Reactor.size(e)); }
    public static NonNullList<ItemStack> of(ItemStack chest) { NonNullList<ItemStack> l = NonNullList.withSize(SIZE, ItemStack.EMPTY); chest.getOrDefault(Reg.REACTOR_ITEMS.get(), ItemContainerContents.EMPTY).copyInto(l); return l; }
    public static void put(ItemStack chest, List<ItemStack> l) { chest.set(Reg.REACTOR_ITEMS.get(), ItemContainerContents.fromItems(l)); }
    public static boolean rod(ItemStack s) { return s.is(Reg.FUEL_ROD.get()); }
    public static boolean coolant(ItemStack s) { return s.is(Reg.COOLANT_CELL.get()); }
    public static boolean fuel(ItemStack s) { return s.is(Reg.FUEL_CELL.get()); }
    public static boolean open(int i, int cols) { return i % COLS < cols; }
    /** O que cabe na grade, conforme o reator instalado. */
    public static boolean fits(ItemStack s, boolean fission) { return fission ? rod(s) || coolant(s) : fuel(s); }
    private static final int[] DX = {1, -1, 0, 0}, DY = {0, 0, 1, -1};
    public static int near(List<ItemStack> l, int i, java.util.function.Predicate<ItemStack> p) { int n = 0, x = i % COLS, y = i / COLS; for (int k = 0; k < 4; k++) { int a = x + DX[k], b = y + DY[k]; if (a >= 0 && a < COLS && b >= 0 && b < ROWS && p.test(l.get(b * COLS + a))) n++; } return n; }
    /** Potencia relativa: 1 por vareta, mais 25% por vareta encostada. */
    public static double units(List<ItemStack> l) { double u = 0; for (int i = 0; i < SIZE; i++) if (rod(l.get(i))) u += 1 + .25 * near(l, i, ReactorGrid::rod); return u; }
    public static int count(List<ItemStack> l, java.util.function.Predicate<ItemStack> p) { int n = 0; for (ItemStack s : l) if (p.test(s)) n++; return n; }
    /** Quanto resta, em media, nas varetas ou celulas da grade: 0 a 1. */
    public static float left(ItemStack chest, boolean fission) { float t = 0; int n = 0; for (ItemStack s : of(chest)) if (fission ? rod(s) : fuel(s)) { n++; t += fission ? FuelRodItem.left(s) / (float) FuelRodItem.full() : CellItem.water(s) / (float) Reactor.WATER; } return n == 0 ? 0 : t / n; }

    /** A grade vista como inventario, para a tela. Le e escreve direto no peitoral vestido. */
    public record Handler(Player player) implements IItemHandlerModifiable {
        private ItemStack chest() { return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST); }
        private boolean fission() { return Modules.of(chest()).levels().containsKey(SuitModule.FISSION); }
        public int getSlots() { return SIZE; }
        public int getSlotLimit(int i) { return 1; }
        public ItemStack getStackInSlot(int i) { return of(chest()).get(i); }
        public boolean isItemValid(int i, ItemStack s) { return open(i, cols(player)) && fits(s, fission()); }
        public void setStackInSlot(int i, ItemStack s) { var l = of(chest()); l.set(i, s); put(chest(), l); }
        public ItemStack insertItem(int i, ItemStack s, boolean sim) { if (s.isEmpty() || !isItemValid(i, s) || !getStackInSlot(i).isEmpty()) return s; if (!sim) setStackInSlot(i, s.copyWithCount(1)); return s.copyWithCount(s.getCount() - 1); }
        public ItemStack extractItem(int i, int n, boolean sim) { ItemStack s = getStackInSlot(i); if (n <= 0 || s.isEmpty()) return ItemStack.EMPTY; if (!sim) setStackInSlot(i, ItemStack.EMPTY); return s; }
    }
    private ReactorGrid() {}
}

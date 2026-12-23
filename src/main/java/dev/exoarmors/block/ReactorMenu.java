package dev.exoarmors.block;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.CellItem;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.items.*;

/** Tela do reator da MK4 vestida: a grade, um bocal para despejar agua no tanque e o inventario. */
public class ReactorMenu extends AbstractContainerMenu {
    public static final int GX = 34, GY = 24, INV = 132, FILL = ReactorGrid.SIZE; private final Player player; private final SimpleContainer nozzle = new SimpleContainer(1);
    public ReactorMenu(int id, Inventory inv) {
        super(Reg.REACTOR_MENU.get(), id); player = inv.player; IItemHandler h = player.level().isClientSide ? new ItemStackHandler(ReactorGrid.SIZE) : new ReactorGrid.Handler(player);
        for (int i = 0; i < ReactorGrid.SIZE; i++) { int k = i; addSlot(new SlotItemHandler(h, i, GX + i % ReactorGrid.COLS * 18, GY + i / ReactorGrid.COLS * 18) {
            @Override public boolean isActive() { return ReactorGrid.open(k, ReactorGrid.cols(player)); }
            @Override public boolean mayPlace(ItemStack s) { return isActive() && ReactorGrid.fits(s, fission()); }
            @Override public int getMaxStackSize() { return 1; } @Override public int getMaxStackSize(ItemStack s) { return 1; } }); }
        addSlot(new Slot(nozzle, 0, 9, GY) { @Override public boolean mayPlace(ItemStack s) { return s.is(Items.WATER_BUCKET) || s.getItem() instanceof CellItem; } });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, GX + c * 18, INV + r * 18)); for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, GX + c * 18, INV + 58));
        addSlot(new Slot(inv, 38, -999, -999) { @Override public boolean isActive() { return false; } @Override public boolean mayPickup(Player p) { return false; } @Override public boolean mayPlace(ItemStack s) { return false; } }); // so para o cliente acompanhar calor, agua e carga do peitoral
    }
    public ItemStack chest() { return player.getItemBySlot(EquipmentSlot.CHEST); }
    public boolean fission() { return Modules.of(chest()).levels().containsKey(SuitModule.FISSION); }
    public static boolean has(Player p) { ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST); return Suit.type(c) == SuitType.MK4 && Modules.of(c).levels().keySet().stream().anyMatch(SuitModule::reactor); }
    @Override public boolean stillValid(Player p) { return has(p); }
    @Override public void removed(Player p) { super.removed(p); if (!p.level().isClientSide) clearContainer(p, nozzle); }
    @Override public void broadcastChanges() { pour(); super.broadcastChanges(); }
    private void pour() {
        if (player.level().isClientSide || !has(player)) return; ItemStack s = nozzle.getItem(0); if (s.isEmpty()) return; Reactor r = Reactor.of(chest()); boolean f = fission(); int cap = (f ? Reactor.COOLANT : Reactor.WATER) * Reactor.size(player), have = f ? r.coolant() : r.water(), n;
        if (s.is(Items.WATER_BUCKET)) { if (cap - have < Math.min(1000, cap)) return; n = Math.min(1000, cap - have); nozzle.setItem(0, new ItemStack(Items.BUCKET)); } else if (s.getItem() instanceof CellItem) { n = Math.min(cap - have, CellItem.water(s)); if (n <= 0) return; CellItem.water(s, CellItem.water(s) - n); } else return;
        chest().set(Reg.REACTOR.get(), f ? r.coolant(have + n) : r.water(have + n)); player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BUCKET_EMPTY, net.minecraft.sounds.SoundSource.PLAYERS, .5f, 1.3f);
    }
    /** 0 reposicao automatica, 1 liga e desliga, 2 surto. */
    @Override public boolean clickMenuButton(Player p, int id) { if (!has(p) || id < 0 || id > 2) return false; chest().set(Reg.REACTOR.get(), Reactor.of(chest()).flip(id == 0 ? Reactor.AUTO : id == 1 ? Reactor.OFF : Reactor.SURGE)); return true; }
    @Override public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i); if (i == slots.size() - 1 || !s.hasItem()) return ItemStack.EMPTY; ItemStack a = s.getItem().copy(), was = a.copy();
        if (i <= FILL) { if (!moveItemStackTo(a, FILL + 1, slots.size() - 1, true)) return ItemStack.EMPTY; }
        else if (ReactorGrid.fits(a, fission())) { for (int k = 0; k < FILL && !a.isEmpty(); k++) { Slot t = slots.get(k); if (!t.hasItem() && t.mayPlace(a)) t.set(a.split(1)); } } // uma por espaco
        else if (!moveItemStackTo(a, FILL, FILL + 1, false)) return ItemStack.EMPTY;
        if (a.getCount() == was.getCount()) return ItemStack.EMPTY; s.setByPlayer(a.isEmpty() ? ItemStack.EMPTY : a); return ItemStack.EMPTY;
    }
}

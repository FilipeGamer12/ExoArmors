package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Tela da doca MK2: sem slots; o conteudo vem sincronizado pelo proprio bloco. */
public class DockMenu extends AbstractContainerMenu {
    public final BlockPos pos;
    public DockMenu(int id, Inventory inv, BlockPos p) { super(Reg.DOCK_MENU.get(), id); pos = p; }
    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) { return p.distanceToSqr(pos.getCenter()) < 64 && p.level().getBlockState(pos).getBlock() instanceof DockBlock; }
}

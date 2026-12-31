package dev.exoarmors.block;

import dev.exoarmors.Reg;
import dev.exoarmors.net.Net;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.items.*;

public class BenchMenu extends AbstractContainerMenu {
    public static final int WIDTH = 380, HEIGHT = 226;
    public final BlockPos pos;
    public final ContainerData data;
    private final BenchBlockEntity be;
    private final Player player;
    /** Cliente: quantidade disponivel de cada item, somando bancada, inventario e redes vizinhas. */
    public final Map<Item, Integer> supply = new HashMap<>();
    /** Cliente: pedidos na fila da bancada. */
    public java.util.List<Net.Step> queue = java.util.List.of(); public final java.util.Set<Item> craftable = new java.util.HashSet<>();
    /** As armaduras das docas ligadas; no servidor, as ultimas enviadas. */
    public Net.Suits suits;
    /** Cliente: os slots so aparecem na aba de armazenamento. */
    public boolean showSlots;
    /** Onde cada espaco fica na janela de tamanho minimo; a tela parte daqui. */
    public final int[][] place; private int timer;

    public BenchMenu(int id, Inventory inv, BlockPos pos) { this(id, inv, pos, null, new ItemStackHandler(BenchBlockEntity.INPUTS + BenchBlockEntity.OUTPUTS), new SimpleContainerData(9)); }
    public BenchMenu(int id, Inventory inv, BenchBlockEntity be) { this(id, inv, be.getBlockPos(), be, be.items, be.sync); }

    private BenchMenu(int id, Inventory inv, BlockPos pos, BenchBlockEntity be, IItemHandler h, ContainerData data) {
        super(Reg.BENCH_MENU.get(), id);
        this.pos = pos; this.be = be; this.data = data; this.player = inv.player;
        for (int i = 0; i < BenchBlockEntity.INPUTS; i++) addSlot(new TabSlot(h, i, 110 + i % 9 * 18, 44 + i / 9 * 18, true));
        for (int i = 0; i < BenchBlockEntity.OUTPUTS; i++) addSlot(new TabSlot(h, BenchBlockEntity.OUTPUT + i, 298 + i % 3 * 18, 44 + i / 3 * 18, false));
        for (int i = 0; i < 27; i++) addSlot(new InvSlot(inv, i + 9, 110 + i % 9 * 18, 116 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new InvSlot(inv, i, 110 + i * 18, 176));
        addDataSlots(data); place = slots.stream().map(s -> new int[]{s.x, s.y}).toArray(int[][]::new);
    }

    private boolean visible() { return !player.level().isClientSide || showSlots; }
    private class TabSlot extends SlotItemHandler {
        final boolean in;
        TabSlot(IItemHandler h, int i, int x, int y, boolean in) { super(h, i, x, y); this.in = in; }
        @Override public boolean mayPlace(ItemStack s) { return in && super.mayPlace(s); }
        @Override public boolean isActive() { return visible(); }
    }
    private class InvSlot extends Slot {
        InvSlot(Inventory c, int i, int x, int y) { super(c, i, x, y); }
        @Override public boolean isActive() { return visible(); }
    }

    public BenchBlockEntity bench() { return be; }
    public int energy() { return (data.get(0) & 0xFFFF) | data.get(1) << 16; }
    public int maxEnergy() { return (data.get(2) & 0xFFFF) | data.get(3) << 16; }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (be != null && player instanceof ServerPlayer sp && (timer++ % 20 == 0 || be.changed)) { be.changed = false; Net.sendSupply(sp, be); Net.Suits s = be.suits(sp); if (!s.same(suits)) { suits = s; net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, s); } }
    }
    @Override public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i);
        if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), old = st.copy();
        int own = BenchBlockEntity.INPUTS + BenchBlockEntity.OUTPUTS;
        if (i < own ? !moveItemStackTo(st, own, slots.size(), true) : !moveItemStackTo(st, 0, BenchBlockEntity.INPUTS, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return old;
    }
    @Override public boolean stillValid(Player p) { return p.distanceToSqr(pos.getCenter()) < 64 && p.level().getBlockState(pos).is(Reg.BENCH.get()); }
}

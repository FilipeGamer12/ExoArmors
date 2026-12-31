package dev.exoarmors.compat;

import appeng.api.AECapabilities;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Uma Interface ME encostada na bancada da acesso a rede inteira. */
record Ae2Source(MEStorage storage, appeng.api.networking.IGrid grid, Player player) implements MaterialSource {
    static MaterialSource find(ServerLevel l, BlockPos p, Direction side, Player pl) {
        MEStorage s = l.getCapability(AECapabilities.ME_STORAGE, p, side);
        return s == null ? null : new Ae2Source(s, ForeignNet.ae(l, p) instanceof appeng.api.networking.IGrid g ? g : null, pl);
    }
    public void collect(Object2IntOpenHashMap<Item> m) {
        for (var e : storage.getAvailableStacks())
            if (e.getKey() instanceof AEItemKey k && k.equals(AEItemKey.of(k.getItem()))) m.addTo(k.getItem(), (int) Math.min(1_000_000, e.getLongValue()));
    }
    public int extract(Item it, int n) { return (int) storage.extract(AEItemKey.of(it), n, Actionable.MODULATE, IActionSource.ofPlayer(player)); }
    /** O calculo do AE2 so enxerga os padroes se souber de que ponto da rede vem o pedido. */
    static appeng.api.networking.crafting.ICraftingSimulationRequester asker(appeng.api.networking.IGrid g, IActionSource who) {
        return new appeng.api.networking.crafting.ICraftingSimulationRequester() { public IActionSource getActionSource() { return who; } public appeng.api.networking.IGridNode getGridNode() { return g.getPivot(); } };
    }
    @Override public void craftable(java.util.Set<Item> among, java.util.Set<Item> into) { if (grid != null) for (Item i : among) if (grid.getCraftingService().isCraftable(AEItemKey.of(i))) into.add(i); }
    /** Todas as CPUs de fabricacao trabalhando: o pedido espera uma vaga em vez de falhar. */
    private boolean busy() { var c = grid.getCraftingService().getCpus(); return !c.isEmpty() && c.stream().allMatch(appeng.api.networking.crafting.ICraftingCPU::isBusy); }
    @Override public java.util.function.Supplier<Boolean> request(ServerLevel l, Item it, int n) {
        if (grid == null || !grid.getCraftingService().isCraftable(AEItemKey.of(it))) return null;
        IActionSource who = IActionSource.ofPlayer(player); java.util.function.Supplier<java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan>> sum = () -> grid.getCraftingService().beginCraftingCalculation(l, asker(grid, who), AEItemKey.of(it), n, appeng.api.networking.crafting.CalculationStrategy.REPORT_MISSING_ITEMS);
        Boolean[] done = {null}; var plan = new Object() { java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan> now = sum.get(); };
        return () -> {
            if (done[0] != null || plan.now != null && !plan.now.isDone()) return done[0]; if (plan.now == null) { if (!busy()) plan.now = sum.get(); return null; }
            try { var p = plan.now.get(); boolean ok = !p.simulation() && grid.getCraftingService().submitJob(p, null, null, false, who).successful(); if (!ok && !p.simulation() && busy()) { plan.now = null; return null; } done[0] = ok; } catch (InterruptedException | java.util.concurrent.ExecutionException x) { done[0] = false; }
            return done[0];
        };
    }
}

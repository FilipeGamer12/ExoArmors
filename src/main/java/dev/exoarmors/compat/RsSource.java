package dev.exoarmors.compat;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Qualquer dispositivo ou cabo do Refined Storage encostado na bancada da acesso a rede. */
record RsSource(StorageNetworkComponent storage, com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent crafting, Player player) implements MaterialSource {
    static MaterialSource find(ServerLevel l, BlockPos p, Direction side, Player pl) {
        var prov = l.getCapability(RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(), p, side);
        if (prov == null) return null;
        for (var c : prov.getContainers()) {
            Network n = c.getNode().getNetwork();
            if (n != null) return new RsSource(n.getComponent(StorageNetworkComponent.class), n.getComponent(com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent.class), pl);
        }
        return null;
    }
    public void collect(Object2IntOpenHashMap<Item> m) {
        for (var r : storage.getAll())
            if (r.resource() instanceof ItemResource i && i.components().isEmpty()) m.addTo(i.item(), (int) Math.min(1_000_000, r.amount()));
    }
    public int extract(Item it, int n) { return (int) storage.extract(new ItemResource(it), n, Action.EXECUTE, new PlayerActor(player)); }
    @Override public void craftable(java.util.Set<Item> among, java.util.Set<Item> into) { var out = crafting.getOutputs(); if (!out.isEmpty()) for (Item i : among) if (out.contains(new ItemResource(i))) into.add(i); }
    @Override public java.util.function.Supplier<Boolean> request(ServerLevel l, Item it, int n) {
        ItemResource r = new ItemResource(it); if (!crafting.getOutputs().contains(r)) return null;
        boolean ok = crafting.ensureTask(r, n, new PlayerActor(player), com.refinedmods.refinedstorage.api.autocrafting.calculation.CancellationToken.NONE) != com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent.EnsureResult.MISSING_RESOURCES; return () -> ok;
    }
}

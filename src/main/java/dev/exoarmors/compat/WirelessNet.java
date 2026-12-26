package dev.exoarmors.compat;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;

/** A rede (AE2 ou Refined Storage) ligada a um terminal sem fio que o jogador carrega, na mochila ou no Curios. */
public interface WirelessNet {
    /** Devolve o que nao coube. */
    ItemStack insert(ItemStack s);
    int extract(Item i, int n);
    String name();

    static WirelessNet of(ServerPlayer p) {
        boolean ae = ModList.get().isLoaded("ae2"), rs = ModList.get().isLoaded("refinedstorage"); if (!ae && !rs) return null;
        List<ItemStack> l = new ArrayList<>(); for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty()) l.add(p.getInventory().getItem(i)); CuriosBridge.each(p, s -> true, (s, q) -> l.add(s));
        for (ItemStack s : l) { WirelessNet n = ae ? Ae.of(p, s) : null; if (n == null && rs) n = Rs.of(p, s); if (n != null) return n; }
        return null;
    }

    final class Ae {
        static WirelessNet of(ServerPlayer p, ItemStack s) {
            if (!(s.getItem() instanceof appeng.items.tools.powered.WirelessTerminalItem w)) return null;
            var g = w.getLinkedGrid(s, p.level(), m -> {}); if (g == null || !w.hasPower(p, 1, s) || !near(g, p)) return null;
            var who = appeng.api.networking.security.IActionSource.ofPlayer(p); var store = g.getStorageService().getInventory();
            return new WirelessNet() {
                public ItemStack insert(ItemStack i) { var k = appeng.api.stacks.AEItemKey.of(i); return k == null ? i : i.copyWithCount(i.getCount() - (int) store.insert(k, i.getCount(), appeng.api.config.Actionable.MODULATE, who)); }
                public int extract(Item i, int n) { return (int) store.extract(appeng.api.stacks.AEItemKey.of(i), n, appeng.api.config.Actionable.MODULATE, who); }
                public String name() { return "ME"; }
            };
        }
        /** Mesma regra do terminal: precisa estar no alcance de um ponto de acesso ligado. */
        private static boolean near(appeng.api.networking.IGrid g, Player p) {
            for (var c : g.getMachineClasses()) if (appeng.api.implementations.blockentities.IWirelessAccessPoint.class.isAssignableFrom(c)) for (Object o : g.getMachines(c)) {
                var a = (appeng.api.implementations.blockentities.IWirelessAccessPoint) o; var at = a.getLocation(); if (a.isActive() && at.getLevel() == p.level() && Ships.distanceSqr(at.getLevel(), at.getPos(), p.position()) <= a.getRange() * a.getRange()) return true;
            }
            return false;
        }
    }
    final class Rs {
        /** O item em si, sem depender do lugar em que esta. */
        private record Here(ItemStack s) implements com.refinedmods.refinedstorage.common.api.support.slotreference.SlotReference {
            public boolean isDisabledSlot(int i) { return false; }
            public Optional<ItemStack> resolve(Player p) { return Optional.of(s); }
            public com.refinedmods.refinedstorage.common.api.support.slotreference.SlotReferenceFactory getFactory() { throw new UnsupportedOperationException(); }
        }
        static WirelessNet of(ServerPlayer p, ItemStack s) {
            var h = com.refinedmods.refinedstorage.common.api.RefinedStorageApi.INSTANCE.getNetworkItemHelper(); if (!h.isBound(s)) return null;
            var n = h.createContext(s, p, new Here(s)).resolveNetwork().orElse(null); if (n == null) return null;
            var store = n.getComponent(com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent.class); var who = new com.refinedmods.refinedstorage.common.api.storage.PlayerActor(p);
            return new WirelessNet() {
                public ItemStack insert(ItemStack i) { return i.copyWithCount(i.getCount() - (int) store.insert(com.refinedmods.refinedstorage.common.support.resource.ItemResource.ofItemStack(i), i.getCount(), com.refinedmods.refinedstorage.api.core.Action.EXECUTE, who)); }
                public int extract(Item i, int k) { return (int) store.extract(new com.refinedmods.refinedstorage.common.support.resource.ItemResource(i), k, com.refinedmods.refinedstorage.api.core.Action.EXECUTE, who); }
                public String name() { return "Refined Storage"; }
            };
        }
    }
}

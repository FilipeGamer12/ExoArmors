package dev.exoarmors.compat;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** De onde a bancada tira ingredientes: inventarios comuns, rede ME (AE2) ou rede do Refined Storage. */
public interface MaterialSource {
    void collect(Object2IntOpenHashMap<Item> into);
    int extract(Item item, int amount);
    /** Itens que a rede sabe fabricar, entre os pedidos. */
    default void craftable(java.util.Set<Item> among, java.util.Set<Item> into) {}
    /** Encomenda a rede; a resposta chega depois: nula enquanto calcula, verdadeira se comecou. Nulo se esta fonte nao fabrica o item. */
    default java.util.function.Supplier<Boolean> request(ServerLevel l, Item it, int n) { return null; }

    /** So itens sem dados proprios contam, para nunca consumir algo encantado, nomeado ou com conteudo. */
    static boolean plain(ItemStack s) { return !s.isEmpty() && s.getComponentsPatch().isEmpty(); }

    static MaterialSource of(IItemHandler h) {
        return new MaterialSource() {
            public void collect(Object2IntOpenHashMap<Item> m) {
                for (int i = 0; i < h.getSlots(); i++) if (plain(h.getStackInSlot(i))) m.addTo(h.getStackInSlot(i).getItem(), h.extractItem(i, h.getStackInSlot(i).getCount(), true).getCount());
            }
            public int extract(Item it, int n) {
                int got = 0;
                for (int i = 0; i < h.getSlots() && got < n; i++) if (h.getStackInSlot(i).is(it) && plain(h.getStackInSlot(i))) got += h.extractItem(i, n - got, false).getCount();
                return got;
            }
        };
    }

    /** own: blocos da propria maquina, que nao contam como vizinhos. */
    static void neighbors(ServerLevel l, BlockPos pos, java.util.Collection<BlockPos> own, Player p, List<MaterialSource> out) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (own.contains(n)) continue;
            MaterialSource net = null;
            if (ModList.get().isLoaded("ae2")) net = Ae2Source.find(l, n, d.getOpposite(), p);
            if (net == null && ModList.get().isLoaded("refinedstorage")) net = RsSource.find(l, n, d.getOpposite(), p);
            if (net == null) {
                IItemHandler h = l.getCapability(Capabilities.ItemHandler.BLOCK, n, d.getOpposite());
                if (h != null) net = of(h);
            }
            if (net != null && out.stream().noneMatch(net::equals)) out.add(net);
        }
    }
}

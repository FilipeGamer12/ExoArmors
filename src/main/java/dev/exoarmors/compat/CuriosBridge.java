package dev.exoarmors.compat;

import java.util.function.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;

/** Itens usados nos espacos do Curios, se ele estiver instalado. */
public final class CuriosBridge {
    private static final boolean LOADED = ModList.get().isLoaded("curios");
    /** Visita cada item aceito, com o jeito de troca-lo. */
    public static void each(Player p, Predicate<ItemStack> which, BiConsumer<ItemStack, Consumer<ItemStack>> f) { if (LOADED) In.each(p, which, f); }
    private static final class In {
        static void each(Player p, Predicate<ItemStack> which, BiConsumer<ItemStack, Consumer<ItemStack>> f) {
            CuriosApi.getCuriosInventory(p).ifPresent(h -> { for (var r : h.findCurios(which)) f.accept(r.stack(), n -> h.setEquippedCurio(r.slotContext().identifier(), r.slotContext().index(), n)); });
        }
    }
    private CuriosBridge() {}
}

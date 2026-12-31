package dev.exoarmors.compat;

import dev.exoarmors.Reg;
import dev.exoarmors.data.SuitModule;
import dev.exoarmors.item.ModuleItem;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** Explicacao do que nao tem receita comum, para os mods que mostram receitas (JEI e EMI). */
final class ItemPages {
    static void each(BiConsumer<ItemStack, List<Component>> out) {
        page(out, "dock", Reg.DOCK.get()); page(out, "kit", Reg.KIT.get()); page(out, "bay", Reg.BAY.get()); page(out, "coupler", Reg.COUPLER.get()); page(out, "rack", Reg.RACK.get()); page(out, "facade", Reg.FACADE.get()); page(out, "server", Reg.SERVER.get()); page(out, "booster", Reg.BOOSTER.get());
        page(out, "fab", Reg.FAB.get(), Reg.FAB_KIT.get()); page(out, "nano_dock", Reg.NANO_DOCK.get(), Reg.NANO_KIT.get()); page(out, "nano_core", Reg.NANO_CORE.get()); page(out, "suitcase", Reg.SUITCASE.get()); page(out, "cells", Reg.COOLANT_CELL.get(), Reg.FUEL_CELL.get()); page(out, "rods", Reg.FUEL_ROD.get()); page(out, "communicator", Reg.COMMUNICATOR.get());
        page(out, "bench", Reg.BENCH.get()); page(out, "collector", Reg.DATA_COLLECTOR.get()); page(out, "cable", Reg.CABLE.get()); page(out, "wrench", Reg.WRENCH.get()); Reg.GENERATORS.forEach(g -> page(out, "generator", g.get())); page(out, "generator_kit", Reg.GENERATOR_KIT2.get(), Reg.GENERATOR_KIT3.get(), Reg.GENERATOR_KIT4.get());
        for (SuitModule m : SuitModule.values()) if (m.available()) {
            List<Component> l = new ArrayList<>(); ModuleItem.describe(m).forEach(c -> l.add(Component.literal(c.getString()))); l.add(Component.translatable("tooltip.exoarmors.module")); out.accept(new ItemStack(Reg.MODULE.get(m).get()), l);
        }
    }
    private static void page(BiConsumer<ItemStack, List<Component>> out, String key, ItemLike... items) { for (ItemLike i : items) out.accept(new ItemStack(i), List.of(Component.translatable("jei.exoarmors." + key))); }
    private ItemPages() {}
}

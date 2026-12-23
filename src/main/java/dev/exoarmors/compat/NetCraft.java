package dev.exoarmors.compat;

import dev.exoarmors.Reg;
import dev.exoarmors.block.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** A Bancada Exo como maquina do auto craft: o Pattern Provider (AE2) ou o Autocrafter (Refined Storage) encostado entrega os itens e recebe o resultado na rede. */
public final class NetCraft {
    private static final boolean AE = ModList.get().isLoaded("ae2"), RS = ModList.get().isLoaded("refinedstorage");

    /** O bloco em p entrega padroes: ele fala direto com a bancada, e nao pelos espacos de estoque dela. */
    public static boolean pushes(Level l, BlockPos p, Direction side) { return AE && Ae.pushes(l, p, side) || RS && Rs.pushes(l, p); }
    /** Devolve o pronto a rede do bloco em p; volta o que ela nao aceitou. */
    public static ItemStack insert(ServerLevel l, BlockPos p, ItemStack s) {
        if (!l.isLoaded(p)) return s; ItemStack r = AE ? Ae.insert(l, p, s) : s; return RS && !r.isEmpty() ? Rs.insert(l, p, r) : r;
    }
    static void capabilities(RegisterCapabilitiesEvent e) { if (AE) Ae.capabilities(e); }
    static void setup() { if (RS) Rs.setup(); }

    private static BenchBlockEntity bench(Level l, BlockPos p) { var s = l.getBlockState(p); return s.getBlock() instanceof BenchBlock && l.getBlockEntity(BenchBlock.base(s, p)) instanceof BenchBlockEntity b ? b : null; }

    private static final class Ae {
        private static final Class<?> HOST = find("appeng.helpers.patternprovider.PatternProviderLogicHost");
        private static Class<?> find(String n) { try { return Class.forName(n); } catch (ClassNotFoundException x) { return null; } }
        static boolean pushes(Level l, BlockPos p, Direction side) {
            var b = l.getBlockEntity(p); if (HOST == null || b == null) return false;
            return HOST.isInstance(b) || b instanceof appeng.api.parts.IPartHost h && HOST.isInstance(h.getPart(side));
        }
        static ItemStack insert(ServerLevel l, BlockPos p, ItemStack s) {
            if (!(ForeignNet.ae(l, p) instanceof appeng.api.networking.IGrid g)) return s;
            long n = g.getStorageService().getInventory().insert(appeng.api.stacks.AEItemKey.of(s), s.getCount(), appeng.api.config.Actionable.MODULATE, appeng.api.networking.security.IActionSource.empty());
            return s.copyWithCount(s.getCount() - (int) n);
        }
        static void capabilities(RegisterCapabilitiesEvent e) {
            e.registerBlock(appeng.api.AECapabilities.CRAFTING_MACHINE, (l, p, st, be, d) -> bench(l, p) == null ? null : new Machine(bench(l, p), p), Reg.BENCH.get());
        }
        private record Machine(BenchBlockEntity bench, BlockPos at) implements appeng.api.implementations.blockentities.ICraftingMachine {
            public appeng.api.implementations.blockentities.PatternContainerGroup getCraftingMachineInfo() { return new appeng.api.implementations.blockentities.PatternContainerGroup(appeng.api.stacks.AEItemKey.of(Reg.BENCH.get()), Reg.BENCH.get().getName(), List.of()); }
            public boolean acceptsPlans() { return true; }
            /** side: lado da bancada em que esta o provedor. */
            public boolean pushPattern(appeng.api.crafting.IPatternDetails d, appeng.api.stacks.KeyCounter[] in, Direction side) {
                if (d.getOutputs().size() != 1 || !(d.getOutputs().get(0).what() instanceof appeng.api.stacks.AEItemKey out)) return false;
                Map<Item, Integer> m = new HashMap<>();
                for (var k : in) for (var e : k) { if (!(e.getKey() instanceof appeng.api.stacks.AEItemKey i) || i.hasComponents() || e.getLongValue() > 10_000) return false; m.merge(i.getItem(), (int) e.getLongValue(), Integer::sum); }
                return bench.accept(m, out.getItem(), (int) Math.min(10_000, d.getOutputs().get(0).amount()), at.relative(side), false);
            }
        }
    }

    private static final class Rs {
        static boolean pushes(Level l, BlockPos p) { return l.getBlockEntity(p) instanceof com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity; }
        static ItemStack insert(ServerLevel l, BlockPos p, ItemStack s) {
            if (!(ForeignNet.rs(l, p) instanceof com.refinedmods.refinedstorage.api.network.Network n)) return s;
            long k = n.getComponent(com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent.class).insert(com.refinedmods.refinedstorage.common.support.resource.ItemResource.ofItemStack(s), s.getCount(), com.refinedmods.refinedstorage.api.core.Action.EXECUTE, com.refinedmods.refinedstorage.api.storage.Actor.EMPTY);
            return s.copyWithCount(s.getCount() - (int) k);
        }
        static void setup() { com.refinedmods.refinedstorage.common.api.RefinedStorageApi.INSTANCE.addPatternProviderExternalPatternSinkFactory(Sink::new); }
        /** pos: bloco onde o Autocrafter entrega; side: a face dele voltada para o Autocrafter. */
        private record Sink(ServerLevel level, BlockPos pos, Direction side) implements com.refinedmods.refinedstorage.common.api.autocrafting.PlatformPatternProviderExternalPatternSink {
            public boolean isEmpty() { var b = bench(level, pos); return b == null || b.queue().isEmpty(); }
            public com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink.Result accept(Collection<com.refinedmods.refinedstorage.api.resource.ResourceAmount> in, com.refinedmods.refinedstorage.api.core.Action a) {
                var b = bench(level, pos); if (b == null) return com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink.Result.SKIPPED;
                Map<Item, Integer> m = new HashMap<>(); boolean ok = true;
                for (var r : in) if (r.resource() instanceof com.refinedmods.refinedstorage.common.support.resource.ItemResource i && i.components().isEmpty() && r.amount() <= 10_000) m.merge(i.item(), (int) r.amount(), Integer::sum); else ok = false;
                return ok && b.accept(m, null, 0, pos.relative(side), a == com.refinedmods.refinedstorage.api.core.Action.SIMULATE) ? com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink.Result.ACCEPTED : com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink.Result.REJECTED;
            }
        }
    }
    private NetCraft() {}
}

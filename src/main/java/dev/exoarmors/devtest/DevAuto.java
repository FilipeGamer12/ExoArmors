package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.screen.BenchScreen;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Bancada como maquina do auto craft e como quem encomenda: AE2 (parte 23) e Refined Storage (24). */
final class DevAuto {
    private static final BlockPos PUSH = BENCH.south(), PORT = BENCH.south().west();
    private static void put(ServerPlayer p, BlockPos b, String id, Direction face) {
        var bl = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); check("existe " + id, bl != net.minecraft.world.level.block.Blocks.AIR); var s = bl.defaultBlockState();
        if (face != null) for (Property<?> q : s.getProperties()) if (q.getValueClass() == Direction.class && q.getPossibleValues().contains(face)) s = with(s, q, face); else if (q instanceof EnumProperty<?> e) for (var v : e.getPossibleValues()) if (((net.minecraft.util.StringRepresentable) v).getSerializedName().equals(face.getSerializedName())) s = with(s, q, v);
        p.level().setBlockAndUpdate(b, s); if (bl.asItem() instanceof BlockItem) bl.setPlacedBy(p.level(), b, s, p, new ItemStack(bl));
    }
    @SuppressWarnings({"unchecked", "rawtypes"}) private static net.minecraft.world.level.block.state.BlockState with(net.minecraft.world.level.block.state.BlockState s, Property q, Object v) { return (net.minecraft.world.level.block.state.BlockState) s.setValue(q, (Comparable) v); }
    private static int plates(ServerPlayer p, boolean ae) { return ae ? Ae.count(p, Reg.REINFORCED_PLATE.get()) : Rs.count(p, Reg.REINFORCED_PLATE.get()); }

    static void run(boolean ae) {
        server(5, p -> {
            Research.of(p).unlocked.addAll(p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()); dev.exoarmors.net.Net.syncData(p); for (BlockPos b : BlockPos.betweenClosed(-3, -60, 5, 3, -58, 9)) if (!b.equals(BENCH)) p.level().removeBlock(b, false);
            if (ae) { put(p, PUSH, "ae2:pattern_provider", null); put(p, PUSH.east(), "ae2:creative_energy_cell", null); put(p, PUSH.east(2), "ae2:drive", null); put(p, PUSH.east(3), "ae2:1k_crafting_storage", null); put(p, PORT, "ae2:interface", null); }
            else { put(p, PUSH, "refinedstorage:autocrafter", Direction.NORTH); put(p, PUSH.east(), "refinedstorage:creative_controller", null); put(p, PUSH.east(2), "refinedstorage:1k_storage_block", null); put(p, PORT, "refinedstorage:cable", null); }
            look(p, 0, -60, 3.4, 0, 12);
        });
        server(50, p -> {
            BenchBlockEntity b = bench(p); b.energy.set(200_000); check("segunda metade no lugar", BenchBlock.whole(p.level(), BENCH, b.getBlockState()));
            check("ninguem abriu: a bancada recusa", !b.accept(Map.of(Items.IRON_INGOT, 3, Items.COAL, 1), Reg.REINFORCED_PLATE.get(), 2, PUSH, true)); p.openMenu(b, BENCH); p.closeContainer();
            check("depois de aberta aceita", b.accept(Map.of(Items.IRON_INGOT, 3, Items.COAL, 1), Reg.REINFORCED_PLATE.get(), 2, PUSH, true)); check("mistura errada nao", !b.accept(Map.of(Items.IRON_INGOT, 4, Items.COAL, 1), Reg.REINFORCED_PLATE.get(), 2, PUSH, true));
            var c = p.serverLevel(); check("o provedor nao enxerga o estoque, os canos sim", c.getCapability(Capabilities.ItemHandler.BLOCK, BENCH, Direction.SOUTH) == null && c.getCapability(Capabilities.ItemHandler.BLOCK, BENCH, Direction.UP) != null);
            List<ItemStack> in = List.of(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.COAL, 1)); ItemStack out = new ItemStack(Reg.REINFORCED_PLATE.get(), 2); if (ae) Ae.setup(p, in, out); else Rs.setup(p, in, out);
        });
        server(20, p -> { for (ItemStack s : List.of(new ItemStack(Items.IRON_INGOT, 48), new ItemStack(Items.COAL, 32), new ItemStack(Reg.SERVO.get(), 4), new ItemStack(Reg.CIRCUIT.get(), 4), new ItemStack(Items.PISTON, 8))) { if (ae) Ae.insert(p, s); else Rs.insert(p, s); } check("rede sem chapas", plates(p, ae) == 0); });
        server(10, p -> { if (ae) { check("ferro na rede: " + Ae.count(p, Items.IRON_INGOT) + ", drive " + p.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, PUSH.east(2), null).getStackInSlot(0) + ", nos " + Ae.grid(p).size(), Ae.count(p, Items.IRON_INGOT) == 48); Ae.request(p, 6); } else check("tarefa criada: " + Rs.request(p, 6), Rs.last); }); if (ae) server(40, Ae::submit);
        server(20, p -> check("a bancada recebeu: " + bench(p).queue().size() + " pedido(s)", !bench(p).queue().isEmpty())); shot(10, "a_montando");
        server(220, p -> { check("6 chapas voltaram para a rede: " + plates(p, ae), plates(p, ae) == 6); boolean empty = true; for (int i = 18; i < 24; i++) empty &= bench(p).items.getStackInSlot(i).isEmpty(); check("nada parado na saida", empty && bench(p).queue().isEmpty()); });
        // ---- a bancada encomenda
        server(5, p -> { ExoConfig.BENCH_AUTO_PARTS.set(false); if (ae) Ae.take(p, Reg.REINFORCED_PLATE.get(), 6); else Rs.take(p, Reg.REINFORCED_PLATE.get(), 6); p.openMenu(bench(p), BENCH); });
        server(5, p -> check("a rede sabe fazer chapas: " + bench(p).craftable(p, Set.of(Reg.REINFORCED_PLATE.get(), Items.DIAMOND)), bench(p).craftable(p, Set.of(Reg.REINFORCED_PLATE.get(), Items.DIAMOND)).equals(Set.of(Reg.REINFORCED_PLATE.get()))));
        at(25, () -> { click(20, 45); }); at(10, () -> { if (mc.screen instanceof BenchScreen s) for (int i = 0; i < 40; i++) { click(100 + 4 + i % 5 * 21 + 8, 22 + 4 + i / 5 * 21 + 8); if (s.selected() != null && s.selected().getPath().endsWith("mk1_boots")) break; } }); shot(25, "b_encomendar");
        server(1, p -> { bench(p).craft(p, ExoArmors.id("assembly/mk1_boots"), 1); check("pedido esperando a rede: " + bench(p).queue(), bench(p).queue().stream().anyMatch(s -> s.jobs() == 0)); }); shot(15, "c_esperando");
        server(420, p -> { boolean ok = false; for (int i = 18; i < 24; i++) ok |= bench(p).items.getStackInSlot(i).getItem() instanceof dev.exoarmors.item.ExoArmorItem; check("botas MK1 prontas, com chapas que a rede fez na propria bancada: " + bench(p).queue(), ok && bench(p).queue().isEmpty()); ExoConfig.BENCH_AUTO_PARTS.set(true); });
        server(5, p -> { p.closeContainer(); BenchBlockEntity b = bench(p); check("pedido da rede em andamento", b.accept(Map.of(Items.IRON_INGOT, 3, Items.COAL, 1), Reg.REINFORCED_PLATE.get(), 2, PUSH, false)); var tag = b.saveWithoutMetadata(p.registryAccess()); BenchBlockEntity q = new BenchBlockEntity(BENCH, b.getBlockState()); q.setLevel(p.level()); q.loadWithComponents(tag, p.registryAccess()); check("sobrevive a salvar, com o que a bancada sabe", q.queue().size() == 1 && q.accept(Map.of(Items.IRON_INGOT, 3, Items.COAL, 1), Reg.REINFORCED_PLATE.get(), 2, PUSH, true)); });
    }

    private static final class Ae {
        private static java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan> plan;
        private static appeng.api.networking.IGrid grid(ServerPlayer p) { return p.serverLevel().getCapability(appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST, PORT, null).getGridNode(Direction.UP).getGrid(); }
        private static appeng.api.storage.MEStorage store(ServerPlayer p) { return grid(p).getStorageService().getInventory(); }
        private static appeng.api.networking.security.IActionSource who(ServerPlayer p) { return appeng.api.networking.security.IActionSource.ofPlayer(p); }
        static int count(ServerPlayer p, Item i) { return (int) store(p).getAvailableStacks().get(appeng.api.stacks.AEItemKey.of(i)); }
        static void insert(ServerPlayer p, ItemStack s) { store(p).insert(appeng.api.stacks.AEItemKey.of(s), s.getCount(), appeng.api.config.Actionable.MODULATE, who(p)); }
        static void take(ServerPlayer p, Item i, int n) { store(p).extract(appeng.api.stacks.AEItemKey.of(i), n, appeng.api.config.Actionable.MODULATE, who(p)); }
        static void setup(ServerPlayer p, List<ItemStack> in, ItemStack out) {
            p.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, PUSH.east(2), null).insertItem(0, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2:item_storage_cell_1k"))), false);
            ItemStack pat = appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(in.stream().map(appeng.api.stacks.GenericStack::fromItemStack).toList(), List.of(appeng.api.stacks.GenericStack.fromItemStack(out)));
            try { Object be = p.level().getBlockEntity(PUSH), logic = be.getClass().getMethod("getLogic").invoke(be), inv = logic.getClass().getMethod("getPatternInv").invoke(logic); inv.getClass().getMethod("setItemDirect", int.class, ItemStack.class).invoke(inv, 0, pat); } catch (ReflectiveOperationException x) { check("padrao no provedor " + x, false); }
        }
        static void request(ServerPlayer p, int n) { var src = who(p); var node = grid(p).getPivot(); plan = grid(p).getCraftingService().beginCraftingCalculation(p.level(), new appeng.api.networking.crafting.ICraftingSimulationRequester() { public appeng.api.networking.security.IActionSource getActionSource() { return src; } public appeng.api.networking.IGridNode getGridNode() { return node; } }, appeng.api.stacks.AEItemKey.of(Reg.REINFORCED_PLATE.get()), n, appeng.api.networking.crafting.CalculationStrategy.REPORT_MISSING_ITEMS); }
        static void submit(ServerPlayer p) { check("calculo pronto", plan.isDone()); if (plan.isDone()) try { check("faltou " + plan.get().missingItems().keySet() + " usa " + plan.get().usedItems().keySet(), plan.get().missingItems().isEmpty()); var r = grid(p).getCraftingService().submitJob(plan.get(), null, null, false, who(p)); check("trabalho aceito pela rede ME " + r.errorCode(), r.successful()); } catch (Exception x) { check("trabalho " + x, false); } }
    }
    private static final class Rs {
        static boolean last;
        private static com.refinedmods.refinedstorage.api.network.Network net(ServerPlayer p) { for (Direction d : Direction.values()) { var h = p.serverLevel().getCapability(com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(), PORT, d); if (h != null) for (var c : h.getContainers()) return c.getNode().getNetwork(); } return null; }
        private static com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent store(ServerPlayer p) { return net(p).getComponent(com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent.class); }
        private static com.refinedmods.refinedstorage.common.support.resource.ItemResource r(Item i) { return new com.refinedmods.refinedstorage.common.support.resource.ItemResource(i); }
        private static com.refinedmods.refinedstorage.api.storage.Actor who(ServerPlayer p) { return new com.refinedmods.refinedstorage.common.api.storage.PlayerActor(p); }
        static int count(ServerPlayer p, Item i) { return (int) store(p).get(r(i)); }
        static void insert(ServerPlayer p, ItemStack s) { store(p).insert(r(s.getItem()), s.getCount(), com.refinedmods.refinedstorage.api.core.Action.EXECUTE, who(p)); }
        static void take(ServerPlayer p, Item i, int n) { store(p).extract(r(i), n, com.refinedmods.refinedstorage.api.core.Action.EXECUTE, who(p)); }
        static String request(ServerPlayer p, int n) { var e = net(p).getComponent(com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent.class).ensureTask(r(Reg.REINFORCED_PLATE.get()), n, who(p), com.refinedmods.refinedstorage.api.autocrafting.calculation.CancellationToken.NONE); last = e == com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent.EnsureResult.TASK_CREATED; return e.name(); }
        static void setup(ServerPlayer p, List<ItemStack> in, ItemStack out) {
            var c = com.refinedmods.refinedstorage.common.content.DataComponents.INSTANCE; ItemStack pat = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("refinedstorage:pattern")));
            pat.set(c.getPatternState(), new com.refinedmods.refinedstorage.common.autocrafting.PatternState(UUID.randomUUID(), com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType.PROCESSING));
            pat.set(c.getProcessingPatternState(), new com.refinedmods.refinedstorage.common.autocrafting.ProcessingPatternState(in.stream().map(s -> Optional.of(new com.refinedmods.refinedstorage.common.autocrafting.ProcessingPatternState.ProcessingIngredient(new com.refinedmods.refinedstorage.api.resource.ResourceAmount(r(s.getItem()), s.getCount()), List.of()))).toList(), List.of(Optional.of(new com.refinedmods.refinedstorage.api.resource.ResourceAmount(r(out.getItem()), out.getCount())))));
            try { Object be = p.level().getBlockEntity(PUSH); var m = be.getClass().getDeclaredMethod("getPatternContainer"); m.setAccessible(true); ((net.minecraft.world.Container) m.invoke(be)).setItem(0, pat); } catch (ReflectiveOperationException x) { check("padrao no autocrafter " + x, false); }
        }
    }
}

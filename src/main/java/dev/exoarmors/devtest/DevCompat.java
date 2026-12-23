package dev.exoarmors.devtest;

import dev.exoarmors.*;
import dev.exoarmors.block.BenchBlockEntity;
import java.util.function.BiConsumer;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Monta redes reais do AE2 e do Refined Storage encostadas na bancada. */
final class DevCompat {
    private static boolean has(String m) { return ModList.get().isLoaded(m); }
    private static void put(ServerPlayer p, BlockPos b, String id) {
        ResourceLocation r = ResourceLocation.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(r)) { ExoArmors.LOG.info("[DEVTEST] FAIL bloco inexistente {}", id); return; }
        p.serverLevel().setBlockAndUpdate(b, BuiltInRegistries.BLOCK.get(r).defaultBlockState());
    }
    static void build(ServerPlayer p, BlockPos b) {
        if (has("ae2")) {
            put(p, b.above(), "ae2:interface"); put(p, b.above(2), "ae2:drive"); put(p, b.above(3), "ae2:creative_energy_cell");
            var h = p.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, b.above(2), null);
            if (h != null) h.insertItem(0, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2:item_storage_cell_1k"))), false);
        }
        if (has("refinedstorage")) { put(p, b.south(), "refinedstorage:creative_controller"); put(p, b.south(2), "refinedstorage:1k_storage_block"); }
    }
    static void fill(ServerPlayer p, BlockPos b) { if (has("ae2")) Ae.fill(p, b); if (has("refinedstorage")) Rs.fill(p, b); }
    // acopladores: bancada e doca nas pontas da mesma rede
    static final BlockPos[] RS = {new BlockPos(0, -60, 5), new BlockPos(6, -60, 6)}, AE = {new BlockPos(0, -59, 6), new BlockPos(5, -59, 5)};
    static void cables(ServerPlayer p) {
        if (has("refinedstorage")) for (int[] c : new int[][]{{0, 5}, {1, 5}, {2, 5}, {3, 5}, {3, 6}, {3, 7}, {3, 8}, {2, 8}, {1, 8}, {4, 8}, {5, 8}, {6, 8}, {6, 7}, {6, 6}}) put(p, new BlockPos(c[0], -60, c[1]), "refinedstorage:cable");
    }
    static void aeCables(ServerPlayer p) {
        if (!has("ae2")) return;
        p.serverLevel().removeBlock(AE[0], false); var item = (appeng.api.parts.IPartItem<?>) BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2:fluix_glass_cable"));
        for (int x = 0; x < 6; x++) appeng.api.parts.PartHelper.setPart(p.serverLevel(), new BlockPos(x, -59, 6), null, p, item);
        appeng.api.parts.PartHelper.setPart(p.serverLevel(), AE[1], null, p, item);
    }
    static void couple(ServerPlayer p, BlockPos[] ends, BiConsumer<String, Boolean> check) {
        for (BlockPos b : ends) {
            ItemStack s = new ItemStack(Reg.COUPLER.get()); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
            p.gameMode.useItemOn(p, p.level(), s, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(b.getCenter(), Direction.UP, b, false));
            check.accept("acoplador instalado em " + BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(b).getBlock()), s.isEmpty() && dev.exoarmors.block.LinkData.get(p.serverLevel()).has(b));
        }
    }
    static void verify(ServerPlayer p, BlockPos b, BenchBlockEntity be, BiConsumer<String, Boolean> check) {
        var s = be.supply(p);
        if (has("ae2")) check.accept("bancada le a rede ME: " + s.getOrDefault(Items.DIAMOND, 0) + " diamantes", s.getOrDefault(Items.DIAMOND, 0) == 40);
        if (has("refinedstorage")) check.accept("bancada le o Refined Storage: " + s.getOrDefault(Items.EMERALD, 0) + " esmeraldas", s.getOrDefault(Items.EMERALD, 0) == 30);
        if (has("create")) check.accept("capacete MK2 vale como oculos do Create", com.simibubi.create.content.equipment.goggles.GogglesItem.isWearingGoggles(p));
        if (has("mekanism")) Mek.verify(p, check);
    }
    private static final class Ae { static void fill(ServerPlayer p, BlockPos b) {
        var m = p.serverLevel().getCapability(appeng.api.AECapabilities.ME_STORAGE, b.above(), Direction.DOWN);
        if (m != null) m.insert(appeng.api.stacks.AEItemKey.of(Items.DIAMOND), 40, appeng.api.config.Actionable.MODULATE, appeng.api.networking.security.IActionSource.ofPlayer(p));
        else ExoArmors.LOG.info("[DEVTEST] FAIL interface ME sem armazenamento");
    } }
    private static final class Rs { static void fill(ServerPlayer p, BlockPos b) {
        var c = p.serverLevel().getCapability(com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(), b.south(), Direction.NORTH);
        if (c == null) { ExoArmors.LOG.info("[DEVTEST] FAIL RS sem provedor"); return; }
        for (var n : c.getContainers()) if (n.getNode().getNetwork() != null) n.getNode().getNetwork().getComponent(com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent.class)
                .insert(new com.refinedmods.refinedstorage.common.support.resource.ItemResource(Items.EMERALD), 30, com.refinedmods.refinedstorage.api.core.Action.EXECUTE, new com.refinedmods.refinedstorage.common.api.storage.PlayerActor(p));
    } }
    private static final class Mek { static void verify(ServerPlayer p, BiConsumer<String, Boolean> check) {
        var cap = net.neoforged.neoforge.capabilities.ItemCapability.createVoid(ResourceLocation.parse("mekanism:radiation_shielding"), mekanism.api.radiation.capability.IRadiationShielding.class);
        double t = 0; for (EquipmentSlot s : Suit.SLOTS) { var c = p.getItemBySlot(s).getCapability(cap); if (c != null) t += c.getRadiationShielding(); }
        check.accept("blindagem de radiacao MK2 = " + t, Math.abs(t - .6) < .01);
    } }
}

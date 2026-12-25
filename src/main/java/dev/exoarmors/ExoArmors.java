package dev.exoarmors;

import dev.exoarmors.compat.Compat;
import dev.exoarmors.data.ResearchNode;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ExoArmors.ID)
public class ExoArmors {
    public static final String ID = "exoarmors";
    public static final Logger LOG = LoggerFactory.getLogger("ExoArmors");

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    public ExoArmors(IEventBus bus, ModContainer container) {
        Legacy.configs(); Reg.register(bus); Compat.construct(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Legacy::world);
        container.registerConfig(ModConfig.Type.SERVER, ExoConfig.SERVER);
        container.registerConfig(ModConfig.Type.CLIENT, ExoConfig.CLIENT);
        bus.addListener(Net::register);
        bus.addListener(this::capabilities);
        bus.addListener((DataPackRegistryEvent.NewRegistry e) -> e.dataPackRegistry(ResearchNode.KEY, ResearchNode.CODEC, ResearchNode.CODEC));
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            Compat.setup();
            // Um ejetor nao pode vestir a MK2 em ninguem: ela so entra pela doca.
            var vanilla = net.minecraft.world.item.ArmorItem.DISPENSE_ITEM_BEHAVIOR; var plain = new net.minecraft.core.dispenser.DefaultDispenseItemBehavior();
            for (var a : Reg.armor()) net.minecraft.world.level.block.DispenserBlock.registerBehavior(a.get(), (src, st) -> a.get().dockOnly() ? plain.dispense(src, st) : vanilla.dispense(src, st));
        }));
    }

    /** Capacidades padrao do NeoForge: e por elas que cabos, canos, funis e redes de outros mods conversam conosco. */
    private void capabilities(RegisterCapabilitiesEvent e) {
        DataComponentType<Integer> comp = Reg.ENERGY.get();
        for (var item : Reg.armor()) {
            e.registerItem(Capabilities.EnergyStorage.ITEM, (s, c) -> {
                ExoArmorItem a = (ExoArmorItem) s.getItem();
                return new ComponentEnergyStorage(s, comp, a.capacity(s), ExoConfig.get(ExoConfig.of(a.suit).chargeRate), 0);
            }, item.get());
        }
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.BENCH_BE.get(), (b, d) -> b.energy);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Reg.BENCH_BE.get(), (b, d) -> b.stock(b.getBlockPos(), d));
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, b, d) -> s.getValue(dev.exoarmors.block.BenchBlock.SIDE) && l.getBlockEntity(dev.exoarmors.block.BenchBlock.base(s, p)) instanceof dev.exoarmors.block.BenchBlockEntity k ? k.energy : null, Reg.BENCH.get());
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (l, p, s, b, d) -> s.getValue(dev.exoarmors.block.BenchBlock.SIDE) && l.getBlockEntity(dev.exoarmors.block.BenchBlock.base(s, p)) instanceof dev.exoarmors.block.BenchBlockEntity k ? k.stock(p, d) : null, Reg.BENCH.get());
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.DOCK_BE.get(), (b, d) -> b.energy);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Reg.DOCK_BE.get(), (b, d) -> b.automation);
        // As bordas da plataforma 3x3 aceitam cabos e canos como se fossem o centro.
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, b, d) -> l.getBlockEntity(dev.exoarmors.block.DockPartBlock.center(s, p)) instanceof dev.exoarmors.block.DockBlockEntity k ? k.energy : null, Reg.DOCK_PART.get(), Reg.NANO_DOCK_PART.get());
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (l, p, s, b, d) -> l.getBlockEntity(dev.exoarmors.block.DockPartBlock.center(s, p)) instanceof dev.exoarmors.block.DockBlockEntity k ? k.automation : null, Reg.DOCK_PART.get(), Reg.NANO_DOCK_PART.get());
        for (var c : new net.neoforged.neoforge.registries.DeferredItem<?>[]{Reg.COOLANT_CELL, Reg.FUEL_CELL}) e.registerItem(Capabilities.FluidHandler.ITEM, (s, x) -> new dev.exoarmors.item.CellItem.Handler(s), c.get());
        e.registerItem(Capabilities.EnergyStorage.ITEM, (s, c) -> new dev.exoarmors.item.NanoCoreItem.Charge(s), Reg.NANO_CORE.get(), Reg.SUITCASE.get());
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.RACK_BE.get(), (b, d) -> b.energy);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Reg.RACK_BE.get(), (b, d) -> b.automation);
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, b, d) -> l instanceof net.minecraft.server.level.ServerLevel sl && (d == null || dev.exoarmors.block.CableBlock.mode(l, p, d) % 2 == 0) ? dev.exoarmors.block.ExoNet.sink(sl, p, d) : null, Reg.CABLE.get());
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.GENERATOR_BE.get(), (b, d) -> b.energy);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Reg.GENERATOR_BE.get(), (b, d) -> b.items);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.SERVER_BE.get(), (b, d) -> b.energy);
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, b, d) -> s.getValue(dev.exoarmors.block.ServerBlock.UPPER) && l.getBlockEntity(p.below()) instanceof dev.exoarmors.block.ServerBlockEntity k ? k.energy : null, Reg.SERVER.get());
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.FAB_BE.get(), (b, d) -> b.energy);
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, b, d) -> (d == null || dev.exoarmors.block.FabPartBlock.port(s)) && l.getBlockEntity(dev.exoarmors.block.FabPartBlock.center(s, p)) instanceof dev.exoarmors.block.FabBlockEntity k ? k.energy : null, Reg.FAB_PART.get());
        Compat.capabilities(e);
    }
}

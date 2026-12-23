package dev.exoarmors.api;

import dev.exoarmors.*;
import dev.exoarmors.data.SuitModule;
import java.util.function.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.registries.*;

/**
 * Porta de entrada para addons. No construtor do seu mod:
 * <pre>
 * ExoAddon exo = ExoAddon.create(container, bus);
 * SuitType FALCON = exo.suit("falcon", SuitType.MK2, s -&gt; s.color(0xFFB020).stats(v -&gt; v.flightSpeed = 1.7));
 * SuitModule REACH = exo.module("reach", m -&gt; m.slots(SuitModule.CHESTPLATE).max(3).attribute(Attributes.BLOCK_INTERACTION_RANGE, Operation.ADD_VALUE));
 * DeferredItem&lt;Item&gt; ALLOY = exo.item("alloy");
 * exo.register();
 * </pre>
 * Receitas da bancada e pesquisas sao arquivos de dados. Guia completo: ADDONS.md.
 */
public final class ExoAddon {
    private final ModContainer mod; private final IEventBus bus; private final DeferredRegister.Items items; private final DeferredRegister<ArmorMaterial> materials;
    private final java.util.List<SuitType> suits = new java.util.ArrayList<>(); private final java.util.List<SuitModule> modules = new java.util.ArrayList<>(); private boolean done;

    private ExoAddon(ModContainer mod, IEventBus bus) { this.mod = mod; this.bus = bus; items = DeferredRegister.createItems(mod.getModId()); materials = DeferredRegister.create(Registries.ARMOR_MATERIAL, mod.getModId()); }
    /** Chame no construtor do mod, com o que o NeoForge entrega nele. */
    public static ExoAddon create(ModContainer mod, IEventBus bus) { return new ExoAddon(mod, bus); }

    /** Cria a armadura e os quatro itens: id_helmet, id_chestplate, id_leggings e id_boots. Tudo que nao for mudado vem da base. */
    public SuitType suit(String id, SuitType base, Consumer<SuitType.Builder> how) { open(); SuitType t = AddonBridge.suit(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(mod.getModId(), id), base, how, items, materials); suits.add(t); return t; }
    /** Cria o upgrade e o item dele: module_id. */
    public SuitModule module(String id, Consumer<SuitModule.Builder> how) { open(); SuitModule m = AddonBridge.module(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(mod.getModId(), id), how, items); modules.add(m); return m; }
    /** Item comum, mostrado na aba do ExoArmors. */
    public DeferredItem<Item> item(String id) { return item(id, Item::new); }
    public <T extends Item> DeferredItem<T> item(String id, Function<Item.Properties, T> how) { open(); DeferredItem<T> i = items.registerItem(id, how); Reg.PARTS.add(i); return i; }

    /** Por ultimo: registra os itens e cria a configuracao, um arquivo com uma secao por armadura e por upgrade. */
    public void register() { open(); done = true; items.register(bus); materials.register(bus); if (!suits.isEmpty() || !modules.isEmpty()) AddonBridge.config(mod, suits, modules); }
    private void open() { if (done) throw new IllegalStateException("register() ja foi chamado em " + mod.getModId()); }
}

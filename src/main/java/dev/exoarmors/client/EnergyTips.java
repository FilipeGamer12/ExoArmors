package dev.exoarmors.client;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** O que cada item gasta, guarda ou produz de energia: uma linha de aviso, e os numeros da configuracao com Shift. */
public final class EnergyTips {
    private static final int COLOR = 0xFFC23C;
    private static MutableComponent t(String k, Object... a) { return Component.translatable("energy.exoarmors." + k, a); }
    private static String n(double v) { return String.format("%,d", Math.round(v)); }
    private static String n(IntValue v) { return n(ExoConfig.get(v)); }

    /** Para testes: como se o Shift estivesse apertado. */
    public static boolean expand; private static boolean open() { return expand || Screen.hasShiftDown(); }

    static void show(ItemTooltipEvent e) {
        List<Component> l = lines(e.getItemStack()); if (l.isEmpty()) return; List<Component> out = e.getToolTip(); int at = out.size(); if (e.getFlags().isAdvanced()) { String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()).toString(); for (int i = 1; i < out.size(); i++) if (out.get(i).getString().equals(id)) { at = i; break; } } // com F3+H, antes do nome interno
        if (!open()) { out.add(at, hold("hint")); return; } out.add(at++, t("title").withColor(COLOR)); for (Component c : l) out.add(at++, Component.literal(" ").append(c).withStyle(ChatFormatting.GRAY));
    }
    private static Component hold(String k) { return t(k, Component.literal("Shift").withColor(COLOR)).withStyle(ChatFormatting.DARK_GRAY); }

    /** Vazio para quem nao mexe com energia. */
    public static List<Component> lines(ItemStack s) {
        List<Component> l = new ArrayList<>(); Item i = s.getItem();
        if (i instanceof ExoArmorItem a) suit(l, a); else if (i instanceof ModuleItem m) module(l, m.module); else if (i == Reg.SUITCASE.get()) { ExoConfig.Suit c = ExoConfig.of(SuitType.MK25); double x = ExoConfig.get(c.energyUse); l.add(t("store.piece", n(c.capacity))); l.add(t("charge", n(c.chargeRate))); l.add(t("case.cell", n(ExoConfig.CASE_CELL))); l.add(t("shot", Component.translatable(ClientEvents.keyId(dev.exoarmors.net.Net.Key.PRIMARY, SuitType.MK25)), n(ExoConfig.get(c.primaryCost) * x))); l.add(t("fly", n(c.hoverCost), n(c.boostCost))); l.add(t("hit", n(ExoConfig.get(c.energyPerDamage) * x))); }
        else if (i == Reg.NANO_CORE.get()) { l.add(t("core")); l.add(t("store.piece", n(ExoConfig.of(SuitType.MK4).capacity))); l.add(t("charge", n(ExoConfig.of(SuitType.MK4).chargeRate))); l.add(t("cloak", n(ExoConfig.CLOAK_COST))); l.add(t("dome", n(ExoConfig.DOME_COST))); l.add(t("repair", n(ExoConfig.REPAIR_COST))); }
        else if (i == Reg.BENCH.get().asItem()) { l.add(t("store", n(ExoConfig.BENCH_CAPACITY))); l.add(t("bench")); l.add(t("bench.docks", n(ExoConfig.CABLE_RATE), Math.round(100 * ExoConfig.get(ExoConfig.BENCH_RESERVE)))); }
        else if (i == Reg.FAB.get().asItem()) { l.add(t("store.tiers", n(ExoConfig.FAB_CAPACITY), n(5.0 * ExoConfig.get(ExoConfig.FAB_CAPACITY)))); l.add(t("fab", n(FabBlockEntity.cost(1)), n(FabBlockEntity.cost(2)))); l.add(t("fab.idle")); }
        else if (i == Reg.SERVER.get().asItem()) { l.add(t("store", n(ExoConfig.SERVER_CAPACITY))); l.add(t("always", n(ExoConfig.SERVER_COST))); for (int k = 1; k <= Signal.MAX; k++) l.add(t("server.boost", k, n(Signal.cost(k, worlds())))); }
        else if (i == Reg.DOCK.get().asItem() || i == Reg.NANO_DOCK.get().asItem()) { l.add(t("store", n(i == Reg.DOCK.get().asItem() ? ExoConfig.DOCK_CAPACITY : ExoConfig.NANO_DOCK_CAPACITY))); l.add(t("dock.charge", n(ExoConfig.DOCK_RATE))); l.add(t("dock.use", n(ExoConfig.DOCK_USE_COST))); l.add(t("dock.repair", n(500))); }
        else if (i == Reg.RACK.get().asItem()) { l.add(t("store", n(ExoConfig.RACK_CAPACITY))); l.add(t("dock.charge", n(ExoConfig.RACK_RATE))); l.add(t("rack.use", n(ExoConfig.RACK_USE_COST))); }
        else if (i == Reg.CABLE.get().asItem()) l.add(t("cable", n(ExoConfig.CABLE_RATE))); else if (i instanceof net.minecraft.world.item.BlockItem q && q.getBlock() instanceof dev.exoarmors.block.GeneratorBlock g) { l.add(t("make", n(ExoConfig.GENERATOR_RATES[g.tier - 1]))); l.add(t("store", n(ExoConfig.GENERATOR_CAPACITIES[g.tier - 1]))); if (g.tier > 1) l.add(t("yield", g.yield())); }
        else if (i == Reg.COMMUNICATOR.get()) l.add(t("communicator")); return l;
    }
    /** Os gastos desta peca, ja com o multiplicador da armadura. */
    private static void suit(List<Component> l, ExoArmorItem a) {
        SuitType k = a.suit; ExoConfig.Suit c = ExoConfig.of(k); double x = ExoConfig.get(c.energyUse); boolean one = SuitType.like(k, SuitType.MK1), three = SuitType.like(k, SuitType.MK3); l.add(t("store.piece", n(c.capacity))); l.add(t("charge", n(c.chargeRate)));
        switch (a.getType()) {
            case HELMET -> { if (!one) l.add(t("vision", n(ExoConfig.get(ExoConfig.NIGHT_VISION_COST) * x))); if (k.tier >= 3) l.add(t("thermal", n(ExoConfig.get(ExoConfig.THERMAL_COST) * x))); }
            case CHESTPLATE -> {
                l.add(t("shot", Component.translatable(ClientEvents.keyId(dev.exoarmors.net.Net.Key.PRIMARY, k)), n(ExoConfig.get(c.primaryCost) * x))); if (k != SuitType.MK25 && k != SuitType.MK36) l.add(t("shot", Component.translatable(ClientEvents.keyId(dev.exoarmors.net.Net.Key.SECONDARY, k)), n(ExoConfig.get(c.secondaryCost) * x)));
                if (three && k != SuitType.MK36) { l.add(t("shot", Component.translatable(ClientEvents.keyId(dev.exoarmors.net.Net.Key.BEAM, k)), n(ExoConfig.get(k.addon() && c.beamCost != null ? c.beamCost : ExoConfig.BEAM3_COST) * x))); l.add(t("shield", n(ExoConfig.get(ExoConfig.SHIELD_COST) * x))); } if (k == SuitType.MK36) l.add(t("shield", n(ExoConfig.get(ExoConfig.SHIELD_COST) * x / (1 + ExoConfig.get(ExoConfig.WORKER_SHIELD))))); l.add(t("hit", n(ExoConfig.get(c.energyPerDamage) * x))); l.add(t("mine", n(ExoConfig.get(ExoConfig.MINE_COST) * x)));
            }
            case BOOTS -> { if (k == SuitType.MK15) { l.add(t("fall", n(30 * x))); break; } if (one) l.add(t("jump", n(ExoConfig.get(ExoConfig.STEAM_JUMP_COST) * x))); else if (c.hoverCost != null) l.add(t("fly", n(c.hoverCost), n(c.boostCost))); l.add(t("fall", n(30 * x))); }
            default -> {}
        }
        l.add(t("shared"));
    }
    private static final Set<SuitModule> USE = Set.of(SuitModule.NUTRITION, SuitModule.FILTER, SuitModule.REGENERATION, SuitModule.REACTIVE, SuitModule.JUMP, SuitModule.MAGNET, SuitModule.SPACE_SHIFT), FIXED = Set.of(SuitModule.JERVIS, SuitModule.HEAT_VISION, SuitModule.SPACE_SHIFT, SuitModule.GRAVITY);
    private static void module(List<Component> l, SuitModule m) {
        int c = ExoConfig.get(m.config().cost); double p = ExoConfig.get(m.config().power); if (m == SuitModule.SOLAR) { l.add(t("module.sun", n(p))); return; } if (m == SuitModule.FISSION || m == SuitModule.FUSION) { l.add(t("make", n(p))); return; }
        if (m == SuitModule.WIRELESS) { l.add(t("module.wireless", n(p))); return; } if (m == SuitModule.BATTERY) { l.add(t("module.battery", Math.round(p * 100))); return; } if (c <= 0) return;
        l.add(!m.key.getNamespace().equals(ExoArmors.ID) ? t("module.addon", n(c)) : USE.contains(m) ? t("module.use." + m.id, n(c)) : t("always.on", n(c)));
        if (FIXED.contains(m)) return; MutableComponent s = Component.empty(); boolean first = true; for (SuitType k : List.of(SuitType.MK1, SuitType.MK2, SuitType.MK3, SuitType.MK4)) if (k.tier >= m.tier) { if (!first) s.append(", "); first = false; double x = ExoConfig.get(ExoConfig.of(k).energyUse); s.append("MK" + k.tier + " ×" + (x == Math.rint(x) ? String.valueOf((long) x) : String.valueOf(x))); } l.add(t("module.times", s)); // cada armadura multiplica
    }

    // ------------------------------------------------------------------ Range Booster
    /** As dimensoes que existem neste mundo; no menu inicial, nenhuma. */
    public static Collection<ResourceKey<Level>> worlds() { var c = Minecraft.getInstance().getConnection(); return c == null ? List.of() : c.levels(); }
    private static boolean mod(String id) { return net.neoforged.fml.ModList.get().isLoaded(id); }
    /** O alcance com n instalados, falando so dos mods presentes. */
    public static Component covers(int n) { String s = n >= 3 ? "3" : n == 2 ? "2" + (mod("aether") ? ".aether" : "") + (mod("ad_astra") ? ".space" : "") : "1" + (mod("ad_astra") ? ".space" : ""); return t("booster." + s); }
    public static void booster(List<Component> l) {
        var all = worlds(); l.add(t("booster.where", Signal.MAX).withStyle(ChatFormatting.GRAY)); l.add(t("booster.0", n(ExoConfig.JERVIS_RANGE)).withStyle(ChatFormatting.DARK_GRAY));
        for (int k = 1; k <= Signal.MAX; k++) { l.add(Component.literal(k + ": ").withColor(0x46D6C4).append(covers(k).copy().withStyle(ChatFormatting.WHITE))); l.add(Component.literal("    ").append(t("more", n(Signal.cost(k, all)))).withColor(COLOR)); }
        if (!open()) { l.add(hold("booster.hint")); return; }
        l.add(t("booster.why").withColor(COLOR)); for (int k = 1; k <= Signal.MAX; k++) l.add(Component.literal(" ").append(t("booster.sum", k, n(Signal.base(k)), x(Signal.tech()), x(Signal.reach(k, all)), n(Signal.cost(k, all)))).withStyle(ChatFormatting.GRAY));
        l.add(Component.literal(" ").append(t("booster.tech")).withStyle(ChatFormatting.DARK_GRAY)); l.add(Component.literal(" ").append(t("booster.dims")).withStyle(ChatFormatting.DARK_GRAY)); l.add(Component.literal(" ").append(t("booster.low")).withStyle(ChatFormatting.DARK_GRAY));
    }
    private static String x(double v) { return "×" + (v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0$", "")); }
    private EnergyTips() {}
}

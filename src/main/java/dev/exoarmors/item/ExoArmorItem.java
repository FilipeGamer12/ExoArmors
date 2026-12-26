package dev.exoarmors.item;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class ExoArmorItem extends ArmorItem {
    public final SuitType suit;

    public ExoArmorItem(SuitType suit, Holder<ArmorMaterial> mat, Type type, Properties p) {
        super(mat, type, p);
        this.suit = suit;
    }

    public static int energy(ItemStack s) { return s.getOrDefault(Reg.ENERGY.get(), 0); }
    /** Capacidade de fabrica, sem modulos. */
    public int capacity() { return ExoConfig.get(ExoConfig.of(suit).capacity); }
    public int capacity(ItemStack s) {
        int n = Modules.of(s).on(SuitModule.BATTERY) && ExoConfig.get(SuitModule.BATTERY.config().enabled) ? Modules.of(s).level(SuitModule.BATTERY) : 0;
        return n == 0 ? capacity() : (int) Math.min(Integer.MAX_VALUE, capacity() * (1 + SuitModule.BATTERY.force(n)));
    }

    /** Com energia, o gerador interno absorve o desgaste. */
    @Override public <T extends LivingEntity> int damageItem(ItemStack s, int amount, T e, Consumer<Item> onBroken) {
        int cost = (int) (amount * 40 * ExoConfig.get(ExoConfig.of(suit).energyUse)), have = energy(s);
        if (have >= cost) { s.set(Reg.ENERGY.get(), have - cost); return 0; }
        return suit == SuitType.MK25 ? Math.clamp(s.getMaxDamage() - 1 - s.getDamageValue(), 0, amount) : amount; // a maleta nunca perde uma peca: no limite ela se fecha
    }

    public boolean dockOnly() { return suit == SuitType.MK25 || (suit == SuitType.MK2 || suit == SuitType.MK26) && ExoConfig.get(ExoConfig.MK2_DOCK_ONLY) || SuitType.steam(suit) && ExoConfig.get(ExoConfig.MK1_DOCK_ONLY); }
    @Override public boolean canEquip(ItemStack s, net.minecraft.world.entity.EquipmentSlot slot, LivingEntity e) { return super.canEquip(s, slot, e) && !((dockOnly() || !suit.enabled()) && e instanceof net.minecraft.world.entity.player.Player); }
    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level l, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand h) {
        if (!dockOnly()) return super.use(l, p, h);
        if (l.isClientSide) p.displayClientMessage(Component.translatable("message.exoarmors.fail.dock_only" + (SuitType.steam(suit) ? ".mk1" : "")).withColor(0xFF6B5A), true);
        return net.minecraft.world.InteractionResultHolder.fail(p.getItemInHand(h));
    }

    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * Math.min(1f, energy(s) / (float) capacity(s))); }
    @Override public int getBarColor(ItemStack s) { return Paint.of(s).light(); }

    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.exoarmors.energy", String.format("%,d", energy(s)), String.format("%,d", capacity(s))).withColor(suit.color));
        t.add(Component.translatableWithFallback(suit.lang("tooltip") + "." + getType().getName(), suit.title().getString()).withStyle(ChatFormatting.GRAY));
        if (getType() == Type.CHESTPLATE) t.add(Component.translatable("tooltip.exoarmors.punch", String.format("%.0f", ExoConfig.get(ExoConfig.of(suit).punch))).withStyle(ChatFormatting.GRAY));
        if (getType() == Type.CHESTPLATE && Ballistics.reader != null && !Ballistics.label(suit).isEmpty()) t.add(Component.translatable("tooltip.exoarmors.bulletproof", Ballistics.label(suit)).withStyle(ChatFormatting.GRAY));
        Modules m = Modules.of(s);
        for (SuitModule k : m.list()) t.add(Component.literal(" + ").append(k.title()).append(k.max > 1 ? " " + m.level(k) : "").withColor(m.on(k) ? k.color : 0x55606C));
        t.add(Component.translatable(SuitType.like(suit, SuitType.MK1) ? "tooltip.exoarmors.off.mk1" : suit == SuitType.MK25 ? "tooltip.exoarmors.off.case" : ExoConfig.get(ExoConfig.of(suit).callable) ? "tooltip.exoarmors.off.call" : "tooltip.exoarmors.off.dock", Component.keybind("key.exoarmors.call")).withStyle(ChatFormatting.DARK_GRAY));
        if (favorite(s)) t.add(Component.translatable("tooltip.exoarmors.favorite").withColor(0xFFD24A));
        if (dockOnly() && suit != SuitType.MK25) t.add(Component.translatable("tooltip.exoarmors.dock_only" + (SuitType.steam(suit) ? ".mk1" : "")).withStyle(ChatFormatting.GOLD));
        t.add(Component.translatable("tooltip.exoarmors.integrity", 100 - s.getDamageValue() * 100 / Math.max(1, s.getMaxDamage())).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static boolean favorite(ItemStack s) { return s.getOrDefault(Reg.FAVORITE.get(), false); }
    public static int charge(ItemStack s, int amount, boolean simulate) {
        IEnergyStorage e = s.getCapability(Capabilities.EnergyStorage.ITEM);
        return e == null ? 0 : e.receiveEnergy(amount, simulate);
    }
}

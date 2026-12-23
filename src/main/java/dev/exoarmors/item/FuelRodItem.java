package dev.exoarmors.item;

import dev.exoarmors.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Vareta do reator de fissao. Inteira empilha; em uso, guarda quanto ainda queima. */
public class FuelRodItem extends Item {
    public FuelRodItem(Properties p) { super(p); }
    public static int full() { return ExoConfig.get(ExoConfig.ROD_TICKS); }
    public static int left(ItemStack s) { return Math.min(full(), s.getOrDefault(Reg.ROD_LEFT.get(), full())); }
    /** Queima; devolve a vareta que sobrou, vazia se acabou. */
    public static ItemStack burn(ItemStack s, int ticks) { int n = left(s) - ticks; if (n <= 0) return ItemStack.EMPTY; ItemStack o = s.copyWithCount(1); o.set(Reg.ROD_LEFT.get(), n); return o; }
    @Override public boolean isBarVisible(ItemStack s) { return s.has(Reg.ROD_LEFT.get()); }
    @Override public int getBarWidth(ItemStack s) { return Math.max(1, Math.round(13f * left(s) / full())); }
    @Override public int getBarColor(ItemStack s) { return 0x9BE84A; }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors.fuel_rod").withStyle(ChatFormatting.GRAY)); int n = left(s) / 20; t.add(Component.translatable("tooltip.exoarmors.rod_left", n / 60, String.format("%02d", n % 60)).withColor(0x9BE84A)); }
}

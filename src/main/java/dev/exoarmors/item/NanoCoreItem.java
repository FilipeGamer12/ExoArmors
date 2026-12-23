package dev.exoarmors.item;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** A MK4 dobrada dentro de um item. Funciona na mochila, na barra ou num espaco do Curios. */
public class NanoCoreItem extends Item {
    public NanoCoreItem(Properties p) { super(p); }
    public static ItemStack charged() {
        ItemStack c = new ItemStack(Reg.NANO_CORE.get()); NanoStore s = NanoStore.of(c); for (int i = 0; i < 4; i++) { ItemStack p = s.piece(i); p.set(Reg.ENERGY.get(), ((ExoArmorItem) p.getItem()).capacity(p)); s = s.with(i, p, ItemStack.EMPTY); }
        s.put(c); return c;
    }
    public static long energy(ItemStack c, boolean max) { NanoStore s = NanoStore.of(c); long n = 0; for (int i = 0; i < 4; i++) if (s.peek(i).getItem() instanceof ExoArmorItem a) n += max ? a.capacity(s.peek(i)) : ExoArmorItem.energy(s.peek(i)); return n; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        if (p instanceof ServerPlayer sp) { if (Suit.core(sp) == SuitType.MK4) NanoServer.retract(sp, false); else NanoServer.deploy(sp, false); }
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
    }
    @Override public boolean isBarVisible(ItemStack s) { return NanoStore.of(s).count() > 0; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * energy(s, false) / Math.max(1, energy(s, true))); }
    @Override public int getBarColor(ItemStack s) { return Paint.of(NanoStore.of(s).peek(1)).light(); }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slot) { return slot || !a.is(b.getItem()); }
    @Override public void appendHoverText(ItemStack c, TooltipContext x, List<Component> t, TooltipFlag f) {
        NanoStore s = NanoStore.of(c); int n = s.count();
        if (n == 0) t.add(Component.translatable("tooltip.exoarmors.core.out").withStyle(ChatFormatting.GRAY));
        else { t.add(Component.translatable("tooltip.exoarmors.energy", String.format("%,d", energy(c, false)), String.format("%,d", energy(c, true))).withColor(SuitType.MK4.color)); if (n < 4) t.add(Component.translatable("tooltip.exoarmors.core.pieces", n).withStyle(ChatFormatting.GRAY)); }
        for (int i = 0; i < 4; i++) { Modules m = Modules.of(s.peek(i)); for (SuitModule k : m.list()) t.add(Component.literal(" + ").append(k.title()).append(k.max > 1 ? " " + m.level(k) : "").withColor(m.on(k) ? k.color : 0x55606C)); }
        t.add(Component.translatable("tooltip.exoarmors.core", Component.keybind("key.exoarmors.call")).withStyle(ChatFormatting.DARK_GRAY));
    }
    /** Recarrega as pecas guardadas em qualquer carregador de itens. */
    public record Charge(ItemStack core) implements IEnergyStorage {
        public int receiveEnergy(int max, boolean sim) {
            NanoStore s = NanoStore.of(core); int left = max;
            for (int i = 0; i < 4 && left > 0; i++) { ItemStack p = s.piece(i); int n = ExoArmorItem.charge(p, left, sim); if (n > 0) { left -= n; if (!sim) s = s.with(i, p, s.stash(i)); } }
            if (!sim && left < max) s.put(core); return max - left;
        }
        public int extractEnergy(int max, boolean sim) { return 0; }
        public int getEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, energy(core, false)); }
        public int getMaxEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, energy(core, true)); }
        public boolean canExtract() { return false; }
        public boolean canReceive() { return NanoStore.of(core).count() > 0; }
    }
}

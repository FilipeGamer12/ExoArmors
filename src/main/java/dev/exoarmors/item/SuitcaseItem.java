package dev.exoarmors.item;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** A MK2.5 dobrada dentro de uma maleta. */
public class SuitcaseItem extends Item {
    public SuitcaseItem(Properties p) { super(p); }
    public static ItemStack charged() { ItemStack c = new ItemStack(Reg.SUITCASE.get()); NanoStore s = NanoStore.of(c); for (int i = 0; i < 4; i++) { ItemStack q = s.piece(i); q.set(Reg.ENERGY.get(), ((ExoArmorItem) q.getItem()).capacity(q)); s = s.with(i, q, ItemStack.EMPTY); } s.put(c); return c; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        if (p instanceof ServerPlayer sp) { CaseServer.deploy(sp, CaseServer.GROUND); return InteractionResultHolder.consume(p.getItemInHand(h)); } // a maleta sai da mao: vale o que ficou nela
        return InteractionResultHolder.consume(p.getItemInHand(h));
    }
    /** No inventario, botao direito com uma Celula Ionica na maleta. */
    @Override public boolean overrideOtherStackedOnMe(ItemStack c, ItemStack other, Slot slot, ClickAction a, Player p, SlotAccess held) {
        if (a != ClickAction.SECONDARY || !other.is(Reg.ION_CELL.get()) || !slot.allowModification(p)) return false;
        if (CaseServer.feed(c)) { other.shrink(1); p.playSound(Reg.LOCK.get(), .5f, 1.6f); } return true;
    }
    @Override public boolean canFitInsideContainerItems() { return true; }
    @Override public void onDestroyed(net.minecraft.world.entity.item.ItemEntity e) {}
    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * NanoCoreItem.energy(s, false) / Math.max(1, NanoCoreItem.energy(s, true))); }
    @Override public int getBarColor(ItemStack s) { return Paint.of(NanoStore.of(s).peek(1)).light(); }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slot) { return slot || !a.is(b.getItem()); }
    @Override public void appendHoverText(ItemStack c, TooltipContext x, List<Component> t, TooltipFlag f) {
        NanoStore s = NanoStore.of(c); int n = s.count(), worst = 100; for (int i = 0; i < 4; i++) { ItemStack q = s.peek(i); if (!q.isEmpty()) worst = Math.min(worst, 100 - q.getDamageValue() * 100 / Math.max(1, q.getMaxDamage())); }
        t.add(Component.translatable("tooltip.exoarmors.energy", String.format("%,d", NanoCoreItem.energy(c, false)), String.format("%,d", NanoCoreItem.energy(c, true))).withColor(SuitType.MK25.color));
        if (n < 4) t.add(Component.translatable("tooltip.exoarmors.core.pieces", n).withColor(0xFF9A5C)); t.add(Component.translatable("tooltip.exoarmors.suitcase").withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < 4; i++) { Modules m = Modules.of(s.peek(i)); for (SuitModule k : m.list()) t.add(Component.literal(" + ").append(k.title()).append(k.max > 1 ? " " + m.level(k) : "").withColor(m.on(k) ? k.color : 0x55606C)); }
        t.add(Component.translatable("tooltip.exoarmors.suitcase.use", Component.keybind("key.use"), Component.keybind("key.exoarmors.call")).withStyle(ChatFormatting.DARK_GRAY)); t.add(Component.translatable("tooltip.exoarmors.suitcase.cell").withStyle(ChatFormatting.DARK_GRAY));
        t.add(Component.translatable("tooltip.exoarmors.integrity", worst).withStyle(ChatFormatting.DARK_GRAY));
    }
}

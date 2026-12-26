package dev.exoarmors.item;

import dev.exoarmors.*;
import dev.exoarmors.compat.CuriosBridge;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** O Jervis no ouvido, sem armadura. Vai na cabeca ou no espaco Ouvido do Curios. */
public class CommunicatorItem extends Item implements Equipable {
    public CommunicatorItem(Properties p) { super(p); }
    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }
    @Override public Holder<SoundEvent> getEquipSound() { return SoundEvents.ARMOR_EQUIP_GENERIC; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { return swapWithEquipmentSlot(this, l, p, h); }
    /** Na cabeca ou no Curios. Com um capacete exo por cima, basta estar na mochila: ele se encaixa por dentro. */
    public static boolean worn(Player p) {
        if (p.getItemBySlot(EquipmentSlot.HEAD).is(Reg.COMMUNICATOR.get()) || curio(p)) return true;
        return Suit.at(p, EquipmentSlot.HEAD) != null && (p.getInventory().hasAnyMatching(CommunicatorItem::holds) || core(p));
    }
    /** O servidor do Comunicador em uso; nulo se ele nao foi vinculado a nenhum. */
    public static GlobalPos link(Player p) {
        GlobalPos[] f = {of(p.getItemBySlot(EquipmentSlot.HEAD))}; CuriosBridge.each(p, CommunicatorItem::holds, (s, q) -> { if (f[0] == null) f[0] = of(s); });
        if (f[0] == null && Suit.at(p, EquipmentSlot.HEAD) != null) for (int i = 0; i < p.getInventory().getContainerSize() && f[0] == null; i++) f[0] = of(p.getInventory().getItem(i)); return f[0];
    }
    /** O servidor pode ter sido levado inteiro para outro lugar: anota no proprio item onde ele esta agora. */
    public static void follow(net.minecraft.server.level.ServerPlayer p) { java.util.function.Consumer<ItemStack> f = s -> { GlobalPos g = s.get(Reg.SERVER_LINK.get()), now = dev.exoarmors.block.Moved.now(p.server, g); if (g != null && !g.equals(now)) s.set(Reg.SERVER_LINK.get(), now); }; for (int i = 0; i < p.getInventory().getContainerSize(); i++) f.accept(p.getInventory().getItem(i)); CuriosBridge.each(p, s -> s.is(Reg.COMMUNICATOR.get()), (s, q) -> f.accept(s)); }
    private static GlobalPos of(ItemStack s) { return s.is(Reg.COMMUNICATOR.get()) ? s.get(Reg.SERVER_LINK.get()) : s.isEmpty() ? null : of(stashed(s)); }
    /** O que o Nucleo Nano ou a maleta guardou da cabeca do jogador; nulo se nada. */
    private static ItemStack stashed(ItemStack s) { ItemStack c = s.is(Reg.NANO_CORE.get()) ? s : s.has(Reg.CASE.get()) ? dev.exoarmors.CaseServer.kept(s) : ItemStack.EMPTY; return c.isEmpty() || !c.has(Reg.NANO_STORE.get()) ? ItemStack.EMPTY : dev.exoarmors.data.NanoStore.of(c).stash(0); }
    /** Ele mesmo, ou um Nucleo Nano que o guardou ao vestir a MK4. */
    private static boolean holds(ItemStack s) { return s.is(Reg.COMMUNICATOR.get()) || stashed(s).is(Reg.COMMUNICATOR.get()); }
    private static boolean core(Player p) { boolean[] f = {false}; CuriosBridge.each(p, CommunicatorItem::holds, (s, q) -> f[0] = true); return f[0]; }
    public static boolean curio(Player p) { boolean[] f = {false}; CuriosBridge.each(p, s -> s.is(Reg.COMMUNICATOR.get()), (s, q) -> f[0] = true); return f[0]; }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors.communicator").withStyle(ChatFormatting.GRAY)); t.add(Component.translatable("tooltip.exoarmors.communicator.key", Component.keybind("key.exoarmors.jervis")).withStyle(ChatFormatting.DARK_GRAY));
        if (!ExoConfig.get(ExoConfig.JERVIS_SERVER)) return; GlobalPos g = s.get(Reg.SERVER_LINK.get()); if (g == null) { t.add(Component.translatable("tooltip.exoarmors.communicator.unlinked").withColor(0xFF9A5C)); return; }
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient() && dev.exoarmors.compat.Ships.aboard(dev.exoarmors.compat.Ships.screen(), g.pos())) { t.add(Component.translatable("tooltip.exoarmors.communicator.ship").withColor(0x46D6C4)); return; }
        t.add(Component.translatable("tooltip.exoarmors.communicator.linked", g.pos().getX(), g.pos().getY(), g.pos().getZ(), g.dimension().location().getPath()).withColor(0x46D6C4));
    }
}

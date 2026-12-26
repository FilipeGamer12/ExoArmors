package dev.exoarmors.item;

import dev.exoarmors.*;
import dev.exoarmors.compat.CuriosBridge;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.Tags;

/** O aparelho que anota a Mecatronica e acelera os dados das armaduras. Funciona na barra, na outra mao ou no Curios. */
public class DataCollectorItem extends Item {
    /** Armaduras que contam como metal, ou deixam de contar, quando o material nao diz isso sozinho. */
    public static final TagKey<Item> METAL = TagKey.create(Registries.ITEM, ExoArmors.id("metal_armor")), NOT_METAL = TagKey.create(Registries.ITEM, ExoArmors.id("not_metal_armor"));
    private static final List<Holder<SoundEvent>> CLANK = List.of(SoundEvents.ARMOR_EQUIP_IRON, SoundEvents.ARMOR_EQUIP_GOLD, SoundEvents.ARMOR_EQUIP_CHAIN, SoundEvents.ARMOR_EQUIP_NETHERITE);
    public DataCollectorItem(Properties p) { super(p); }

    public static boolean carried(Player p) {
        Inventory i = p.getInventory(); for (int k = 0; k < Inventory.getSelectionSize(); k++) if (is(i.getItem(k))) return true; if (is(p.getOffhandItem())) return true;
        boolean[] f = {false}; CuriosBridge.each(p, DataCollectorItem::is, (s, q) -> f[0] = true); return f[0];
    }
    private static boolean is(ItemStack s) { return s.is(Reg.DATA_COLLECTOR.get()); }
    /** Uma peca de metal ja basta. */
    public static boolean armored(Player p) { for (ItemStack s : p.getArmorSlots()) if (metal(s)) return true; return false; }
    /** Metal e o que se conserta com lingotes ou chapas; sem material de conserto, vale o som de vestir. */
    public static boolean metal(ItemStack s) {
        if (s.isEmpty() || s.is(NOT_METAL)) return false; if (s.is(METAL) || s.getItem() instanceof ExoArmorItem) return true; if (!(s.getItem() instanceof ArmorItem a)) return false;
        ArmorMaterial m = a.getMaterial().value(); boolean known = false;
        for (ItemStack r : m.repairIngredient().get().getItems()) { if (r.is(Tags.Items.INGOTS) || plate(r)) return true; known |= !r.isEmpty() && !r.is(Items.BARRIER); }
        return !known && CLANK.stream().anyMatch(c -> c.value() == m.equipSound().value());
    }
    /** Chapa de um material que tambem existe em lingote: papelao e plastico tem chapa, mas nao sao metal. */
    private static boolean plate(ItemStack r) { return r.getTags().map(TagKey::location).anyMatch(k -> k.getNamespace().equals("c") && k.getPath().startsWith("plates/") && net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.create(k.withPath("ingots/" + k.getPath().substring(7)))).iterator().hasNext()); }

    /** O que falta, ou o que ele esta fazendo por este jogador. */
    public static Component status(Player p) {
        if (!carried(p)) return line("carry", 0xFF9A5C);
        SuitType t = Suit.core(p); if (t != null) return line("suit", 0x46D6C4, percent());
        return ExoConfig.get(ExoConfig.COLLECTOR_REQUIRED) && !armored(p) ? line("armor", 0xFF9A5C) : line("on", 0x46D6C4);
    }
    public static int percent() { return (int) Math.round(100 * ExoConfig.get(ExoConfig.COLLECTOR_BONUS)); }
    private static Component line(String k, int color, Object... a) { return Component.translatable("tooltip.exoarmors.data_collector." + k, a).withColor(color); }

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        if (l.isClientSide) { p.displayClientMessage(status(p), true); p.playSound(Reg.TICK.get(), .5f, 1.2f); }
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
    }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        if (ExoConfig.get(ExoConfig.COLLECTOR_REQUIRED)) t.add(Component.translatable("tooltip.exoarmors.data_collector.0").withStyle(ChatFormatting.GRAY)); if (percent() > 0) t.add(Component.translatable("tooltip.exoarmors.data_collector.1", percent()).withStyle(ChatFormatting.GRAY));
        Player p = FMLEnvironment.dist.isClient() ? Screen.player() : null; if (p != null) t.add(status(p));
    }
    private static final class Screen { static Player player() { return net.minecraft.client.Minecraft.getInstance().player; } }
}

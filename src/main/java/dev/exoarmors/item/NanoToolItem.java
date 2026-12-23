package dev.exoarmors.item;

import dev.exoarmors.Reg;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;

/** A mao da MK4 moldada em ferramenta. So existe na mao de quem veste a armadura: em qualquer outro lugar ela se desfaz (NanoServer). */
public class NanoToolItem extends Item {
    public static final int PICKAXE = 0, AXE = 1, SHOVEL = 2, HOE = 3, SHEARS = 4, LIGHTER = 5, BRUSH = 6, ROD = 7, KINDS = 8;
    public static final String[] NAMES = {"pickaxe", "axe", "shovel", "hoe", "shears", "lighter", "brush", "rod"};
    private static final Item[] LIKE = {Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.SHEARS, Items.FLINT_AND_STEEL, Items.BRUSH, Items.FISHING_ROD};
    public NanoToolItem(Properties p) { super(p); }

    /** precision: 0 normal, 1 Fortuna III, 2 Toque Suave. */
    public static ItemStack of(int kind, int precision, HolderLookup.Provider r) {
        ItemStack s = new ItemStack(Reg.NANO_TOOL.get()); s.set(Reg.NANO_KIND.get(), kind);
        var tool = LIKE[kind].components().get(DataComponents.TOOL); if (tool != null) s.set(DataComponents.TOOL, tool);
        if (kind <= SHEARS) { ItemEnchantments.Mutable e = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY); e.set(r.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 10); if (precision > 0 && kind <= HOE) e.set(r.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(precision == 1 ? Enchantments.FORTUNE : Enchantments.SILK_TOUCH), precision == 1 ? 3 : 1); s.set(DataComponents.ENCHANTMENTS, e.toImmutable().withTooltip(false)); s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false); }
        return s;
    }
    public static int kind(ItemStack s) { return Math.clamp(s.getOrDefault(Reg.NANO_KIND.get(), 0), 0, KINDS - 1); }
    private static Item like(ItemStack s) { return LIKE[kind(s)]; }
    /** Ferramenta certa para o bloco, ou -1 se a mao basta. */
    public static int fit(BlockState b) {
        if (b.is(BlockTags.MINEABLE_WITH_PICKAXE)) return PICKAXE; if (b.is(BlockTags.MINEABLE_WITH_AXE)) return AXE; if (b.is(BlockTags.MINEABLE_WITH_SHOVEL)) return SHOVEL;
        if (b.is(BlockTags.WOOL) || b.is(Blocks.COBWEB) || b.is(Blocks.VINE) || b.is(Blocks.GLOW_LICHEN)) return SHEARS; return b.is(BlockTags.MINEABLE_WITH_HOE) ? HOE : -1;
    }

    // Tudo que a ferramenta de verdade faz, ela faz tambem.
    @Override public boolean canPerformAction(ItemStack s, ItemAbility a) { return like(s).canPerformAction(new ItemStack(like(s)), a); }
    @Override public InteractionResult useOn(UseOnContext c) { return like(c.getItemInHand()).useOn(c); }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { ItemStack s = p.getItemInHand(h); return kind(s) == ROD ? like(s).use(l, p, h) : InteractionResultHolder.pass(s); }
    @Override public InteractionResult interactLivingEntity(ItemStack s, Player p, LivingEntity e, InteractionHand h) { return like(s).interactLivingEntity(s, p, e, h); }
    @Override public void onUseTick(Level l, LivingEntity e, ItemStack s, int left) { like(s).onUseTick(l, e, s, left); }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return like(s).getUseDuration(s, e); }
    @Override public UseAnim getUseAnimation(ItemStack s) { return like(s).getUseAnimation(s); }
    @Override public boolean mineBlock(ItemStack s, Level l, BlockState b, net.minecraft.core.BlockPos p, LivingEntity e) { return true; }
    @Override public <T extends LivingEntity> int damageItem(ItemStack s, int n, T e, Consumer<Item> broken) { return 0; }
    @Override public Component getName(ItemStack s) { return Component.translatable("item.exoarmors.nano_tool." + NAMES[kind(s)]); }
    @Override public boolean isEnchantable(ItemStack s) { return false; }
    @Override public boolean canFitInsideContainerItems(ItemStack s) { return false; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slot) { return slot || !a.is(b.getItem()); }
    @Override public boolean shouldCauseBlockBreakReset(ItemStack a, ItemStack b) { return !a.is(b.getItem()) || kind(a) != kind(b); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("tooltip.exoarmors.nano_tool").withColor(0x3CFFB4)); }
}

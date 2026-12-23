package dev.exoarmors.item;

import dev.exoarmors.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/** Celula de agua do reator. Segure o botao direito numa fonte (ou na chuva) para encher; canos e tanques tambem servem. */
public class CellItem extends Item {
    public final int size, rate;
    public CellItem(int size, int rate, Properties p) { super(p); this.size = size; this.rate = rate; }
    public static int water(ItemStack s) { return s.getOrDefault(Reg.FLUID.get(), SimpleFluidContent.EMPTY).getAmount(); }
    public static void water(ItemStack s, int mb) { if (mb <= 0) s.remove(Reg.FLUID.get()); else s.set(Reg.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, mb))); }
    /** Soma ate a capacidade; devolve quanto entrou. */
    public int fill(ItemStack s, int mb) { int n = Math.min(mb, size - water(s)); if (n > 0) water(s, water(s) + n); return Math.max(0, n); }
    public ItemStack full() { ItemStack s = new ItemStack(this); water(s, size); return s; }

    private static boolean source(Level l, Player p) {
        if (p.isInWaterOrRain()) return true;
        BlockHitResult h = getPlayerPOVHitResult(l, p, ClipContext.Fluid.SOURCE_ONLY); return h.getType() == HitResult.Type.BLOCK && l.getFluidState(h.getBlockPos()).is(FluidTags.WATER) && l.mayInteract(p, h.getBlockPos());
    }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h); if (water(s) >= size || !source(l, p)) return InteractionResultHolder.pass(s);
        p.startUsingItem(h); return InteractionResultHolder.consume(s);
    }
    @Override public void onUseTick(Level l, LivingEntity e, ItemStack s, int left) {
        if (l.isClientSide || !(e instanceof Player p)) return;
        if (!source(l, p) || fill(s, rate) == 0) { p.releaseUsingItem(); return; }
        if (left % 5 == 0) l.playSound(null, p.blockPosition(), water(s) >= size ? SoundEvents.BOTTLE_FILL : SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, .4f, .8f + water(s) / (float) size);
    }
    @Override public InteractionResult useOn(UseOnContext c) {
        var st = c.getLevel().getBlockState(c.getClickedPos()); ItemStack s = c.getItemInHand(); if (!st.is(Blocks.WATER_CAULDRON) || water(s) >= size) return InteractionResult.PASS;
        if (!c.getLevel().isClientSide) { fill(s, st.getValue(LayeredCauldronBlock.LEVEL) * 334); c.getLevel().setBlockAndUpdate(c.getClickedPos(), Blocks.CAULDRON.defaultBlockState()); c.getLevel().playSound(null, c.getClickedPos(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1); }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72_000; }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.BOW; }
    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * water(s) / size); }
    @Override public int getBarColor(ItemStack s) { return 0x4AA8FF; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slot) { return slot || !a.is(b.getItem()); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.exoarmors.cell", String.format("%,d", water(s)), String.format("%,d", size)).withColor(0x4AA8FF));
        t.add(Component.translatable("tooltip.exoarmors." + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this).getPath()).withStyle(ChatFormatting.GRAY)); t.add(Component.translatable("tooltip.exoarmors.cell.fill").withStyle(ChatFormatting.DARK_GRAY));
    }
    /** So agua, e a Celula de Combustivel mais devagar que a de resfriamento. */
    public static final class Handler extends FluidHandlerItemStack {
        private final CellItem cell;
        public Handler(ItemStack s) { super(Reg.FLUID, s, ((CellItem) s.getItem()).size); cell = (CellItem) s.getItem(); }
        @Override public boolean canFillFluidType(FluidStack f) { return f.is(FluidTags.WATER); }
        @Override public boolean isFluidValid(int t, FluidStack f) { return f.is(FluidTags.WATER); }
        @Override public int fill(FluidStack f, FluidAction a) { return super.fill(f.copyWithAmount(Math.min(f.getAmount(), cell.rate * 10)), a); }
    }
}

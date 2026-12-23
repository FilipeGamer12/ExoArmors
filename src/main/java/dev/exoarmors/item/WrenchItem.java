package dev.exoarmors.item;

import dev.exoarmors.block.CableBlock;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

/** Chave Exo: muda o que cada lado do cabo faz; agachado, recolhe o cabo. */
public class WrenchItem extends Item {
    public WrenchItem(Properties p) { super(p); }
    @Override public InteractionResult useOn(UseOnContext c) {
        BlockPos p = c.getClickedPos(); var l = c.getLevel(); var s = l.getBlockState(p); if (c.getPlayer() == null || !c.isSecondaryUseActive() || !(s.getBlock() instanceof CableBlock) || !l.mayInteract(c.getPlayer(), p) || !c.getPlayer().mayBuild()) return InteractionResult.PASS;
        if (!l.isClientSide) { l.removeBlock(p, false); if (!c.getPlayer().isCreative()) c.getPlayer().getInventory().placeItemBackInInventory(new ItemStack(s.getBlock())); l.playSound(null, p, s.getSoundType().getBreakSound(), SoundSource.BLOCKS, .8f, 1.2f); } return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { for (int i = 0; i < 2; i++) t.add(Component.translatable("tooltip.exoarmors.exo_wrench." + i).withStyle(ChatFormatting.GRAY)); }
}

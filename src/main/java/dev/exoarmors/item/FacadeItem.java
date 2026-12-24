package dev.exoarmors.item;

import dev.exoarmors.Reg;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;

public class FacadeItem extends BlockItem {
    public FacadeItem(Block b, Properties p) { super(b, p); }
    @Override public Component getName(ItemStack s) { var k = s.get(Reg.COVER.get()); return k == null ? super.getName(s) : Component.translatable("item.exoarmors.facade.of", k.getBlock().getName()); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { for (int i = 0; i < 2; i++) t.add(Component.translatable("tooltip.exoarmors.facade." + (s.has(Reg.COVER.get()) ? i + 2 : i)).withStyle(ChatFormatting.GRAY)); }
}

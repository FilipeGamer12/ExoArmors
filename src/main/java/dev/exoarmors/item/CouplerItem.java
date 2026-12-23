package dev.exoarmors.item;

import dev.exoarmors.block.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

/** Upgrade para cabos do AE2 e do Refined Storage: use um perto da bancada e outro perto da doca, na mesma rede. */
public class CouplerItem extends Item {
    public CouplerItem(Properties p) { super(p); }
    @Override public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        BlockPos p = c.getClickedPos();
        if (c.getPlayer() == null || !c.getLevel().getBlockState(p).is(ExoNet.LINKABLE)) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel l)) return InteractionResult.SUCCESS;
        LinkData d = LinkData.get(l); boolean on = !d.has(p);
        d.set(l, p, on);
        if (on) { if (!c.getPlayer().isCreative()) s.shrink(1); } else if (!c.getPlayer().isCreative()) c.getPlayer().getInventory().placeItemBackInInventory(new ItemStack(this));
        l.playSound(null, p, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 1, on ? 1.5f : .9f);
        c.getPlayer().displayClientMessage(Component.translatable("message.exoarmors.coupler." + (!on ? "off" : touches(l, p) ? "on" : "alone")).withColor(0x46D6C4), true);
        return InteractionResult.CONSUME;
    }
    private static boolean touches(ServerLevel l, BlockPos p) {
        for (var d : net.minecraft.core.Direction.values()) if (ExoNet.machine(l.getBlockState(p.relative(d)))) return true;
        return false;
    }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { for (int i = 0; i < 2; i++) t.add(Component.translatable("tooltip.exoarmors.coupler." + i).withStyle(ChatFormatting.GRAY)); }
}

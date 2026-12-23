package dev.exoarmors.item;

import dev.exoarmors.data.SuitModule;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.*;
import net.minecraft.world.item.*;

/** Modulo solto. Instala-se na aba Modulos da Doca MK2 ou agachando e clicando numa Doca MK1. */
public class ModuleItem extends Item {
    public final SuitModule module;
    public ModuleItem(SuitModule m, Properties p) { super(p); module = m; }
    /** Descricao, pecas aceitas e niveis; usada tambem no guia e no JEI. */
    public static List<Component> describe(SuitModule m) {
        MutableComponent where = Component.empty(); boolean first = true;
        for (int i = 0; i < 4; i++) if (m.fits(i)) { if (!first) where.append(", "); where.append(Component.translatable("module.exoarmors.slot." + i)); first = false; }
        return List.of(m.info().withStyle(ChatFormatting.GRAY),
                Component.translatable("module.exoarmors.fits", where, dev.exoarmors.ExoConfig.get(m.config().max), "MK" + m.tier).withStyle(ChatFormatting.DARK_GRAY));
    }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.addAll(describe(module)); t.add(Component.translatable("tooltip.exoarmors.module").withColor(module.color));
    }
}

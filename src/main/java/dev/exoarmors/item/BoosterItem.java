package dev.exoarmors.item;

import dev.exoarmors.client.EnergyTips;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.fml.loading.FMLEnvironment;

/** Aumenta o alcance do servidor do Jervis. Ate tres por servidor: usa-se nele, ou pela tela. */
public class BoosterItem extends Item {
    public BoosterItem(Properties p) { super(p); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { if (FMLEnvironment.dist.isClient()) EnergyTips.booster(t); }
}

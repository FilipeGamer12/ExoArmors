package dev.exoarmors.compat;

import dev.exoarmors.ExoArmors;
import dev.exoarmors.block.*;
import dev.exoarmors.client.Hud;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.*;

/** Com o capacete identificando o alvo, o painel do Jade nao aparece. Num Cabo Exo, a barra de energia e a parte dele; as linhas de baixo contam a rede inteira. */
@WailaPlugin
public class JadeCompat implements IWailaPlugin {
    private static final ResourceLocation CABLE = ExoArmors.id("cable");
    @Override public void register(IWailaCommonRegistration r) { r.registerBlockDataProvider(new CableData(), CableBlockEntity.class); }
    @Override public void registerClient(IWailaClientRegistration r) { r.addBeforeRenderCallback((box, rect, g, accessor) -> Hud.covers()); r.registerBlockComponent(new CableInfo(), CableBlock.class); }

    private static final class CableData implements IServerDataProvider<BlockAccessor> {
        @Override public void appendServerData(CompoundTag t, BlockAccessor a) { if (a.getLevel() instanceof ServerLevel l) { long[] v = ExoGrid.info(l, a.getPosition()); if (v != null) t.putLongArray("exonet", v); } }
        @Override public ResourceLocation getUid() { return CABLE; }
    }
    private static final class CableInfo implements IBlockComponentProvider {
        private static String n(long v) { return String.format("%,d", v); }
        @Override public void appendTooltip(ITooltip t, BlockAccessor a, IPluginConfig c) {
            long[] v = a.getServerData().getLongArray("exonet"); if (v.length < 6) return; t.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); var h = IElementHelper.get(); // a barra dele mesmo, no lugar da generica
            t.add(h.progress((float) v[0] / Math.max(1, v[1]), Component.translatable("jade.exoarmors.cable.own", n(v[0]), n(v[1])).withStyle(net.minecraft.ChatFormatting.WHITE), h.progressStyle().color(0xFF1E9C8C, 0xFF17786C).textColor(-1), BoxStyle.getNestedBox(), true));
            t.add(Component.translatable("jade.exoarmors.cable.net", n(v[2]), n(v[3]), Math.round(100.0 * v[2] / Math.max(1, v[3])))); if (v[4] > 0 || v[5] > 0) t.add(Component.translatable("jade.exoarmors.cable.flow", n(v[4]), n(v[5])));
        }
        @Override public ResourceLocation getUid() { return CABLE; }
        @Override public int getDefaultPriority() { return 5_000; }
    }
}

package dev.exoarmors.compat;

import com.enderio.enderio.api.conduits.screen.*;
import dev.exoarmors.compat.EnderConduit.Side;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;

/** Tela do exocabo dentro da tela de condutos do Ender IO: inserir, extrair e controle por redstone. */
final class EnderConduitScreen extends IOConduitScreenType<Side> {
    static void register(IEventBus bus) { bus.addListener((RegisterConduitScreenTypesEvent e) -> e.register(EnderConduit.EXO.get(), new EnderConduitScreen())); }
    @Override protected Side setLeftEnabled(Side s, boolean on) { return s.insert(on); }
    @Override protected Side setRightEnabled(Side s, boolean on) { return s.extract(on); }
    @Override public void createRightWidgets(ConduitScreenHelper h, int x, int y, ConduitMenuDataAccess<Side> d) {
        super.createRightWidgets(h, x, y, d);
        var color = h.addColorPicker(x + 20, y + 20, Component.translatable("gui.exoarmors.conduit.channel"), () -> d.getConnectionConfig().channel(), v -> d.updateConnectionConfig(s -> s.channel(v)));
        h.addPreRenderAction(() -> color.visible = d.getConnectionConfig().control().isRedstoneSensitive());
        h.addRedstoneControlPicker(x, y + 20, Component.translatable("gui.exoarmors.conduit.redstone"), () -> d.getConnectionConfig().control(), v -> d.updateConnectionConfig(s -> s.control(v)));
    }
}

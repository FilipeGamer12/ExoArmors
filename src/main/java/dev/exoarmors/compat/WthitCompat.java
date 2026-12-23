package dev.exoarmors.compat;

import dev.exoarmors.client.Hud;
import java.awt.Rectangle;
import mcp.mobius.waila.api.*;
import net.minecraft.client.gui.GuiGraphics;

/** O mesmo para o WTHIT; registrado em waila_plugins.json. */
public class WthitCompat implements IWailaClientPlugin {
    @Override public void register(IClientRegistrar r) {
        r.eventListener(new IEventListener() { @Override public void onBeforeTooltipRender(GuiGraphics g, Rectangle rect, ICommonAccessor a, IPluginConfig c, Canceller k) { if (Hud.covers()) k.cancel(); } });
    }
}

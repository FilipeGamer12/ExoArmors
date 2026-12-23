package dev.exoarmors.compat;

import dev.exoarmors.client.Hud;
import snownee.jade.api.*;

/** Com o capacete identificando o alvo, o painel do Jade nao aparece. */
@WailaPlugin
public class JadeCompat implements IWailaPlugin {
    @Override public void registerClient(IWailaClientRegistration r) { r.addBeforeRenderCallback((box, rect, g, accessor) -> Hud.covers()); }
}

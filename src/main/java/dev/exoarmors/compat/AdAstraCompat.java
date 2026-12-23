package dev.exoarmors.compat;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import earth.terrarium.adastra.api.events.AdAstraEvents;
import earth.terrarium.adastra.api.planets.PlanetApi;
import earth.terrarium.adastra.api.systems.*;
import net.minecraft.server.level.*;

/** Oxigenio, temperatura, chuva acida e gravidade. Devolver false cancela o efeito do ambiente. */
final class AdAstraCompat {
    static void setup() {
        AdAstraEvents.OxygenTickEvent.register((l, e) -> !AdAstra.guards(e, SuitModule.LIFE_SUPPORT));
        AdAstraEvents.HotTemperatureTickEvent.register((l, e) -> !AdAstra.guards(e, SuitModule.THERMAL));
        AdAstraEvents.ColdTemperatureTickEvent.register((l, e) -> !AdAstra.guards(e, SuitModule.THERMAL));
        AdAstraEvents.AcidRainTickEvent.register((l, e) -> !AdAstra.guards(e, SuitModule.FILTER));
        AdAstraEvents.GravityTickEvent.register((l, e, v, b) -> Modules.active(e, SuitModule.GRAVITY) == 0);
        AdAstraEvents.ZeroGravityTickEvent.register((l, e, v, b) -> Modules.active(e, SuitModule.GRAVITY) == 0);
    }
    static double sun(ServerLevel l) {
        if (!PlanetApi.API.isExtraterrestrial(l)) return -1;
        return PlanetApi.API.isSpace(l) || l.isDay() ? PlanetApi.API.getSolarPower(l) / 16.0 : 0;
    }
    static void tick(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); var b = p.blockPosition();
        if (Modules.active(p, SuitModule.GRAVITY) > 0 && Math.abs(GravityApi.API.getGravity(l, b) - 1) > .05) pay(p, SuitModule.GRAVITY);
        if (!AdAstra.sealed(p)) return;
        if (Modules.active(p, SuitModule.LIFE_SUPPORT) > 0 && !OxygenApi.API.hasOxygen(l, b.above())) {
            pay(p, SuitModule.LIFE_SUPPORT); p.setAirSupply(p.getMaxAirSupply()); if (PlanetApi.API.isExtraterrestrial(l)) Awards.give(p, "space");
        }
        if (Modules.active(p, SuitModule.THERMAL) > 0 && !TemperatureApi.API.isLiveable(l, b)) pay(p, SuitModule.THERMAL);
    }
    /** Custo por tick cobrado de uma vez; no fim da carga, gasta o resto e o modulo apaga. */
    private static void pay(ServerPlayer p, SuitModule m) { int c = ExoConfig.get(m.config().cost) * (m == SuitModule.THERMAL ? 1 : 20); if (!Suit.drain(p, c)) Suit.drain(p, (int) Suit.energy(p)); }
}

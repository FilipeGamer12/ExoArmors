package dev.exoarmors.compat;

import dev.exoarmors.*;
import dev.exoarmors.data.Jervis;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.neoforged.fml.ModList;

/** Troca de waypoints com JourneyMap e Xaero's Minimap: os pontos do Jervis aparecem no mapa, e os do mapa entram na navegacao. So no cliente. */
public final class MapBridge {
    private static final boolean JM = ModList.get().isLoaded("journeymap"), XAERO = ModList.get().isLoaded("xaerominimap") || ModList.get().isLoaded("xaerominimapfair");
    public static boolean any() { return JM || XAERO; }
    /** Tipo 5 em Net.Place: veio de um mapa. */
    public static List<Net.Place> all() { List<Net.Place> l = new ArrayList<>(); if (!any() || !ExoConfig.get(ExoConfig.MAP_IMPORT)) return l; run(() -> { if (JM) Journey.read(l); }); run(() -> { if (XAERO) Xaero.read(l); }); return l; }
    /** Poe no mapa exatamente estes pontos do Jervis, tirando os antigos. */
    public static void show(List<Jervis.Mark> marks) { List<Jervis.Mark> l = ExoConfig.get(ExoConfig.MAP_EXPORT) ? marks : List.of(); run(() -> { if (JM) Journey.write(l); }); run(() -> { if (XAERO) Xaero.write(l); }); }
    private static boolean warned;
    private static void run(Runnable r) { try { r.run(); } catch (LinkageError | RuntimeException x) { if (!warned) { warned = true; ExoArmors.LOG.warn("Integracao com o mapa indisponivel nesta versao", x); } } }
    private static ResourceKey<net.minecraft.world.level.Level> level(String s) { ResourceLocation r = ResourceLocation.tryParse(s == null ? "" : s); return r == null ? null : ResourceKey.create(Registries.DIMENSION, r); }

    /** Descoberto pelo proprio JourneyMap, pela anotacao. */
    @journeymap.api.v2.common.JourneyMapPlugin(apiVersion = "2.0.0")
    public static final class Journey implements journeymap.api.v2.client.IClientPlugin {
        private static journeymap.api.v2.client.IClientAPI api;
        @Override public void initialize(journeymap.api.v2.client.IClientAPI a) { api = a; }
        @Override public String getModId() { return ExoArmors.ID; }
        static boolean ready() { return api != null; }
        static void read(List<Net.Place> l) { if (api != null) for (var w : api.getAllWaypoints()) { var d = level(w.getPrimaryDimension()); if (!ExoArmors.ID.equals(w.getModId()) && w.isEnabled() && d != null) l.add(new Net.Place(5, w.getName(), GlobalPos.of(d, w.getBlockPos()), 0, w.getColor() & 0xFFFFFF)); } }
        static void write(List<Jervis.Mark> l) {
            if (api == null) return; api.removeAllWaypoints(ExoArmors.ID);
            for (Jervis.Mark m : l) { var w = journeymap.api.v2.common.waypoint.WaypointFactory.createClientWaypoint(ExoArmors.ID, m.pos().pos(), m.name(), m.pos().dimension(), false); w.setColor(m.color()); api.addWaypoint(ExoArmors.ID, w); }
        }
    }
    private static final class Xaero {
        private static final Map<Object, xaero.common.minimap.waypoints.Waypoint> MINE = new IdentityHashMap<>();
        private static xaero.hud.minimap.world.MinimapWorld world() { var s = xaero.hud.minimap.BuiltInHudModules.MINIMAP.getCurrentSession(); return s == null ? null : s.getWorldManager().getAutoWorld(); }
        static void read(List<Net.Place> l) {
            var w = world(); if (w == null) return; var d = w.getDimId() != null ? w.getDimId() : Minecraft.getInstance().level.dimension();
            for (var set : w.getIterableWaypointSets()) for (var p : set.getWaypoints()) if (!p.isDisabled() && !MINE.containsKey(p)) l.add(new Net.Place(5, p.getLocalizedName(), GlobalPos.of(d, new BlockPos(p.getX(), p.getY(), p.getZ())), 0, p.getWaypointColor().getHex() & 0xFFFFFF));
        }
        static void write(List<Jervis.Mark> l) { // o mundo dele muda com a dimensao: vao so os pontos daqui, como temporarios
            var w = world(); if (w == null) return; for (var set : w.getIterableWaypointSets()) set.removeAll(MINE.values()); MINE.clear(); var here = Minecraft.getInstance().level.dimension(); var set = w.getCurrentWaypointSet(); if (set == null) return;
            for (Jervis.Mark m : l) if (m.pos().dimension() == here) { var p = new xaero.common.minimap.waypoints.Waypoint(m.pos().pos().getX(), m.pos().pos().getY(), m.pos().pos().getZ(), m.name(), m.name().substring(0, 1).toUpperCase(Locale.ROOT), near(m.color()), xaero.hud.minimap.waypoint.WaypointPurpose.NORMAL, true); set.add(p); MINE.put(p, p); }
        }
        private static xaero.hud.minimap.waypoint.WaypointColor near(int c) { xaero.hud.minimap.waypoint.WaypointColor best = null; long d = Long.MAX_VALUE; for (var q : xaero.hud.minimap.waypoint.WaypointColor.values()) { int h = q.getHex(); long r = (h >> 16 & 255) - (c >> 16 & 255), g = (h >> 8 & 255) - (c >> 8 & 255), b = (h & 255) - (c & 255), e = r * r + g * g + b * b; if (e < d) { d = e; best = q; } } return best; }
    }
    private MapBridge() {}
}

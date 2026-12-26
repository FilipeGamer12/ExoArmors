package dev.exoarmors.block;

import dev.exoarmors.ExoConfig;
import dev.exoarmors.data.JervisFn;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** Todos os servidores do mundo: o Jervis alcanca quem esta longe, mesmo com o lugar do servidor descarregado. */
public final class ServerData extends SavedData {
    static final class Entry { final Owner owner = new Owner(); int fns, boost; boolean on; }
    private final Map<GlobalPos, Entry> all = new HashMap<>();
    public static ServerData get(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(ServerData::new, ServerData::load), "exoarmors_servers"); }
    void put(GlobalPos g, Owner o, int fns, int boost, boolean on) { Entry e = all.computeIfAbsent(g, k -> new Entry()); e.owner.copy(o); e.fns = fns; e.boost = boost; e.on = on; setDirty(); }
    void remove(GlobalPos g) { if (all.remove(g) != null) setDirty(); }
    /** Funcoes que os servidores ao alcance oferecem a este jogador; 0 se nenhum o atende. only: conta so este servidor. */
    public static int reach(ServerPlayer p, GlobalPos only) {
        if (!ExoConfig.get(ExoConfig.JERVIS_SERVER)) return JervisFn.ALL; int m = 0; double r = ExoConfig.get(ExoConfig.JERVIS_RANGE);
        for (var e : get(p.server).all.entrySet()) {
            Entry s = e.getValue(); if (only != null && !only.equals(e.getKey()) || !s.on || !JervisFn.CORE.in(s.fns) || (m | s.fns) == m || !s.owner.serves(p)) continue; boolean here = e.getKey().dimension() == p.level().dimension();
            if (dev.exoarmors.data.Signal.covers(s.boost, p.level().dimension()) || here && dev.exoarmors.compat.Ships.distanceSqr(p.level(), e.getKey().pos(), p.position()) <= r * r) m |= s.fns;
        }
        return m;
    }
    private static ServerData load(CompoundTag t, HolderLookup.Provider r) {
        ServerData d = new ServerData(); for (Tag q : t.getList("servers", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) q; GlobalPos.CODEC.parse(NbtOps.INSTANCE, c.get("at")).result().ifPresent(g -> { Entry e = new Entry(); e.owner.load(c); e.fns = c.getInt("fns") & JervisFn.ALL; e.boost = c.getInt("boost"); e.on = c.getBoolean("on"); d.all.put(g, e); }); }
        return d;
    }
    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag l = new ListTag(); all.forEach((g, e) -> { CompoundTag c = new CompoundTag(); c.put("at", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, g).getOrThrow()); e.owner.save(c); c.putInt("fns", e.fns); c.putInt("boost", e.boost); c.putBoolean("on", e.on); l.add(c); }); t.put("servers", l); return t;
    }
}

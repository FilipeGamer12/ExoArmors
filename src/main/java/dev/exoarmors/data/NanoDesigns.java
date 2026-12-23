package dev.exoarmors.data;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Desenhos da MK4 usados neste mundo, por codigo. */
public final class NanoDesigns extends SavedData {
    private static final int MAX = 2048;
    private final LinkedHashMap<String, NanoDesign> all = new LinkedHashMap<>();
    public static NanoDesigns get(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(NanoDesigns::new, NanoDesigns::load, null), "exoarmors_nano"); }
    private static NanoDesigns load(CompoundTag t, HolderLookup.Provider r) { NanoDesigns d = new NanoDesigns(); CompoundTag a = t.getCompound("designs"); for (String k : a.getAllKeys()) { NanoDesign n = NanoDesign.read(a.getByteArray(k)); if (n != null) d.all.put(k, n); } return d; }
    public NanoDesign of(String id) { return all.get(id); }
    public String add(NanoDesign d) {
        String id = d.id(); all.remove(id); all.put(id, d); // o mais usado fica no fim
        if (all.size() > MAX) all.remove(all.keySet().iterator().next());
        setDirty(); return id;
    }
    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) { CompoundTag a = new CompoundTag(); all.forEach((k, v) -> a.putByteArray(k, v.bytes())); t.put("designs", a); return t; }
}

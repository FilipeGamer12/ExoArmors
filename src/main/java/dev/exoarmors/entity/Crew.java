package dev.exoarmors.entity;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Quais abelhas, arpoes ou tirolesas existem agora. Sao sempre poucos: perguntar a esta lista sai muito mais barato que vasculhar o mundo em volta do jogador a cada tick. */
final class Crew<T extends Entity> {
    private final Set<T> client = ConcurrentHashMap.newKeySet(), server = ConcurrentHashMap.newKeySet();
    private Set<T> of(Level l) { return l.isClientSide ? client : server; }
    /** Aproveita para esquecer o que sumiu e, no cliente, o que ficou de outro mundo. */
    void add(T e) { Set<T> s = of(e.level()); s.removeIf(x -> x.isRemoved() || x.level().isClientSide && x.level() != e.level()); s.add(e); }
    void drop(T e) { of(e.level()).remove(e); }
    List<T> all(Level l, Predicate<T> t) { Set<T> s = of(l); if (s.isEmpty()) return List.of(); List<T> r = new ArrayList<>(); for (T e : s) if (e.level() == l && !e.isRemoved() && t.test(e)) r.add(e); return r; }
}

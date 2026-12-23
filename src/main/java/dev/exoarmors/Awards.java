package dev.exoarmors;

import dev.exoarmors.data.*;
import net.minecraft.server.level.ServerPlayer;

/** Conquistas que o jogo nao detecta sozinho: criterio "done" em data/exoarmors/advancement. */
public final class Awards {
    public static void give(ServerPlayer p, String id) { give(p, ExoArmors.id(id)); }
    public static void give(ServerPlayer p, net.minecraft.resources.ResourceLocation id) {
        var a = p.server.getAdvancements().get(id);
        if (a != null && !p.getAdvancements().getOrStartProgress(a).isDone()) p.getAdvancements().award(a, "done");
    }
    /** Arvore inteira concluida. */
    public static void research(ServerPlayer p) {
        if (Research.of(p).unlocked.containsAll(p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet())) give(p, "all_research");
    }
    private Awards() {}
}

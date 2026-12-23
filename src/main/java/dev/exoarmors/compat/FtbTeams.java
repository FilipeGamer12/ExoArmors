package dev.exoarmors.compat;

import java.util.*;
import net.neoforged.fml.ModList;

/** Acesso a docas pelo time do FTB Teams. Os metodos so podem ser chamados com LOADED verdadeiro. */
public final class FtbTeams {
    public static final boolean LOADED = ModList.get().isLoaded("ftbteams");
    public static boolean allows(UUID owner, UUID who, boolean allies) { return Inner.allows(owner, who, allies); }
    public static Set<UUID> mates(UUID owner, boolean allies) { return Inner.mates(owner, allies); }

    private static final class Inner {
        static Optional<dev.ftb.mods.ftbteams.api.Team> team(UUID owner) {
            var api = dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api();
            return api.isManagerLoaded() ? api.getManager().getTeamForPlayerID(owner) : Optional.empty();
        }
        static boolean ok(dev.ftb.mods.ftbteams.api.TeamRank r, boolean allies) { return r.isMemberOrBetter() || allies && r == dev.ftb.mods.ftbteams.api.TeamRank.ALLY; }
        static boolean allows(UUID owner, UUID who, boolean allies) { return team(owner).map(t -> ok(t.getRankForPlayer(who), allies)).orElse(false); }
        static Set<UUID> mates(UUID owner, boolean allies) {
            Set<UUID> s = new HashSet<>(); team(owner).ifPresent(t -> t.getPlayersByRank(dev.ftb.mods.ftbteams.api.TeamRank.ALLY).forEach((u, r) -> { if (ok(r, allies)) s.add(u); }));
            s.remove(owner); return s;
        }
    }
    private FtbTeams() {}
}

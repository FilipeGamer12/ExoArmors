package dev.exoarmors.data;

import dev.exoarmors.*;
import dev.exoarmors.net.Net;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class Research {
    public static final String MINING = "mining", OVERPRESSURE = "overpressure", NIGHT_VISION = "night_vision", BOOST = "boost",
            SCANNER = "scanner", AREA = "area_mining", RECALL = "recall", DRONES = "drones", SHIELD = "shield";

    public static PlayerData of(Player p) { return p.getData(Reg.PLAYER_DATA); }

    public static boolean unlocked(Player p, ResourceLocation id) {
        return p.isCreative() || !ExoConfig.get(ExoConfig.REQUIRE_RESEARCH) || of(p).unlocked.contains(id);
    }

    public static boolean feature(Player p, String f) {
        if (p.isCreative() || !ExoConfig.get(ExoConfig.REQUIRE_RESEARCH)) return true;
        var reg = p.level().registryAccess().registry(ResearchNode.KEY).orElse(null);
        if (reg == null) return false;
        for (ResourceLocation id : of(p).unlocked) {
            ResearchNode n = reg.get(id);
            if (n != null && n.features().contains(f)) return true;
        }
        return false;
    }

    public static void add(ServerPlayer p, int tier, int amount, String reason) {
        int v = (int) Math.round(amount * ExoConfig.get(ExoConfig.DATA_MULTIPLIER));
        if (v <= 0) return;
        PlayerData d = of(p); tier = Math.min(3, tier); // a MK4 rende dados da MK3
        d.data[tier] = (int) Math.min(Integer.MAX_VALUE, (long) d.data[tier] + v);
        Net.syncData(p); Net.gain(p, tier, v, reason);
    }

    /** Registra uma descoberta inedita; devolve true se era nova. */
    public static boolean discover(ServerPlayer p, ResourceLocation what, int tier, int amount, String reason) {
        if (!of(p).scanned.add(what)) return false;
        add(p, tier, amount, reason);
        return true;
    }

    private Research() {}
}

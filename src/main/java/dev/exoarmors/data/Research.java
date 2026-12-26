package dev.exoarmors.data;

import dev.exoarmors.*;
import dev.exoarmors.item.DataCollectorItem;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class Research {
    public static final String MINING = "mining", OVERPRESSURE = "overpressure", NIGHT_VISION = "night_vision", BOOST = "boost",
            SCANNER = "scanner", AREA = "area_mining", RECALL = "recall", DRONES = "drones", SHIELD = "shield";

    public static PlayerData of(Player p) { return p.getData(Reg.PLAYER_DATA); }

    public static boolean unlocked(Player p, ResourceLocation id) {
        return p.isCreative() || !ExoConfig.get(ExoConfig.REQUIRE_RESEARCH) || opened(p.level().registryAccess(), of(p).unlocked, id);
    }

    /** A arvore como ela vale neste mundo: sem os projetos das armaduras desligadas, com os filhos ligados aos avos e o custo em dados que da para juntar. */
    private record Tree(int off, Map<ResourceLocation, ResearchNode> nodes) {}
    private static final Map<Registry<ResearchNode>, Tree> TREES = Collections.synchronizedMap(new WeakHashMap<>());
    public static Map<ResourceLocation, ResearchNode> tree(RegistryAccess r) {
        Registry<ResearchNode> all = r.registryOrThrow(ResearchNode.KEY); int off = 0; for (SuitType t : SuitType.values()) if (!t.enabled()) off = off * 31 + t.key.hashCode() + 1;
        Tree had = TREES.get(all); if (had != null && had.off == off) return had.nodes;
        Map<ResourceLocation, ResearchNode> m = new LinkedHashMap<>();
        for (var e : all.entrySet()) {
            ResourceLocation id = e.getKey().location(); ResearchNode n = e.getValue(); if (off == 0) { m.put(id, n); continue; } if (removed(id)) continue;
            Set<ResourceLocation> up = new LinkedHashSet<>(); n.parents().forEach(q -> lift(all, q, up, 0)); int[] cost = new int[4]; for (ResearchNode.Cost c : n.cost()) cost[earned(c.tier())] += c.amount();
            List<ResearchNode.Cost> l = new ArrayList<>(); for (int i = 0; i < 4; i++) if (cost[i] > 0) l.add(new ResearchNode.Cost(i, cost[i])); m.put(id, n.with(List.copyOf(up), l));
        }
        m = Collections.unmodifiableMap(m); TREES.put(all, new Tree(off, m)); return m;
    }
    /** Projeto de uma armadura desligada. */
    private static boolean removed(ResourceLocation id) { for (SuitType t : SuitType.values()) if (t.research.equals(id)) return !t.enabled(); return false; }
    private static void lift(Registry<ResearchNode> all, ResourceLocation id, Set<ResourceLocation> out, int deep) { ResearchNode n = all.get(id); if (!removed(id) || n == null) out.add(id); else if (deep < 16) n.parents().forEach(q -> lift(all, q, out, deep + 1)); }
    /** Sem uma armadura que renda estes dados, vale o tipo anterior. As especialistas nao contam: a pesquisa delas ja pede esses dados. */
    private static int earned(int tier) { for (int k = Math.min(3, tier); k > 0; k--) for (SuitType t : SuitType.values()) if (t.tier == k && t.enabled() && !t.specialist()) return k; return 0; }
    /** O projeto foi concluido ou, se o mundo o tirou da arvore, os que vinham antes dele foram. */
    public static boolean opened(RegistryAccess r, Set<ResourceLocation> have, ResourceLocation id) {
        if (have.contains(id)) return true; if (!removed(id)) return false; Set<ResourceLocation> up = new HashSet<>(); lift(r.registryOrThrow(ResearchNode.KEY), id, up, 0); return have.containsAll(up);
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
        PlayerData d = of(p); tier = Math.min(3, tier); // a MK4 rende dados da MK3
        double x = amount * ExoConfig.get(ExoConfig.DATA_MULTIPLIER); if (tier > 0 && DataCollectorItem.carried(p)) x *= 1 + ExoConfig.get(ExoConfig.COLLECTOR_BONUS);
        x += d.rest[tier]; int v = (int) Math.min(Integer.MAX_VALUE, x + 1e-6); d.rest[tier] = Math.max(0, x - v); // a sobra fica para a proxima vez: 1 ponto com +20% tambem conta
        if (v <= 0) return;
        d.data[tier] = (int) Math.min(Integer.MAX_VALUE, (long) d.data[tier] + v);
        Net.syncData(p); Net.gain(p, tier, v, reason);
    }

    /** A Mecatronica so entra com o Coletor de Dados por perto e uma peca de metal no corpo. */
    public static boolean field(ServerPlayer p) { return !ExoConfig.get(ExoConfig.COLLECTOR_REQUIRED) || DataCollectorItem.armored(p) && DataCollectorItem.carried(p); }

    /** Registra uma descoberta inedita; devolve true se era nova. */
    public static boolean discover(ServerPlayer p, ResourceLocation what, int tier, int amount, String reason) {
        if (!of(p).scanned.add(what)) return false;
        add(p, tier, amount, reason);
        return true;
    }

    private Research() {}
}

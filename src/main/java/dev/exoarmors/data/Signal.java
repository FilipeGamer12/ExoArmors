package dev.exoarmors.data;

import dev.exoarmors.ExoConfig;
import java.util.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Ate onde o sinal do servidor do Jervis chega com cada Range Booster, e quanto isso gasta neste conjunto de mods. */
public final class Signal {
    public static final int MAX = 3;
    /** Mods que geram muita energia, e os que geram um pouco mais do que o Gerador a Vapor. */
    private static final List<String> HEAVY = List.of("mekanismgenerators", "powah", "bigreactors", "biggerreactors", "draconicevolution", "fluxnetworks"), LIGHT = List.of("mekanism", "immersiveengineering", "enderio", "industrialforegoing", "createaddition", "create_new_age", "ad_astra");

    /** As dimensoes que o nivel 1 e o 2 cobrem por inteiro estao na configuracao; o 3 cobre qualquer uma. */
    public static boolean covers(int boost, ResourceKey<Level> d) { if (boost >= 3) return true; String s = d.location().toString(); return boost >= 1 && ExoConfig.get(ExoConfig.BOOST_1).contains(s) || boost >= 2 && ExoConfig.get(ExoConfig.BOOST_2).contains(s); }
    /** Quantas dimensoes de mods entram no alcance. */
    public static int worlds(int boost, Collection<ResourceKey<Level>> all) { int n = 0; for (var d : all) if (!d.location().getNamespace().equals("minecraft") && covers(boost, d)) n++; return n; }
    /** Multiplicador pelos mods de energia instalados. */
    public static double tech() { if (!ExoConfig.get(ExoConfig.BOOST_SCALES)) return 1; var m = ModList.get(); return HEAVY.stream().anyMatch(m::isLoaded) ? 3 : LIGHT.stream().anyMatch(m::isLoaded) ? 1.5 : 1; }
    /** Mais 15% por dimensao de mod, ate 4 vezes. */
    public static double reach(int boost, Collection<ResourceKey<Level>> all) { return ExoConfig.get(ExoConfig.BOOST_SCALES) ? Math.min(4, 1 + .15 * worlds(boost, all)) : 1; }
    public static int base(int boost) { return boost <= 0 ? 0 : ExoConfig.get(ExoConfig.BOOST_COST[Math.min(MAX, boost) - 1]); }
    /** FE/t a mais com este tanto de Range Boosters. */
    public static int cost(int boost, Collection<ResourceKey<Level>> all) { return boost <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE / 200, Math.round(base(boost) * tech() * reach(boost, all))); }
    private Signal() {}
}

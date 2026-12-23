package dev.exoarmors.compat;

import dev.exoarmors.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Integracoes opcionais. Cada classe so e carregada se o mod estiver presente. */
public final class Compat {
    public static void setup() {
        if (ModList.get().isLoaded("create")) run("Create", () -> CreateCompat.setup());
        if (ModList.get().isLoaded("ae2") || ModList.get().isLoaded("refinedstorage")) run("auto craft", NetCraft::setup);
        if (AdAstra.LOADED) run("Ad Astra", () -> AdAstraCompat.setup());
    }
    public static void capabilities(RegisterCapabilitiesEvent e) {
        if (ModList.get().isLoaded("ae2")) run("auto craft do AE2", () -> NetCraft.capabilities(e));
        if (ModList.get().isLoaded("mekanism")) run("Mekanism", () -> MekanismCompat.capabilities(e));
    }
    private static void run(String mod, Runnable r) {
        try { r.run(); ExoArmors.LOG.info("Integracao com {} ativa", mod); }
        catch (LinkageError | RuntimeException x) { ExoArmors.LOG.warn("Integracao com {} indisponivel nesta versao", mod, x); }
    }
    private Compat() {}
}

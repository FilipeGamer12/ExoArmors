package dev.exoarmors.client;

import dev.exoarmors.ExoArmors;
import dev.exoarmors.compat.PonderCompat;
import net.neoforged.fml.ModList;

/** Integracoes que so existem no cliente. */
final class ClientCompat {
    static void setup() {
        if (ModList.get().isLoaded("ponder")) try { PonderCompat.setup(); ExoArmors.LOG.info("Cenas do Ponder registradas"); }
        catch (LinkageError | RuntimeException x) { ExoArmors.LOG.warn("Ponder indisponivel nesta versao", x); }
    }
    private ClientCompat() {}
}

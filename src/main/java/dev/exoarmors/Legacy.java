package dev.exoarmors;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ate a 0.6.0 o mod se chamava ExoForge. Mundos e configuracoes daquela epoca continuam valendo: nada e apagado, so relido com o nome novo. */
public final class Legacy {
    static final String OLD = "exoforge";

    /** Blocos, itens, entidades e dados salvos com o nome antigo viram os de hoje. */
    static void aliases(List<DeferredRegister<?>> all) { for (DeferredRegister<?> r : all) for (var e : List.copyOf(r.getEntries())) r.addAlias(ResourceLocation.fromNamespaceAndPath(OLD, e.getId().getPath()), e.getId()); for (DeferredRegister<?> r : all) for (var e : List.copyOf(r.getEntries())) if (e.getId().getPath().startsWith("mk26_")) r.addAlias(ExoArmors.id(e.getId().getPath().replace("mk26", "mk22")), e.getId()); /* a DeepSea nasceu como MK2.2 nas betas da 1.3 */ }

    static void configs() { for (String t : new String[]{"server", "client"}) copy(FMLPaths.CONFIGDIR.get(), OLD + "-" + t + ".toml", ExoArmors.ID + "-" + t + ".toml"); }

    static void world(ServerAboutToStartEvent e) {
        Path root = e.getServer().getWorldPath(LevelResource.ROOT);
        for (String d : new String[]{"data", "DIM-1/data", "DIM1/data"}) copy(root.resolve(d), OLD + "_links.dat", ExoArmors.ID + "_links.dat");
        Path adv = e.getServer().getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR); if (!Files.isDirectory(adv)) return;
        try (var files = Files.newDirectoryStream(adv, "*.json")) { // conquistas ja feitas
            for (Path f : files) { String s = Files.readString(f); if (s.contains("\"" + OLD + ":") && !s.contains("\"" + ExoArmors.ID + ":")) Files.writeString(f, s.replace("\"" + OLD + ":", "\"" + ExoArmors.ID + ":")); }
        } catch (IOException x) { ExoArmors.LOG.warn("Conquistas antigas nao convertidas", x); }
    }

    /** Identificador guardado por uma versao antiga, com o nome de hoje. */
    public static ResourceLocation id(ResourceLocation r) {
        return r.getNamespace().equals(OLD) ? ExoArmors.id(r.getPath()) : r.getNamespace().equals(ExoArmors.ID) && r.getPath().equals("mk22_frame") ? ExoArmors.id("mk26_frame") : r;
    }
    private static void copy(Path dir, String from, String to) {
        Path a = dir.resolve(from), b = dir.resolve(to); if (!Files.isRegularFile(a) || Files.exists(b)) return;
        try { Files.copy(a, b); ExoArmors.LOG.info("{} aproveitado como {}", from, to); } catch (IOException x) { ExoArmors.LOG.warn("Nao foi possivel aproveitar {}", from, x); }
    }
    private Legacy() {}
}

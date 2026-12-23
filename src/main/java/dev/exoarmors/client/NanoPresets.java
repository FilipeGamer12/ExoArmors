package dev.exoarmors.client;

import com.google.gson.*;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.data.NanoDesign;
import dev.exoarmors.data.NanoDesign.Box;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/** Formas prontas da MK4, geradas por tools/nano.py, e as ferramentas nano. */
public final class NanoPresets {
    public record Variant(String id, List<Box> boxes) {}
    /** Na ordem dos conjuntos de NanoDesign: capacete, peito, costas, ombros, bracos, cintura, pernas e botas. */
    public static final List<List<Variant>> GROUPS = new ArrayList<>();
    public static final List<NanoDesign> TOOLS = new ArrayList<>();
    /** A primeira forma de cada conjunto: a MK4 de fabrica. */
    public static final NanoDesign DEFAULT;
    static {
        var path = net.neoforged.fml.ModList.get().getModFileById(ExoArmors.ID).getFile().findResource("assets", ExoArmors.ID, "nano", "presets.json");
        try (var in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject(); int g = 0;
            for (JsonElement e : o.getAsJsonArray("groups")) { List<Variant> l = new ArrayList<>(); for (JsonElement v : e.getAsJsonObject().getAsJsonArray("variants")) l.add(new Variant(v.getAsJsonObject().get("id").getAsString(), boxes(v, g))); GROUPS.add(l); g++; }
            for (JsonElement e : o.getAsJsonArray("tools")) TOOLS.add(new NanoDesign(boxes(e, 0)));
        } catch (IOException e) { throw new UncheckedIOException(e); }
        List<Box> all = new ArrayList<>(); for (var l : GROUPS) all.addAll(l.get(0).boxes); DEFAULT = new NanoDesign(all);
    }
    private static List<Box> boxes(JsonElement e, int group) {
        List<Box> l = new ArrayList<>();
        for (JsonElement q : e.getAsJsonObject().getAsJsonArray("boxes")) { JsonArray a = q.getAsJsonArray(); float[] f = new float[13]; for (int i = 0; i < 13; i++) f[i] = a.get(i).getAsFloat(); l.add(new Box((int) f[0], group, (int) f[1], (int) f[2], (int) f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[10], f[11], f[12]).clean()); }
        return l;
    }
    private NanoPresets() {}
}

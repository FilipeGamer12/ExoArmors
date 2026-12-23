package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.*;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Modulos instalados numa peca: nivel de cada um e quais estao desligados. Imutavel. */
public record Modules(Map<SuitModule, Integer> levels, Set<SuitModule> off) {
    public static final Modules NONE = new Modules(Map.of(), Set.of());
    public static final Codec<Modules> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("levels").forGetter(m -> { Map<String, Integer> l = new HashMap<>(); m.levels.forEach((k, v) -> l.put(k.saved(), v)); return l; }),
            Codec.STRING.listOf().optionalFieldOf("off", List.of()).forGetter(m -> m.off.stream().map(SuitModule::saved).toList())
    ).apply(i, Modules::read));
    /** Um modulo de addon que nao esta mais instalado e ignorado, sem perder a peca. */
    private static Modules read(Map<String, Integer> l, List<String> o) {
        Map<SuitModule, Integer> m = new HashMap<>(); l.forEach((k, v) -> { SuitModule q = SuitModule.of(k); if (q != null) m.put(q, v); });
        Set<SuitModule> off = new HashSet<>(); for (String k : o) { SuitModule q = SuitModule.of(k); if (q != null) off.add(q); } return new Modules(m, off);
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, Modules> STREAM = StreamCodec.composite(
            ByteBufCodecs.<RegistryFriendlyByteBuf, SuitModule, Integer, Map<SuitModule, Integer>>map(HashMap::new, SuitModule.STREAM.cast(), ByteBufCodecs.VAR_INT.cast()), Modules::levels,
            SuitModule.STREAM.apply(ByteBufCodecs.list()).cast(), m -> List.copyOf(m.off), (l, o) -> new Modules(l, new HashSet<>(o)));

    public Modules { levels = Map.copyOf(levels); off = Set.copyOf(off); }
    public static Modules of(ItemStack s) { return s.getOrDefault(Reg.MODULES.get(), NONE); }
    public int level(SuitModule m) { return levels.getOrDefault(m, 0); }
    public boolean on(SuitModule m) { return levels.containsKey(m) && !off.contains(m); }
    public List<SuitModule> list() { return levels.keySet().stream().sorted().toList(); }
    /** Vagas ocupadas; os modulos livres nao contam. */
    public int used() { return (int) levels.keySet().stream().filter(m -> !m.free).count(); }
    /** Reator instalado e ligado. */
    public boolean powered() { for (SuitModule m : levels.keySet()) if (m.reactor() && on(m)) return true; return false; }
    public Modules with(SuitModule m, int level) {
        Map<SuitModule, Integer> l = new HashMap<>(levels); Set<SuitModule> o = new HashSet<>(off);
        if (level > 0) l.put(m, level); else { l.remove(m); o.remove(m); }
        return new Modules(l, o);
    }
    public Modules toggled(SuitModule m) { Set<SuitModule> o = new HashSet<>(off); if (!o.remove(m)) o.add(m); return new Modules(levels, o); }

    /** Vagas de modulos (tipos diferentes) que a peca aceita. */
    public static int room(SuitType t) { return ExoConfig.get(ExoConfig.of(t).moduleSlots); }
    /** Nivel em uso: instalado, ligado, permitido na configuracao e com a armadura energizada. */
    public static int active(LivingEntity e, SuitModule m) {
        for (int i = 0; i < 4; i++) {
            if (!m.fits(i)) continue;
            ItemStack s = e.getItemBySlot(Suit.SLOTS[i]);
            if (!s.has(Reg.MODULES.get()) || Suit.type(s) == null || Suit.type(s).tier < m.tier) continue;
            Modules k = of(s);
            if (k.on(m) && ExoConfig.get(m.config().enabled) && (Suit.energy(e) > 0 || e instanceof Player p && p.isCreative())) return Math.min(k.level(m), ExoConfig.get(m.config().max));
        }
        return 0;
    }
    /** Por que o modulo nao entra na peca, ou null se entra. */
    public static String refusal(ItemStack armor, int slot, SuitModule m) {
        SuitType t = Suit.type(armor); if (t == null) return "module_piece";
        Modules k = of(armor);
        return !ExoConfig.get(m.config().enabled) ? "module_disabled" : !m.fits(slot) ? "module_piece" : t.tier < m.tier ? "module_tier" : m == SuitModule.HEAT_VISION && t.tier >= 3 ? "module_builtin" : m.reactor() && k.levels.keySet().stream().anyMatch(q -> q != m && q.reactor()) ? "module_reactor" : k.level(m) >= ExoConfig.get(m.config().max) ? "module_max" : k.level(m) == 0 && !m.free && k.used() >= room(t) ? "module_room" : null;
    }
}

package dev.exoarmors.data;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Planeja uma montagem completa: o que falta e pode ser fabricado vira etapa antes da peca final. */
public final class Assembler {
    /** Uma etapa. paid = materiais tirados do estoque; uses = pecas fabricadas em etapas anteriores do mesmo pedido. */
    public record Job(ItemStack out, int time, int energy, Map<Item, Integer> paid, Map<Item, Integer> uses, int station) {
        public Job(ItemStack out, int time, int energy, Map<Item, Integer> paid, Map<Item, Integer> uses) { this(out, time, energy, paid, uses, 0); }
        CompoundTag save(HolderLookup.Provider r) { CompoundTag t = new CompoundTag(); t.put("out", out.save(r)); t.putInt("time", time); t.putInt("energy", energy); t.put("paid", write(paid)); t.put("uses", write(uses)); t.putInt("station", station); return t; }
        static Job load(CompoundTag t, HolderLookup.Provider r) { return new Job(ItemStack.parseOptional(r, t.getCompound("out")), t.getInt("time"), t.getInt("energy"), read(t.getCompound("paid")), read(t.getCompound("uses")), t.getInt("station")); }
    }
    /** Pedido na fila: etapas que faltam e pecas intermediarias ja prontas. A ultima etapa e o resultado. */
    public static final class Order {
        public final List<Job> jobs = new ArrayList<>(); public final Map<Item, Integer> stash = new HashMap<>();
        /** Bloco da rede que encomendou e recebe o resultado; nulo nos pedidos de jogadores. */
        public net.minecraft.core.BlockPos home; /** Quem pediu; nulo se foi uma rede. */ public UUID by;
        public Order(List<Job> l) { jobs.addAll(l); }
        public ItemStack result() { return jobs.get(jobs.size() - 1).out(); }
        public CompoundTag save(HolderLookup.Provider r) { CompoundTag t = new CompoundTag(); ListTag l = new ListTag(); jobs.forEach(j -> l.add(j.save(r))); t.put("jobs", l); t.put("stash", write(stash)); if (home != null) t.putLong("home", home.asLong()); if (by != null) t.putUUID("by", by); return t; }
        public static Order load(CompoundTag t, HolderLookup.Provider r) {
            List<Job> l = new ArrayList<>(); for (Tag q : t.getList("jobs", Tag.TAG_COMPOUND)) { Job j = Job.load((CompoundTag) q, r); if (!j.out().isEmpty()) l.add(j); }
            Order o = new Order(l); o.stash.putAll(read(t.getCompound("stash"))); if (t.contains("home")) o.home = net.minecraft.core.BlockPos.of(t.getLong("home")); if (t.hasUUID("by")) o.by = t.getUUID("by"); return l.isEmpty() ? null : o;
        }
    }
    static CompoundTag write(Map<Item, Integer> m) { CompoundTag t = new CompoundTag(); m.forEach((i, n) -> t.putInt(BuiltInRegistries.ITEM.getKey(i).toString(), n)); return t; }
    static Map<Item, Integer> read(CompoundTag t) { Map<Item, Integer> m = new HashMap<>(); for (String k : t.getAllKeys()) { Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(k)); if (i != Items.AIR) m.put(i, t.getInt(k)); } return m; }

    private final List<AssemblyRecipe> all; private final Predicate<AssemblyRecipe> open; private final boolean parts;
    private Map<Item, Integer> have, made = new HashMap<>(); private List<Job> jobs = new ArrayList<>();
    private Assembler(Map<Item, Integer> have, List<AssemblyRecipe> all, Predicate<AssemblyRecipe> open, boolean parts) { this.have = new HashMap<>(have); this.all = all; this.open = open; this.parts = parts; }

    /** Etapas para fazer a receita, ou null se faltar material. Em caso de sucesso desconta os materiais de have. */
    public static List<Job> plan(AssemblyRecipe r, int times, Map<Item, Integer> have, List<AssemblyRecipe> all, Predicate<AssemblyRecipe> open, boolean parts) {
        Assembler a = new Assembler(have, all, open, parts);
        if (!a.make(r, times, new HashSet<>())) return null;
        have.clear(); have.putAll(a.have);
        return a.jobs;
    }
    /** Itens a encomendar a rede para a montagem sair, ou nulo se nem com ela da. net: o que a rede fabrica. */
    public static Map<Item, Integer> missing(AssemblyRecipe r, int times, Map<Item, Integer> have, List<AssemblyRecipe> all, Predicate<AssemblyRecipe> open, boolean parts, Set<Item> net) {
        Assembler a = new Assembler(have, all, open, parts); a.grid = net; return a.make(r, times, new HashSet<>()) ? a.want : null;
    }
    private Set<Item> grid = Set.of(); private Map<Item, Integer> want = new HashMap<>();
    /** Fabrica exatamente a quantidade pedida de um ingrediente; serve para a tela saber o que e fabricavel. */
    private boolean make(AssemblyRecipe r, int times, Set<AssemblyRecipe> busy) {
        if (!open.test(r) || !busy.add(r)) return false;
        Map<Item, Integer> paid = new HashMap<>(), uses = new HashMap<>();
        for (SizedIngredient in : r.ingredients()) {
            int left = in.count() * times;
            for (ItemStack o : in.ingredient().getItems()) { left -= grab(made, uses, o.getItem(), left); left -= grab(have, paid, o.getItem(), left); }
            if (left > 0 && !grid.isEmpty()) for (ItemStack o : in.ingredient().getItems()) if (grid.contains(o.getItem())) { want.merge(o.getItem(), left, Integer::sum); left = 0; break; }
            if (left > 0 && parts) for (AssemblyRecipe q : all) {
                if (!in.ingredient().test(q.result())) continue;
                Map<Item, Integer> h = new HashMap<>(have), m = new HashMap<>(made), w = new HashMap<>(want); List<Job> j = new ArrayList<>(jobs);
                if (make(q, (left + q.result().getCount() - 1) / q.result().getCount(), busy)) { left -= grab(made, uses, q.result().getItem(), left); break; }
                have = h; made = m; jobs = j; want = w;
            }
            if (left > 0) { busy.remove(r); return false; }
        }
        busy.remove(r);
        ItemStack out = r.result().copyWithCount(r.result().getCount() * times);
        jobs.add(new Job(out, Math.max(1, Math.min(30_000, r.time() * times)), (int) Math.min(Integer.MAX_VALUE, (long) r.energy() * times), paid, uses, r.station()));
        made.merge(out.getItem(), out.getCount(), Integer::sum);
        return true;
    }
    private static int grab(Map<Item, Integer> from, Map<Item, Integer> to, Item i, int max) {
        int n = Math.min(max, from.getOrDefault(i, 0)); if (n <= 0) return 0;
        from.merge(i, -n, Integer::sum); to.merge(i, n, Integer::sum); return n;
    }
}

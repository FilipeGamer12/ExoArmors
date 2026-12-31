package dev.exoarmors.block;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import dev.exoarmors.*;
import dev.exoarmors.compat.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.*;

public class BenchBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUTS = 18, OUTPUT = 18, OUTPUTS = 6, MAX_ORDERS = 10;
    public final ExoEnergy energy = new ExoEnergy(() -> ExoConfig.get(ExoConfig.BENCH_CAPACITY), true, false, this::setChanged);
    public final ItemStackHandler items = new ItemStackHandler(INPUTS + OUTPUTS) {
        @Override protected void onContentsChanged(int s) { setChanged(); }
    };
    /** Visao para canos e redes: entra nas entradas, sai so da saida. */
    public final IItemHandler automation = new IItemHandler() {
        public int getSlots() { return items.getSlots(); }
        public ItemStack getStackInSlot(int s) { return items.getStackInSlot(s); }
        public ItemStack insertItem(int s, ItemStack st, boolean sim) { return s < INPUTS ? items.insertItem(s, st, sim) : st; }
        public ItemStack extractItem(int s, int n, boolean sim) { return s >= OUTPUT ? items.extractItem(s, n, sim) : ItemStack.EMPTY; }
        public int getSlotLimit(int s) { return items.getSlotLimit(s); }
        public boolean isItemValid(int s, ItemStack st) { return s < INPUTS; }
    };
    /** O estoque visto de um lado; quem entrega padroes de auto craft nao o enxerga, para nao largar os itens ali. */
    public IItemHandler stock(BlockPos at, net.minecraft.core.Direction d) { return d != null && level != null && NetCraft.pushes(level, at.relative(d), d.getOpposite()) ? null : automation; }
    /** Fila de pedidos; o primeiro esta em andamento. Os materiais saem do estoque quando o pedido entra. */
    private final List<Assembler.Order> orders = new ArrayList<>();
    private int progress, spent;
    /** Opcao da tela: armaduras prontas vao pelo cabo para uma doca com vaga. */
    public boolean toDock;
    /** 0 parada ou montando, 1 sem energia, 2 sem estacao livre, 3 saida cheia. */
    private int stall; public int state() { return job() == null ? 0 : stall > 0 ? 2 : 1; } public float progress() { Assembler.Job j = job(); return j == null ? 0 : progress / (float) Math.max(1, j.time()); }
    /** A estacao ligada que serve para este nivel: a que ja trabalha aqui, ou a mais simples que estiver livre. */
    private FabBlockEntity fab(int tier, boolean any) { if (!(level instanceof ServerLevel l)) return null; return net.get(l, worldPosition).fabs().stream().filter(f -> !f.isRemoved() && f.tier() >= tier && (any || f.free(worldPosition))).min(Comparator.comparingInt((FabBlockEntity f) -> f.free(worldPosition) && !f.job.isEmpty() ? 0 : 1).thenComparingInt(f -> f.powered() ? 0 : 1).thenComparingInt(FabBlockEntity::tier)).orElse(null); }
    private boolean served(int tier) { return tier <= 0 || !ExoConfig.get(ExoConfig.NEED_STATION) || fab(tier, true) != null; }
    private boolean online() { if (!ExoConfig.get(ExoConfig.MK4_SERVER)) return true; if (level instanceof ServerLevel l) for (ServerBlockEntity s : net.get(l, worldPosition).servers()) if (s.on) return true; return false; }
    private Assembler.Job job() { return orders.isEmpty() ? null : orders.get(0).jobs.get(0); }

    private final ExoNet.Cache net = new ExoNet.Cache();
    /** Energia da bancada somada a das docas ligadas: tudo conta para montar e pesquisar. */
    private long pool(boolean max) {
        long t = max ? energy.getMaxEnergyStored() : energy.getEnergyStored();
        if (level instanceof ServerLevel l) for (DockBlockEntity d : net.get(l, worldPosition).docks()) t += max ? d.energy.getMaxEnergyStored() : d.energy.getEnergyStored();
        return t;
    }
    private int total(boolean max) { return (int) Math.min(Integer.MAX_VALUE, pool(max)); }
    private boolean pay(int n) {
        if (pool(false) < n) return false;
        int own = Math.min(n, energy.getEnergyStored()); energy.use(own); n -= own;
        if (n > 0 && level instanceof ServerLevel l) for (DockBlockEntity d : net.get(l, worldPosition).docks()) { int k = Math.min(n, d.energy.getEnergyStored()); d.energy.use(k); n -= k; }
        return true;
    }

    public final ContainerData sync = new ContainerData() {
        public int get(int i) {
            return switch (i) {
                case 0 -> total(false) & 0xFFFF; case 1 -> total(false) >>> 16;
                case 2 -> total(true) & 0xFFFF; case 3 -> total(true) >>> 16;
                case 4 -> progress; case 5 -> job() == null ? 0 : job().time(); case 7 -> stall; case 8 -> (toDock ? 1 : 0) | (online() ? 2 : 0) | (fab(1, true) != null ? 4 : 0) | (fab(2, true) != null ? 8 : 0) | (ExoConfig.get(ExoConfig.NEED_STATION) ? 0 : 12); default -> job() == null ? 0 : Item.getId(job().out().getItem());
            };
        }
        public void set(int i, int v) {}
        public int getCount() { return 9; }
    };

    public BenchBlockEntity(BlockPos p, BlockState s) { super(Reg.BENCH_BE.get(), p, s); }

    /** Cliente: o que esta sendo montado, o andamento e a energia, para a tela e a impressora do modelo. */
    public ItemStack shown = ItemStack.EMPTY; public float done, fill; public long shownAt; public int shownTime;
    private ItemStack sent = ItemStack.EMPTY; private int sentFill = -1;
    /** Conta ao cliente quando a peca muda e, no meio do trabalho, uma vez por segundo. */
    private void publish() {
        Assembler.Job j = job(); ItemStack now = j == null ? ItemStack.EMPTY : j.out(); int f = (int) (20 * pool(false) / Math.max(1, pool(true)));
        if (ItemStack.isSameItem(now, sent) && now.isEmpty() == sent.isEmpty() && f == sentFill && (j == null || level.getGameTime() % 20 != 0)) return;
        sent = now.copy(); sentFill = f; level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) {
        CompoundTag t = new CompoundTag(); Assembler.Job j = job(); t.putFloat("fill", level == null || level.isClientSide ? 0 : pool(false) / (float) Math.max(1, pool(true)));
        if (j != null) { t.put("shown", j.out().copyWithCount(1).saveOptional(r)); t.putFloat("done", progress / (float) Math.max(1, j.time())); t.putInt("time", j.time()); }
        return t;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void handleUpdateTag(CompoundTag t, HolderLookup.Provider r) { fill = t.getFloat("fill"); shown = ItemStack.parseOptional(r, t.getCompound("shown")); done = t.getFloat("done"); shownTime = t.getInt("time"); shownAt = level == null ? 0 : level.getGameTime(); }
    @Override public void onDataPacket(Connection c, ClientboundBlockEntityDataPacket p, HolderLookup.Provider r) { handleUpdateTag(p.getTag(), r); }

    void tick() {
        if (level.getGameTime() % 40 == 0) BenchBlock.widen(level, worldPosition, getBlockState()); // bancadas de antes da 0.6.0 ganham a segunda metade
        if (level.getGameTime() % 5 == 0) publish();
        await();
        Assembler.Job j = job(); if (j == null) { stall = 0; return; }
        FabBlockEntity f = j.station() > 0 ? fab(j.station(), false) : null; if (j.station() > 0 && f == null && ExoConfig.get(ExoConfig.NEED_STATION)) { stall = 2; return; }
        if (progress < j.time()) {
            int due = (int) ((long) j.energy() * (progress + 1) / j.time()) - spent;
            boolean draws = f != null && j.energy() > 0; if (draws && !f.powered()) { stall = 4; return; } if (!pay(due)) { stall = 1; return; } if (draws) f.energy.use(FabBlockEntity.cost(f.tier())); stall = 0; // no criativo a montagem nao custa
            spent += due; progress++; setChanged(); if (f != null) { f.work(worldPosition, j.out(), progress, j.time()); ExoNet.pulse((ServerLevel) level, worldPosition, f.getBlockPos(), .75f, ItemStack.EMPTY); }
            if (f == null && level instanceof ServerLevel sl && progress % 6 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + .5, worldPosition.getY() + 1.05, worldPosition.getZ() + .5, 4, .25, .05, .25, .05);
                if (progress % 24 == 0) sl.playSound(null, worldPosition, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, .35f, 1.4f);
            }
        } else {
            Assembler.Order o = orders.get(0); Map<Item, Integer> stash = new HashMap<>(o.stash);
            j.uses().forEach((i, n) -> stash.merge(i, -n, Integer::sum));
            boolean last = o.jobs.size() == 1;
            if (last) { // entrega o resultado e a sobra das pecas intermediarias; sem espaco, espera
                List<ItemStack> out = stacks(stash); out.add(0, j.out().copy());
                if (o.home != null) { // encomenda de uma rede: volta para ela; o que nao couber fica na saida
                    if (level.getGameTime() % 10 != 0) return; ItemStack rest = NetCraft.insert((ServerLevel) level, o.home, out.get(0));
                    if (rest.isEmpty()) out.remove(0); else if (rest.getCount() < out.get(0).getCount()) { o.jobs.set(0, new Assembler.Job(rest, j.time(), 0, Map.of(), Map.of())); progress = j.time(); setChanged(); return; }
                }
                if (toDock && o.home == null && fits(out.subList(1, out.size())) && ship(out.get(0), o.by, f)) out.remove(0);
                if (!deliver(out)) { stall = 3; return; }
                orders.remove(0); level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, .6f, 1.6f);
            } else { stash.merge(j.out().getItem(), j.out().getCount(), Integer::sum); o.stash.clear(); o.stash.putAll(stash); o.jobs.remove(0); }
            if (f != null) f.finish(); stall = 0; progress = spent = 0; changed = true; setChanged();
        }
    }
    /** Manda a peca pelo cabo: Doca MK1 para a MK1, as outras docas para as demais. Falso se nenhuma tem lugar. */
    private boolean ship(ItemStack s, UUID who, FabBlockEntity f) {
        if (!(s.getItem() instanceof ExoArmorItem) || !(level instanceof ServerLevel l)) return false; ExoNet.View v = net.get(l, worldPosition); BlockEntity to = null;
        for (RackBlockEntity r : v.racks()) if (to == null && !r.isRemoved() && r.receive(s, who)) to = r; for (DockBlockEntity d : v.docks()) if (to == null && !d.isRemoved() && d.receive(s, who)) to = d;
        if (to == null) return false; ExoNet.pulse(l, f == null ? worldPosition : f.getBlockPos(), to.getBlockPos(), 0, s.copy());
        if (who != null && l.getServer().getPlayerList().getPlayer(who) instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("message.exoarmors.shipped", s.getHoverName()).withColor(0x46D6C4), true); return true;
    }
    /** A fila mudou desde o ultimo envio para a tela. */
    public boolean changed;
    private static List<ItemStack> stacks(Map<Item, Integer> m) {
        List<ItemStack> l = new ArrayList<>();
        m.forEach((i, n) -> { for (int left = n, k; left > 0; left -= k) { k = Math.min(left, i.getDefaultMaxStackSize()); l.add(new ItemStack(i, k)); } });
        return l;
    }
    private boolean fits(List<ItemStack> l) { ItemStackHandler t = new ItemStackHandler(OUTPUTS); for (int i = 0; i < OUTPUTS; i++) t.setStackInSlot(i, items.getStackInSlot(OUTPUT + i).copy()); for (ItemStack s : l) if (!ItemHandlerHelper.insertItemStacked(t, s, false).isEmpty()) return false; return true; }
    private boolean deliver(List<ItemStack> l) {
        ItemStackHandler t = new ItemStackHandler(OUTPUTS); for (int i = 0; i < OUTPUTS; i++) t.setStackInSlot(i, items.getStackInSlot(OUTPUT + i).copy());
        for (ItemStack s : l) if (!ItemHandlerHelper.insertItemStacked(t, s, false).isEmpty()) return false;
        for (int i = 0; i < OUTPUTS; i++) items.setStackInSlot(OUTPUT + i, t.getStackInSlot(i));
        return true;
    }
    /** Tudo que um pedido ainda segura: materiais das etapas que faltam e pecas ja feitas. */
    private static List<ItemStack> held(Assembler.Order o) { Map<Item, Integer> m = new HashMap<>(o.stash); o.jobs.forEach(j -> j.paid().forEach((i, n) -> m.merge(i, n, Integer::sum))); return stacks(m); }
    /** Bancada quebrada: devolve os materiais de todos os pedidos. */
    List<ItemStack> empty() { List<ItemStack> l = new ArrayList<>(); orders.forEach(o -> l.addAll(held(o))); orders.clear(); return l; }
    /** Os pedidos e, no fim e com zero etapas, o que espera a rede fabricar. */
    public List<Net.Step> queue() { List<Net.Step> l = new ArrayList<>(orders.stream().map(o -> new Net.Step(o.result(), o.jobs.size())).toList()); waits.forEach(w -> l.add(new Net.Step(w.out, 0))); return l; }

    // ---- Auto craft: a rede encomenda a bancada
    /** Pesquisas de quem ja usou a bancada: e o que ela pode montar sem ninguem por perto. */
    private final Set<ResourceLocation> known = new HashSet<>();
    private void learn(Player p) { int n = known.size(); known.addAll(Research.of(p).unlocked); if (p.isCreative()) known.addAll(Research.tree(p.level().registryAccess()).keySet()); if (known.size() != n) setChanged(); }
    /** Itens entregues por um provedor de padroes. out e quantity: resultado esperado, ou nulo se o provedor nao diz. home: o provedor. */
    public boolean accept(Map<Item, Integer> in, Item out, int quantity, BlockPos home, boolean simulate) {
        if (orders.size() >= MAX_ORDERS - 2 || in.isEmpty()) return false; // sobra lugar para os jogadores
        int sum = in.values().stream().mapToInt(Integer::intValue).sum();
        for (var h : AssemblyRecipe.all(level)) {
            AssemblyRecipe r = h.value(); if (out != null && !r.result().is(out)) continue;
            int one = r.ingredients().stream().mapToInt(SizedIngredient::count).sum(), k = out != null ? quantity / r.result().getCount() : one == 0 ? 0 : sum / one;
            if (k < 1 || k * r.result().getCount() > r.result().getMaxStackSize() || out != null && quantity % r.result().getCount() != 0 || one * k != sum || !exact(r, k, in)) continue;
            if (r.research().isPresent() && ExoConfig.get(ExoConfig.REQUIRE_RESEARCH) && !Research.opened(level.registryAccess(), known, r.research().get())) continue;
            if (!served(r.station())) continue;
            if (!simulate) { Assembler.Order o = new Assembler.Order(List.of(new Assembler.Job(r.result().copyWithCount(r.result().getCount() * k), Math.max(1, Math.min(30_000, r.time() * k)), (int) Math.min(Integer.MAX_VALUE, (long) r.energy() * k), new HashMap<>(in), Map.of(), r.station()))); o.home = home; orders.add(o); changed = true; setChanged(); }
            return true;
        }
        return false;
    }
    private static boolean exact(AssemblyRecipe r, int k, Map<Item, Integer> in) {
        Map<Item, Integer> m = new HashMap<>(in);
        for (SizedIngredient i : r.ingredients().stream().sorted(Comparator.comparingInt(q -> q.ingredient().getItems().length)).toList()) {
            int left = i.count() * k; for (ItemStack o : i.ingredient().getItems()) { int n = Math.min(left, m.getOrDefault(o.getItem(), 0)); if (n > 0) { m.merge(o.getItem(), -n, Integer::sum); left -= n; } } if (left > 0) return false;
        }
        return m.values().stream().allMatch(n -> n == 0);
    }

    // ---- Auto craft: a bancada encomenda a rede
    private static final class Wait { final UUID who; final AssemblyRecipe recipe; final int times; final ItemStack out; final long until; final List<java.util.function.Supplier<Boolean>> asked = new ArrayList<>(); Wait(UUID w, AssemblyRecipe r, int t, long u) { who = w; recipe = r; times = t; until = u; out = r.result().copyWithCount(r.result().getCount() * t); } }
    private final List<Wait> waits = new ArrayList<>();
    public Set<Item> craftable(Player p, Set<Item> among) { Set<Item> s = new HashSet<>(); if (ExoConfig.get(ExoConfig.BENCH_ASKS)) sources(p).forEach(q -> q.craftable(among, s)); return s; }
    /** Falta material, mas a rede sabe fazer: encomenda e deixa o pedido esperando. */
    private boolean ask(ServerPlayer p, AssemblyRecipe r, int times) {
        if (!ExoConfig.get(ExoConfig.BENCH_ASKS) || orders.size() + waits.size() >= MAX_ORDERS) return false;
        List<AssemblyRecipe> all = recipes(p); Set<Item> used = new HashSet<>(); all.forEach(q -> q.ingredients().forEach(i -> { for (ItemStack s : i.ingredient().getItems()) used.add(s.getItem()); }));
        Set<Item> net = craftable(p, used); if (net.isEmpty()) return false;
        Map<Item, Integer> need = Assembler.missing(r, times, supply(p), all, q -> q.research().map(i -> Research.unlocked(p, i)).orElse(true), ExoConfig.get(ExoConfig.BENCH_AUTO_PARTS), net); if (need == null || need.isEmpty()) return false;
        Wait w = new Wait(p.getUUID(), r, times, level.getGameTime() + 24_000); List<MaterialSource> src = sources(p);
        for (var e : need.entrySet()) { java.util.function.Supplier<Boolean> a = null; for (MaterialSource s : src) if ((a = s.request((ServerLevel) level, e.getKey(), e.getValue())) != null) break; if (a == null) return false; w.asked.add(a); }
        waits.add(w); changed = true; p.displayClientMessage(Component.translatable("message.exoarmors.asked", w.out.getHoverName()).withColor(0x46D6C4), true); return true;
    }
    private void await() {
        if (waits.isEmpty() || level.getGameTime() % 10 != 0) return;
        for (Iterator<Wait> i = waits.iterator(); i.hasNext(); ) {
            Wait w = i.next(); ServerPlayer p = level.getServer().getPlayerList().getPlayer(w.who); boolean no = false; for (var a : w.asked) no |= Boolean.FALSE.equals(a.get());
            if (no || level.getGameTime() > w.until) { i.remove(); changed = true; if (p != null) p.displayClientMessage(Component.translatable("message.exoarmors.fail.asked", w.out.getHoverName()).withColor(0xFF6B5A), true); continue; }
            if (p != null && p.level() == level && orders.size() < MAX_ORDERS && order(p, w.recipe, w.times, true)) { i.remove(); changed = true; }
        }
    }

    /** As armaduras das docas ligadas que este jogador pode usar; as trancadas de outros ficam de fora. */
    public Net.Suits suits(ServerPlayer p) {
        List<Net.Stored> l = new ArrayList<>(); int n = 0; if (!(level instanceof ServerLevel w)) return new Net.Suits(l, 0); ExoNet.View v = net.get(w, worldPosition);
        for (DockBlockEntity d : v.docks()) { if (d.isRemoved() || !d.owner.admits(p.getUUID())) continue; n++; for (int b = 0; b < d.bays && l.size() < 40; b++) if (d.pieces(b) > 0) { int k = b; l.add(new Net.Stored(d.title(), b + 1, java.util.stream.IntStream.range(0, 4).mapToObj(i -> d.get(k, i).copy()).toList())); } }
        for (RackBlockEntity r : v.racks()) { if (r.isRemoved() || !r.owner.admits(p.getUUID())) continue; n++; if (r.kind() != null && l.size() < 40) l.add(new Net.Stored(Component.translatable("block.exoarmors.suit_rack"), 0, java.util.stream.IntStream.range(0, 4).mapToObj(i -> r.items.getStackInSlot(i).copy()).toList())); }
        return new Net.Suits(l, n);
    }

    // ---- Materiais ----
    private List<MaterialSource> sources(Player p) {
        List<MaterialSource> l = new ArrayList<>();
        l.add(MaterialSource.of(new RangedWrapper(items, 0, INPUTS)));
        l.add(MaterialSource.of(new PlayerMainInvWrapper(p.getInventory())));
        if (ExoConfig.get(ExoConfig.BENCH_USES_NEIGHBORS)) {
            List<BlockPos> own = BenchBlock.whole(level, worldPosition, getBlockState()) ? List.of(worldPosition, BenchBlock.other(getBlockState(), worldPosition)) : List.of(worldPosition);
            for (BlockPos q : own) MaterialSource.neighbors((ServerLevel) level, q, own, p, l);
        }
        return l;
    }

    public Map<Item, Integer> supply(Player p) {
        Object2IntOpenHashMap<Item> m = new Object2IntOpenHashMap<>();
        sources(p).forEach(s -> s.collect(m));
        return m;
    }

    private static boolean take(List<SizedIngredient> need, List<MaterialSource> src) {
        // Simula tudo antes de consumir; os ingredientes ja reservados contam para os proximos.
        Object2IntOpenHashMap<Item> have = new Object2IntOpenHashMap<>();
        src.forEach(s -> s.collect(have));
        List<Map.Entry<Item, Integer>> plan = new ArrayList<>();
        for (SizedIngredient in : need) {
            int left = in.count();
            for (ItemStack opt : in.ingredient().getItems()) {
                int n = Math.min(left, have.getInt(opt.getItem()));
                if (n > 0) { have.addTo(opt.getItem(), -n); plan.add(Map.entry(opt.getItem(), n)); left -= n; }
                if (left <= 0) break;
            }
            if (left > 0) return false;
        }
        for (var e : plan) {
            int left = e.getValue();
            for (MaterialSource s : src) { if (left <= 0) break; left -= s.extract(e.getKey(), left); }
        }
        return true;
    }

    // ---- Acoes vindas da tela ----
    public void craft(ServerPlayer p, ResourceLocation id, int times) {
        var h = Variants.find(p.level(), id); if (h == null) return; AssemblyRecipe r = h.value(); SuitType off = SuitType.of(r.result()); if (off != null && !off.enabled()) { fail(p, "suit_disabled"); return; }
        if (r.research().isPresent() && !Research.unlocked(p, r.research().get())) { fail(p, "locked"); return; }
        int n = Mth.clamp(times, 1, r.result().getMaxStackSize() / r.result().getCount());
        if (order(p, r, n, true) || ask(p, r, n) || order(p, r, n, false)) Net.sendSupply(p, this);
    }
    /** Encomenda as quatro pecas da mesma armadura; as que nao tiverem material ficam de fora. */
    public void suit(ServerPlayer p, ResourceLocation id) {
        if (!(p.level().getRecipeManager().byKey(id).map(RecipeHolder::value).orElse(null) instanceof AssemblyRecipe r) || !(r.result().getItem() instanceof ExoArmorItem a)) return;
        int n = 0;
        for (AssemblyRecipe q : recipes(p)) if (q.result().getItem() instanceof ExoArmorItem b && b.suit == a.suit) {
            if (q.research().isPresent() && !Research.unlocked(p, q.research().get())) { fail(p, "locked"); return; }
            if (order(p, q, 1, true) || ask(p, q, 1) || order(p, q, 1, false)) n++; else break;
        }
        p.displayClientMessage(Component.translatable("message.exoarmors.ordered", n).withColor(n == 4 ? 0x46D6C4 : 0xFFC23C), true);
        Net.sendSupply(p, this);
    }
    private static List<AssemblyRecipe> recipes(Player p) { return Variants.plans(p.level(), Research.of(p)); }
    private boolean order(ServerPlayer p, AssemblyRecipe r, int times, boolean quiet) {
        if (orders.size() >= MAX_ORDERS) { if (!quiet) fail(p, "queue"); return false; }
        if (!served(r.station())) { if (!quiet) fail(p, r.station() == 2 ? "station2" : "station"); return false; }
        List<Assembler.Job> jobs;
        if (p.isCreative()) jobs = List.of(new Assembler.Job(r.result().copyWithCount(r.result().getCount() * times), 20, 0, Map.of(), Map.of(), r.station()));
        else {
            List<MaterialSource> src = sources(p); Object2IntOpenHashMap<Item> have = new Object2IntOpenHashMap<>(); src.forEach(s -> s.collect(have));
            jobs = Assembler.plan(r, times, have, recipes(p), q -> q.research().map(i -> Research.unlocked(p, i)).orElse(true), ExoConfig.get(ExoConfig.BENCH_AUTO_PARTS));
            if (jobs == null) { if (!quiet) fail(p, "materials"); return false; }
            List<Assembler.Job> got = new ArrayList<>();
            for (Assembler.Job j : jobs) { // anota so o que realmente saiu: uma rede pode recusar no ultimo instante
                Map<Item, Integer> paid = new HashMap<>(); boolean ok = true;
                for (var e : j.paid().entrySet()) { int left = e.getValue(); for (MaterialSource s : src) { if (left <= 0) break; left -= s.extract(e.getKey(), left); } if (left < e.getValue()) paid.put(e.getKey(), e.getValue() - left); ok &= left <= 0; }
                got.add(new Assembler.Job(j.out(), j.time(), j.energy(), paid, j.uses(), j.station()));
                if (!ok) { held(new Assembler.Order(got)).forEach(s -> p.getInventory().placeItemBackInInventory(s)); fail(p, "materials"); return false; }
            }
        }
        Assembler.Order o = new Assembler.Order(jobs); o.by = p.getUUID(); orders.add(o); changed = true; setChanged();
        return true;
    }
    /** Cancela um pedido e devolve o que ele segurava; a energia ja gasta se perde. */
    public void cancel(ServerPlayer p, int i) {
        if (i >= orders.size() && i < orders.size() + waits.size()) { waits.remove(i - orders.size()); Net.sendSupply(p, this); return; } // o que a rede ja comecou fica na rede
        if (i < 0 || i >= orders.size()) return;
        held(orders.remove(i)).forEach(s -> p.getInventory().placeItemBackInInventory(s));
        if (i == 0) progress = spent = 0;
        setChanged(); Net.sendSupply(p, this);
    }

    public void research(ServerPlayer p, ResourceLocation id) {
        ResearchNode n = Research.tree(p.registryAccess()).get(id);
        PlayerData d = Research.of(p);
        if (n == null || d.unlocked.contains(id)) return;
        if (!d.unlocked.containsAll(n.parents())) { fail(p, "parents"); return; }
        if (n.server() && !online()) { fail(p, "need_server_bench"); return; }
        if (!p.isCreative()) {
            for (var c : n.cost()) if (d.data[c.tier()] < c.amount()) { fail(p, "data"); return; }
            if (pool(false) < n.energy()) { fail(p, "energy"); return; }
            if (!take(n.items(), sources(p))) { fail(p, "materials"); return; }
            for (var c : n.cost()) d.data[c.tier()] -= c.amount();
            pay(n.energy());
        }
        d.unlocked.add(id); learn(p);
        Net.syncData(p); Net.sendSupply(p, this); Awards.research(p);
        level.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, .5f, 1.3f);
        p.displayClientMessage(Component.translatable("message.exoarmors.researched", ResearchNode.title(id)), true);
    }

    private static void fail(ServerPlayer p, String why) {
        p.displayClientMessage(Component.translatable("message.exoarmors.fail." + why).withColor(0xFF6B5A), true);
        p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, .5f, 1.4f);
    }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("energy", energy.getEnergyStored()); t.put("items", items.serializeNBT(r));
        ListTag l = new ListTag(); orders.forEach(o -> l.add(o.save(r))); t.put("orders", l); t.putInt("progress", progress); t.putInt("spent", spent); t.putBoolean("toDock", toDock);
        ListTag k = new ListTag(); known.forEach(i -> k.add(StringTag.valueOf(i.toString()))); t.put("known", k);
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        energy.set(t.getInt("energy")); 
        ItemStackHandler old = new ItemStackHandler(INPUTS + OUTPUTS); old.deserializeNBT(r, t.getCompound("items")); // ate a 0.3.1 havia uma saida so
        for (int i = 0; i < Math.min(old.getSlots(), items.getSlots()); i++) items.setStackInSlot(i, old.getStackInSlot(i));
        known.clear(); for (Tag q : t.getList("known", Tag.TAG_STRING)) { ResourceLocation i = ResourceLocation.tryParse(q.getAsString()); if (i != null) known.add(i); }
        orders.clear(); toDock = t.getBoolean("toDock"); progress = t.getInt("progress"); spent = t.getInt("spent");
        for (Tag q : t.getList("orders", Tag.TAG_COMPOUND)) { Assembler.Order o = Assembler.Order.load((CompoundTag) q, r); if (o != null) orders.add(o); }
        ItemStack before = ItemStack.parseOptional(r, t.getCompound("crafting")); int[] j = t.getIntArray("job"); // montagem salva por versao anterior
        if (!before.isEmpty() && j.length == 4) { orders.add(new Assembler.Order(List.of(new Assembler.Job(before, Math.max(1, j[1]), j[2], Map.of(), Map.of())))); progress = j[0]; spent = j[3]; }
    }
    @Override public Component getDisplayName() { return Component.translatable("block.exoarmors.exo_bench"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) { learn(p); return new BenchMenu(id, inv, this); }
}

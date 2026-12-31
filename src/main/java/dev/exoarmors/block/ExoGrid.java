package dev.exoarmors.block;

import dev.exoarmors.*;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Uma rede de cabos inteira: um objeto so para todos os cabos ligados, com uma reserva comum. A energia entra na reserva a qualquer momento e,
 * uma vez por tick, e repartida por igual entre tudo o que esta ligado. Cada cabo guarda a sua parte da reserva quando o mundo e salvo.
 */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class ExoGrid {
    /** Uma ligacao com um bloco que nao e do mod: quanto entrou e saiu por ali ha pouco diz se ele e fonte ou consumidor. */
    static final class End {
        final BlockPos at; final Direction side; int mode = CableBlock.AUTO; boolean tip; double in, out; private long tick, tried = -1000; private int used, idle, rest; private BlockCapabilityCache<IEnergyStorage, Direction> cap;
        End(BlockPos at, Direction side) { this.at = at; this.side = side; }
        BlockPos next() { return at.relative(side); }
        IEnergyStorage near(ServerLevel l) { if (cap == null) cap = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, l, next(), side.getOpposite()); return cap.getCapability(); }
        /** Quem mais manda do que recebe e uma fonte: a energia nao volta para ele. */
        boolean source(long now) { return in > out + .5 || now - tried < 40 && in + .5 > out; }
    }
    /** Maquina do mod ligada a rede. cable e o cabo que encosta nela, nulo se ela veio por outro caminho; face e a celula dela que ele toca. */
    private static final class Own { final BlockEntity be; final ExoEnergy energy; final BlockPos cable, face; double out; Own(BlockEntity be, ExoEnergy energy, ExoNet.Touch t) { this.be = be; this.energy = energy; cable = t == null ? null : t.cable(); face = t == null ? null : t.face(); } }
    private record Taker(Own own, End end, IEnergyStorage to, int want) {}
    private static final class World { final Long2ObjectOpenHashMap<ExoGrid> cells = new Long2ObjectOpenHashMap<>(); final LinkedHashSet<ExoGrid> grids = new LinkedHashSet<>(); final LongOpenHashSet wake = new LongOpenHashSet(); final Long2LongOpenHashMap stash = new Long2LongOpenHashMap(); }
    private static final Map<ServerLevel, World> WORLDS = new IdentityHashMap<>();
    private static World world(ServerLevel l) { return WORLDS.computeIfAbsent(l, k -> new World()); }

    private final ServerLevel level; private final BlockPos origin; private final LongOpenHashSet cells; private final ExoNet.View view; private final LinkedHashSet<CableBlockEntity> cables = new LinkedHashSet<>();
    private final Long2ObjectOpenHashMap<End[]> ends = new Long2ObjectOpenHashMap<>(); private final List<End> tips = new ArrayList<>(); private final List<Own> own = new ArrayList<>(); private final List<BlockPos> chunks = new ArrayList<>();
    private final boolean foreign; private boolean dirty, dead; private long stored, marked, next, lit; private int lights; private long demand, came, went; private double inflow, outflow; private final Map<BlockPos, Long2LongOpenHashMap> trees = new HashMap<>();

    // ------------------------------------------------------------------ formar e desfazer
    /** A rede que passa por este bloco. Nula se ele nao esta carregado. */
    static ExoGrid of(ServerLevel l, BlockPos p) { ExoGrid g = world(l).cells.get(p.asLong()); return g != null ? g : l.isLoaded(p) ? new ExoGrid(l, p.immutable()) : null; }
    private ExoGrid(ServerLevel l, BlockPos from) {
        level = l; origin = from; World w = world(l); ExoNet.Walk walk = new ExoNet.Walk(); view = ExoNet.scan(l, from, walk); cells = walk.seen; cells.add(from.asLong()); foreign = walk.foreign;
        for (var it = cells.iterator(); it.hasNext(); ) { ExoGrid old = w.cells.get(it.nextLong()); if (old != null) old.drop(); }
        for (var it = cells.iterator(); it.hasNext(); ) { long c = it.nextLong(); w.cells.put(c, this); if (!w.stash.isEmpty()) stored += w.stash.remove(c); }
        LongOpenHashSet seen = new LongOpenHashSet(); for (CableBlockEntity c : walk.cables) if (!c.isRemoved()) { cables.add(c); c.grid = this; stored += c.energy; c.energy = 0; if (seen.add(net.minecraft.world.level.ChunkPos.asLong(c.getBlockPos()))) chunks.add(c.getBlockPos()); }
        for (ExoNet.Tap t : view.taps()) { End e = end(t.cable(), t.side()); if (e.tip) continue; e.tip = true; e.mode = t.mode(); tips.add(e); }
        view.benches().forEach(b -> own.add(new Own(b, b.energy, walk.touch.get(b.getBlockPos())))); view.docks().forEach(b -> own.add(new Own(b, b.energy, walk.touch.get(b.getBlockPos())))); view.racks().forEach(b -> own.add(new Own(b, b.energy, walk.touch.get(b.getBlockPos())))); view.servers().forEach(b -> own.add(new Own(b, b.energy, walk.touch.get(b.getBlockPos())))); view.fabs().forEach(b -> own.add(new Own(b, b.energy, walk.touch.get(b.getBlockPos()))));
        w.grids.add(this); marked = -1; next = l.getGameTime() + pause();
    }
    // ------------------------------------------------------------------ carga vista de fora
    private static int ids; private final int id = ++ids; private final Set<UUID> watching = new HashSet<>(); private long peak, born = -1; private int shown = -1; /** Passos da luz: de vazia a cheia. */ public static final int STEPS = 24;
    /** Conta aos jogadores por perto o quanto a rede esta cheia: os cabos na primeira vez, depois so o numero, quando ele muda. */
    private void tell(long now) {
        if (born < 0) born = now; peak = Math.max(peak, stored); if ((now + id) % 10 != 0 || now - born < 5 || cables.isEmpty()) return; int step = peak <= 0 ? 0 : (int) Mth.clamp(Math.ceil((double) STEPS * peak / capacity()), 1, STEPS); peak = 0; if (!ExoConfig.get(ExoConfig.LIVE_CABLES)) return;
        boolean news = step != shown || (now + id) % 100 == 0; shown = step; List<long[]> all = null;
        for (net.minecraft.server.level.ServerPlayer p : level.players()) {
            boolean near = false; for (BlockPos c : chunks) if (dev.exoarmors.compat.Ships.real(level, c).distanceToSqr(p.position()) < 80 * 80) { near = true; break; } if (!near) { watching.remove(p.getUUID()); continue; }
            if (watching.add(p.getUUID())) { if (all == null) { all = new ArrayList<>(); long[] c = cables.stream().mapToLong(k -> k.getBlockPos().asLong()).toArray(); for (int i = 0; i < c.length && i < 16_384; i += 2048) all.add(Arrays.copyOfRange(c, i, Math.min(c.length, i + 2048))); } for (long[] c : all) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new dev.exoarmors.net.Net.Charge(id, (byte) step, c)); }
            else if (news) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new dev.exoarmors.net.Net.Charge(id, (byte) step, new long[0]));
        }
    }
    /** Para os mostradores: energia deste cabo e quanto cabe nele, energia e tamanho da rede, quanto entra e quanto sai por tick. Nulo sem rede. */
    public static long[] info(ServerLevel l, BlockPos p) { ExoGrid g = of(l, p); if (g == null) return null; int n = Math.max(1, g.cables.size()); return new long[]{g.stored / n, Math.max(1, g.capacity() / n), g.stored, g.capacity(), g.inflow(), g.outflow()}; }
    private int pause() { return 40 + cells.size() / 8; }
    /** Desfaz a rede: cada cabo leva a sua parte e espera ser ligado de novo. */
    private void drop() {
        if (dead) return; dead = true; World w = world(level); w.grids.remove(this); for (var it = cells.iterator(); it.hasNext(); ) { long c = it.nextLong(); if (w.cells.get(c) == this) w.cells.remove(c); }
        if (cables.isEmpty()) { if (stored > 0) w.stash.addTo(origin.asLong(), stored); } else { long each = stored / cables.size(), rest = stored % cables.size(); for (CableBlockEntity c : cables) { c.energy = each + rest; rest = 0; c.grid = null; w.wake.add(c.getBlockPos().asLong()); } mark(); }
        stored = 0;
    }
    /** A parte da reserva que fica com este cabo. */
    long share(CableBlockEntity c) { return cables.contains(c) ? stored / cables.size() + (cables.getFirst() == c ? stored % cables.size() : 0) : 0; }
    /** O cabo saiu do mundo, quebrado ou descarregado: leva a sua parte, que e a mesma que foi salva com ele. */
    void leave(CableBlockEntity c) { long n = share(c); if (cables.remove(c)) { stored -= n; c.energy = n; } c.grid = null; dirty = true; }
    private void mark() { for (BlockPos c : chunks) if (level.isLoaded(c)) level.blockEntityChanged(c); }

    static void wake(ServerLevel l, BlockPos p) { world(l).wake.add(p.asLong()); }
    /** Mudou algo num cabo: so as redes que tocam nele sao refeitas. */
    static void near(ServerLevel l, BlockPos p) { World w = WORLDS.get(l); if (w == null) return; touch(w, p.asLong()); for (Direction d : Direction.values()) touch(w, p.relative(d).asLong()); }
    /** Mudou uma maquina, que pode ter ate 3x3x4 blocos. */
    static void around(ServerLevel l, BlockPos p) { World w = WORLDS.get(l); if (w != null && !w.grids.isEmpty()) for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 4, 2))) touch(w, q.asLong()); }
    /** Mudou uma rede de outro mod: refaz as que passam por dentro de alguma. */
    static void outside() { for (World w : WORLDS.values()) for (ExoGrid g : w.grids) g.dirty |= g.foreign; }
    private static void touch(World w, long p) { ExoGrid g = w.cells.get(p); if (g != null) g.dirty = true; }
    boolean stale() { return dirty || dead; }

    // ------------------------------------------------------------------ energia
    private static int rate() { return ExoConfig.get(ExoConfig.CABLE_RATE); }
    /** Cabe na reserva um tick de tudo o que esta ligado: o tamanho da rede nunca limita o fluxo. */
    long capacity() { return (long) rate() * Math.max(1, tips.size() + own.size()); }
    /** Para os testes: quanto a rede deste cabo guarda. */
    public static long held(ServerLevel l, BlockPos p) { ExoGrid g = of(l, p); return g == null ? 0 : g.stored; }
    public static int size(ServerLevel l, BlockPos p) { ExoGrid g = of(l, p); return g == null ? 0 : g.cables.size(); }
    long stored() { return stored; } int cables() { return cables.size(); } int links() { return tips.size() + own.size(); } long inflow() { return Math.round(inflow); } long outflow() { return Math.round(outflow); }
    End end(BlockPos p, Direction d) { End[] a = ends.computeIfAbsent(p.asLong(), k -> new End[7]); int i = d == null ? 6 : d.ordinal(); return a[i] == null ? a[i] = new End(p.immutable(), d) : a[i]; }
    private int room(End e) { long now = level.getGameTime(); if (e.tick != now) { e.tick = now; e.used = 0; } return (int) Mth.clamp(Math.min(capacity() - stored, rate() - e.used), 0, Integer.MAX_VALUE); }
    int receive(End e, int max, boolean sim) { int k = room(e); if (k <= 0 && max > 0) e.tried = level.getGameTime(); int n = Math.max(0, Math.min(max, k)); if (!sim && n > 0) enter(e, n); return n; }
    private void enter(End e, int n) { stored += n; e.used += n; e.in += n; came += n; }
    /** Puxa do vizinho. Quem tambem recebe por ali (bateria num Exoconduto de duas vias) so cede o que falta aos outros. */
    void draw(End e, boolean gentle) {
        IEnergyStorage from = e.side == null ? null : e.near(level); if (from == null || !from.canExtract()) return; int k = room(e); if (gentle) k = stored > demand ? 0 : (int) Math.min(k, Math.max(256, demand * 2)); if (k <= 0) return; int n = from.extractEnergy(k, false); if (n > 0) enter(e, n);
    }
    private void tick() {
        long now = level.getGameTime(); if (now >= next) { next = now + pause(); if (!check()) { dirty = true; return; } }
        for (End e : tips) if (e.mode == CableBlock.PULL) draw(e, false);
        tell(now); if (stored > 0) emit(now); else demand = 0;
        if (came > 0 || went > 0 || inflow > 0 || outflow > 0) { inflow += (came - inflow) * .1; outflow += (went - outflow) * .1; if (inflow < .5) inflow = 0; if (outflow < .5) outflow = 0; for (End e : tips) { e.in *= .95; e.out *= .95; } for (Own o : own) o.out *= .95; if (went > 0) glow(now); came = went = 0; }
        if (now % 20 == 0 && stored != marked) { marked = stored; mark(); }
    }
    /** Reparte por igual: quem pede pouco recebe tudo, e o que sobra dele vai para os outros. */
    private void emit(long now) {
        int rate = rate(), most = (int) Math.min(rate, stored); if (most <= 0) return; List<Taker> all = new ArrayList<>(), spare = null; LongOpenHashSet drawn = null; for (End e : tips) if (e.mode == CableBlock.PULL) (drawn == null ? drawn = new LongOpenHashSet() : drawn).add(e.next().asLong());
        for (Own o : own) { int w = o.be.isRemoved() ? 0 : Math.min(rate, o.energy.room()); if (w > 0) all.add(new Taker(o, null, null, w)); }
        for (End e : tips) {
            if (e.mode == CableBlock.PULL || e.mode == ExoNet.DRAWN || e.mode == CableBlock.AUTO && e.source(now) || drawn != null && drawn.contains(e.next().asLong())) continue; if (e.rest > 0) { e.rest--; continue; }
            IEnergyStorage to = e.near(level); int w = to == null || !to.canReceive() ? 0 : Math.min(most, to.receiveEnergy(most, true)); if (w <= 0) { e.rest = e.idle = Math.min(5, e.idle + 1); continue; } e.idle = 0; // cheio: pergunta de novo daqui a pouco
            if (e.mode == ExoNet.BOTH) (spare == null ? spare = new ArrayList<>() : spare).add(new Taker(null, e, to, w)); else all.add(new Taker(null, e, to, w));
        }
        demand = 0; for (Taker t : all) demand += t.want; share(all, stored); if (spare != null && stored > demand) share(spare, stored - demand);
    }
    private void share(List<Taker> all, long left) {
        all.sort(Comparator.comparingInt(Taker::want)); int n = all.size(); for (int i = 0; i < n && left > 0; i++) {
            Taker t = all.get(i); int k = (int) Math.min(t.want, Math.min(left, (left + n - i - 1) / (n - i))); if (dead || k > stored) return; stored -= k; int got = t.own != null ? t.own.energy.insert(k, false) : Mth.clamp(t.to.receiveEnergy(k, false), 0, k); // sai antes de entregar: se o vizinho devolver na hora, a conta continua certa
            if (got < k) { ExoGrid g = dead ? of(level, origin) : this; if (g != null) g.stored += k - got; } left -= got; went += got; if (t.own != null) t.own.out += got; else t.end.out += got;
        }
    }

    // ------------------------------------------------------------------ conferencia
    /** De tempos em tempos anda pela rede de novo, para pegar o que muda sem avisar. Falso se ela ja nao e a mesma. */
    private boolean check() {
        if (!level.isLoaded(origin)) return false; ExoNet.Walk w = new ExoNet.Walk(); ExoNet.View v = ExoNet.scan(level, origin, w); w.seen.add(origin.asLong()); if (!w.seen.equals(cells) || !v.equals(view)) return false;
        for (CableBlockEntity c : List.copyOf(cables)) { BlockPos p = c.getBlockPos(); BlockState s = c.getBlockState(); for (Direction d : Direction.values()) { BlockPos n = p.relative(d); if (c.mode(d) != CableBlock.CUT && !s.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d)) && level.isLoaded(n) && level.getBlockState(n).hasBlockEntity() && CableBlock.joins(level, p, d)) { CableBlock.refresh(level, p); break; } } } // maquina que ganhou tomada depois de pronta
        return true;
    }

    // ------------------------------------------------------------------ luz nos cabos
    private void glow(long now) {
        if (now < lit + 8) return; int n = 0; End top = null; for (Own o : own) if (o.out > .5) n++; for (End e : tips) { if (e.out > e.in && e.out > .5) n++; if (e.in > e.out && (top == null || e.in > top.in)) top = e; } if (top == null || top.side == null || now < lit + 40 && n == lights) return; lit = now; lights = n;
        if (!ExoConfig.get(ExoConfig.LIVE_CABLES)) return; record Goal(BlockPos cable, BlockPos face, double power) {} List<Goal> to = new ArrayList<>(); for (Own o : own) if (o.out > .5 && o.cable != null) to.add(new Goal(o.cable, o.face, o.out)); for (End e : tips) if (e.out > e.in && e.out > .5) to.add(new Goal(e.at, e.next(), e.out)); if (to.isEmpty()) return;
        to.sort((a, b) -> Double.compare(b.power, a.power)); LongOpenHashSet done = new LongOpenHashSet(); for (Goal g : to) line(tree(top.at), g.cable, g.face, top.next(), g.power, done, false);
        int more = 0; for (End e : tips) if (e != top && e.in > e.out && e.in > .5 && more++ < 32) line(tree(to.get(0).cable), e.at, e.next(), to.get(0).face, e.in, done, true);
    }
    /** De cada cabo, o proximo no caminho ate a raiz. */
    private Long2LongOpenHashMap tree(BlockPos root) {
        return trees.computeIfAbsent(root, r -> {
            Long2LongOpenHashMap back = new Long2LongOpenHashMap(); back.defaultReturnValue(Long.MIN_VALUE); ArrayDeque<BlockPos> open = new ArrayDeque<>(); if (!(level.getBlockState(r).getBlock() instanceof CableBlock)) return back; back.put(r.asLong(), r.asLong()); open.add(r);
            while (!open.isEmpty()) { BlockPos p = open.poll(); for (Direction d : Direction.values()) { BlockPos n = p.relative(d); if (!back.containsKey(n.asLong()) && cells.contains(n.asLong()) && level.getBlockState(n).getBlock() instanceof CableBlock && !CableBlock.cut(level, p, d) && !CableBlock.cut(level, n, d.getOpposite())) { back.put(n.asLong(), p.asLong()); open.add(n); } } } return back;
        });
    }
    /** Acende da ponta ate a raiz, ou ate um trecho ja aceso. */
    private void line(Long2LongOpenHashMap tree, BlockPos cable, BlockPos face, BlockPos end, double power, LongOpenHashSet done, boolean in) {
        long at = cable.asLong(); if (!tree.containsKey(at)) return; List<BlockPos> path = new ArrayList<>(); path.add(face); float f = ExoNet.force((int) Math.min(Integer.MAX_VALUE, power * .05));
        while (true) { path.add(BlockPos.of(at)); boolean known = !done.add(at); long up = tree.get(at); if (known) break; if (up == at) { path.add(end); break; } at = up; if (path.size() >= 128) { send(path, f, in); path = new ArrayList<>(List.of(path.get(path.size() - 1))); } }
        send(path, f, in);
    }
    private void send(List<BlockPos> path, float f, boolean in) {
        if (path.size() < 2) return; List<BlockPos> p = in ? List.copyOf(path) : List.copyOf(path.reversed()); Vec3 a = dev.exoarmors.compat.Ships.real(level, p.get(p.size() / 2)); double far = 0; for (int i = 0; i < p.size(); i += 8) far = Math.max(far, p.get(i).distSqr(p.get(p.size() / 2)));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(level, null, a.x, a.y, a.z, 48 + Math.sqrt(far), new dev.exoarmors.net.Net.Pulse(p, f, ItemStack.EMPTY));
    }

    @SubscribeEvent static void ticked(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return; World w = WORLDS.get(l); if (w == null) return;
        for (ExoGrid g : w.grids.toArray(new ExoGrid[0])) if (g.dirty) g.drop();
        if (!w.wake.isEmpty()) { long[] all = w.wake.toLongArray(); w.wake.clear(); for (long q : all) if (!w.cells.containsKey(q)) { BlockPos p = BlockPos.of(q); if (l.isLoaded(p) && l.getBlockState(p).getBlock() instanceof CableBlock) new ExoGrid(l, p); } }
        if (l.tickRateManager().runsNormally()) for (ExoGrid g : w.grids.toArray(new ExoGrid[0])) if (!g.dead) g.tick();
    }
    @SubscribeEvent static void unloaded(LevelEvent.Unload e) { if (e.getLevel() instanceof ServerLevel l) WORLDS.remove(l); }
}

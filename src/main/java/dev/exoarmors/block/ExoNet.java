package dev.exoarmors.block;

import dev.exoarmors.*;
import dev.exoarmors.compat.ForeignNet;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Quem esta ligado a quem: maquinas encostadas, Cabo Exo ou cabos do AE2/Refined Storage com acoplador. */
public final class ExoNet {
    public static final TagKey<Block> LINKABLE = TagKey.create(Registries.BLOCK, ExoArmors.id("linkable_cables"));
    public record View(List<BenchBlockEntity> benches, List<DockBlockEntity> docks, List<RackBlockEntity> racks, List<Tap> taps, List<FabBlockEntity> fabs, List<ServerBlockEntity> servers) {}
    /** Lado de um cabo posto para empurrar energia ao vizinho. */
    public record Tap(BlockPos cable, Direction side, boolean pulls) {}
    /** Ponta de um conduto: o bloco onde ele esta, o lado, e se ali ele empurra e puxa energia. */
    public record Port(BlockPos pos, Direction side, boolean push, boolean pull) {}
    /** Condutos de outro mod que levam a rede exo por dentro (Ender IO). */
    public interface Bridge {
        boolean is(BlockState s);
        /** O conduto daqui aceita uma ligacao por este lado? Vale tambem no cliente. */
        boolean joins(BlockGetter l, BlockPos p, Direction side);
        /** Todas as pontas da rede deste conduto. from: o lado por onde se chegou, nulo se a busca comeca nele. Vazio se nao ha ligacao ali. */
        List<Port> ports(ServerLevel l, BlockPos p, Direction from);
    }
    public static Bridge conduits;
    public static boolean conduit(BlockGetter l, BlockPos p, Direction side) { return conduits != null && conduits.is(l.getBlockState(p)) && conduits.joins(l, p, side); }
    private static final int LIMIT = 2048;
    private static int version;
    /** Algo mudou no mundo: as redes guardadas sao refeitas no proximo uso. */
    public static void changed() { version++; }

    /** Guarda a rede de uma maquina e so refaz a busca quando algo muda, ou a cada 2 segundos. */
    static final class Cache {
        private View view; private int seen; private long until;
        View get(ServerLevel l, BlockPos p) {
            if (view == null || seen != version || l.getGameTime() >= until || l.getGameTime() < until - 40) { view = scan(l, p); seen = version; until = l.getGameTime() + 40; }
            return view;
        }
    }
    private static final Map<ServerLevel, Long2ObjectMap<Cache>> CABLES = new WeakHashMap<>();
    private static View at(ServerLevel l, BlockPos p) {
        var m = CABLES.computeIfAbsent(l, k -> new Long2ObjectOpenHashMap<>()); if (m.size() > 4096) m.clear();
        return m.computeIfAbsent(p.asLong(), k -> new Cache()).get(l, p);
    }

    public static View scan(ServerLevel l, BlockPos from) {
        View v = new View(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        LongOpenHashSet seen = new LongOpenHashSet(); ArrayDeque<BlockPos> open = new ArrayDeque<>();
        enter(l, from, null, v, seen, open);
        while (!open.isEmpty() && seen.size() < LIMIT) { BlockPos p = open.poll(); for (Direction d : Direction.values()) { BlockPos n = p.relative(d); if (!l.isLoaded(n) || CableBlock.cut(l, p, d) || CableBlock.cut(l, n, d.getOpposite())) continue; if (l.getBlockState(p).getBlock() instanceof CableBlock && CableBlock.mode(l, p, d) == CableBlock.PUSH && !conduit(l, n, d.getOpposite())) v.taps.add(new Tap(p, d, false)); enter(l, n, d.getOpposite(), v, seen, open); } }
        return v;
    }
    /** Blocos em que um acoplador se conecta. */
    public static boolean machine(BlockState s) { return s.getBlock() instanceof ServerBlock || s.getBlock() instanceof FabBlock || FabPartBlock.port(s) || s.getBlock() instanceof CableBlock || s.getBlock() instanceof BenchBlock || s.getBlock() instanceof DockBlock || s.getBlock() instanceof DockPartBlock || s.getBlock() instanceof RackBlock; }
    private static void enter(ServerLevel l, BlockPos p, Direction from, View v, LongOpenHashSet seen, ArrayDeque<BlockPos> open) {
        if (seen.contains(p.asLong()) || !l.isLoaded(p)) return;
        BlockState s = l.getBlockState(p); Block b = s.getBlock(); if (b instanceof FabPartBlock && !FabPartBlock.port(s)) return; // o vidro nao tem tomada
        if (b instanceof CableBlock) add(p, seen, open);
        else if (b instanceof DockBlock || b instanceof DockPartBlock) {
            BlockPos c = b instanceof DockBlock ? p : DockPartBlock.center(s, p);
            if (l.getBlockEntity(c) instanceof DockBlockEntity d) { v.docks.add(d); for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, 0, -1), c.offset(1, 0, 1))) add(q.immutable(), seen, open); }
        } else if (b instanceof RackBlock) {
            BlockPos c = RackBlock.base(s, p);
            if (l.getBlockEntity(c) instanceof RackBlockEntity r) { v.racks.add(r); for (int i = 0; i < 3; i++) add(c.above(i), seen, open); }
        } else if (b instanceof ServerBlock) {
            BlockPos c = ServerBlock.base(s, p); if (l.getBlockEntity(c) instanceof ServerBlockEntity k) { v.servers.add(k); add(c, seen, open); add(c.above(), seen, open); }
        } else if (b instanceof FabBlock || b instanceof FabPartBlock) {
            BlockPos c = b instanceof FabBlock ? p : FabPartBlock.center(s, p); if (l.getBlockEntity(c) instanceof FabBlockEntity k) { v.fabs.add(k); for (int i = 0; i < FabBlock.CELLS; i++) if (i < 9 || i >= 27) add(FabBlock.cell(c, i), seen, open); }
        } else if (b instanceof BenchBlock) {
            BlockPos c = BenchBlock.base(s, p);
            if (l.getBlockEntity(c) instanceof BenchBlockEntity k) { v.benches.add(k); add(c, seen, open); BlockState m = l.getBlockState(c); if (BenchBlock.whole(l, c, m)) add(BenchBlock.other(m, c), seen, open); }
        }
        else if (conduits != null && conduits.is(s)) {
            List<Port> ports = conduits.ports(l, p, from); if (ports.isEmpty()) return; seen.add(p.asLong()); for (Port q : ports) seen.add(q.pos.asLong());
            for (Port q : ports) { BlockPos n = q.pos.relative(q.side); Direction back = q.side.getOpposite(); if (!l.isLoaded(n) || CableBlock.cut(l, n, back)) continue; if (machine(l.getBlockState(n))) enter(l, n, back, v, seen, open); else if (q.push) v.taps.add(new Tap(q.pos, q.side, q.pull)); }
        }
        else if (s.is(LINKABLE)) {
            LinkData links = LinkData.get(l); if (!links.has(p)) return;
            add(p, seen, open);
            Object net = ForeignNet.of(l, p); if (net == null) return;
            for (BlockPos q : links.all()) if (!seen.contains(q.asLong()) && l.isLoaded(q) && l.getBlockState(q).is(LINKABLE) && net.equals(ForeignNet.of(l, q))) add(q, seen, open); // a outra ponta da mesma rede
        }
    }
    private static void add(BlockPos p, LongOpenHashSet seen, ArrayDeque<BlockPos> open) { if (seen.add(p.asLong())) open.add(p); }

    /** Doca puxando energia das bancadas ligadas. A bancada guarda uma reserva para as proprias pesquisas. */
    static void pull(View v, ExoEnergy into, int rate) {
        for (BenchBlockEntity b : v.benches) {
            boolean low = into.getEnergyStored() < 10_000; int keep = low ? 0 : (int) (b.energy.getMaxEnergyStored() * ExoConfig.get(ExoConfig.BENCH_RESERVE));
            int n = Math.min(rate, Math.min(b.energy.getEnergyStored() - keep, low ? Math.min(10_000, into.getMaxEnergyStored()) - into.getEnergyStored() : into.room())); // quase vazia, a maquina so leva o minimo: a bancada nao pode ficar zerada por ela
            if (n > 0 && !b.isRemoved()) { b.energy.use(n); into.insert(n, false); rate -= n; }
            if (rate <= 0) return;
        }
    }
    /** Energia que entra por um cabo: enche as bancadas primeiro, depois docas e suportes. */
    public static IEnergyStorage sink(ServerLevel l, BlockPos p, Direction from) { return sink(l, p, from, false); }
    private static final Set<View> BUSY = Collections.newSetFromMap(new IdentityHashMap<>());
    /** pulled: a energia foi puxada de um vizinho, entao nao volta para quem tambem e puxado (duas baterias ficariam trocando para sempre). */
    private static IEnergyStorage sink(ServerLevel l, BlockPos p, Direction from, boolean pulled) {
        return new IEnergyStorage() {
            private List<ExoEnergy> all() { View v = at(l, p); List<ExoEnergy> e = new ArrayList<>(); v.benches.forEach(b -> e.add(b.energy)); v.docks.forEach(d -> e.add(d.energy)); v.racks.forEach(r -> e.add(r.energy)); v.servers.forEach(r -> e.add(r.energy)); v.fabs.forEach(r -> e.add(r.energy)); return e; }
            public int receiveEnergy(int max, boolean sim) { if (sim) return take(max, true); View v = at(l, p); List<ExoEnergy> e = all(); int[] was = e.stream().mapToInt(ExoEnergy::room).toArray(); int n = take(max, false); if (n <= 0) return n;
                List<BlockEntity> who = new ArrayList<>(v.benches); who.addAll(v.docks); who.addAll(v.racks); who.addAll(v.servers); who.addAll(v.fabs); for (int i = 0; i < was.length; i++) { int got = was[i] - e.get(i).room(); if (got > 0) pulse(l, p, who.get(i).getBlockPos(), force(got), ItemStack.EMPTY); } return n; // acende o caminho de quem recebeu
            }
            private int take(int max, boolean sim) {
                int n = Math.min(max, ExoConfig.get(ExoConfig.CABLE_RATE)), left = n; for (ExoEnergy e : all()) { left -= e.insert(left, sim); if (left <= 0) return n; }
                View v = at(l, p); if (v.taps.isEmpty() || !BUSY.add(v)) return n - left; // cabos de outros mods podem trazer a energia de volta para ca
                try { for (Tap t : v.taps) { if (left <= 0) break; if (t.cable.equals(p) && t.side == from || pulled && t.pulls) continue; IEnergyStorage e = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, t.cable.relative(t.side), t.side.getOpposite()); if (e != null && e.canReceive()) left -= e.receiveEnergy(left, sim); } } finally { BUSY.remove(v); } return n - left; // o que sobra das maquinas do mod vai para os lados que empurram
            }
            public int extractEnergy(int n, boolean sim) { return 0; }
            public int getEnergyStored() { long t = 0; for (ExoEnergy e : all()) t += e.getEnergyStored(); return (int) Math.min(Integer.MAX_VALUE, t); }
            public int getMaxEnergyStored() { long t = 0; for (ExoEnergy e : all()) t += e.getMaxEnergyStored(); return (int) Math.min(Integer.MAX_VALUE, t); }
            public boolean canExtract() { return false; }
            public boolean canReceive() { return true; }
        };
    }
    /** Puxa energia do vizinho daquele lado para a rede. */
    public static void draw(ServerLevel l, BlockPos p, Direction d) {
        IEnergyStorage from = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, p.relative(d), d.getOpposite()); if (from == null || !from.canExtract()) return;
        IEnergyStorage to = sink(l, p, d, true); int n = to.receiveEnergy(from.extractEnergy(ExoConfig.get(ExoConfig.CABLE_RATE), true), true); if (n > 0) to.receiveEnergy(from.extractEnergy(n, false), false);
    }
    // ------------------------------------------------------------------ cabos vivos
    private record Trip(BlockPos from, BlockPos to) {} private record Route(int version, List<BlockPos> path) {}
    private static final Map<ServerLevel, Map<Trip, Route>> ROUTES = new WeakHashMap<>(); private static final Map<ServerLevel, Map<Trip, Long>> LAST = new WeakHashMap<>();
    /** Puxa energia das bancadas e mostra ela correndo pelos cabos. */
    static void feed(ServerLevel l, BlockPos me, View v, ExoEnergy into, int rate) { int was = into.getEnergyStored(); pull(v, into, rate); if (into.getEnergyStored() > was) pulse(l, v.benches.get(0).getBlockPos(), me, force(into.getEnergyStored() - was), ItemStack.EMPTY); }
    /** Quanto a janela do cabo acende: pouco fluxo ja aparece, o maximo enche. */
    static float force(int fe) { return (float) Math.min(1, .4 + .6 * Math.log10(1 + fe) / 5); }
    /** A energia enche os cabos entre duas maquinas, ou o proprio item passa por eles. So quem esta perto recebe. */
    static void pulse(ServerLevel l, BlockPos from, BlockPos to, float power, ItemStack item) {
        if (!ExoConfig.get(ExoConfig.LIVE_CABLES)) return; Trip t = new Trip(from.immutable(), to.immutable()); long now = l.getGameTime(); var last = LAST.computeIfAbsent(l, k -> new HashMap<>());
        if (item.isEmpty()) { Long w = last.get(t); if (w != null && now - w < 40 && now >= w) return; if (last.size() > 1024) last.clear(); last.put(t, now); }
        net.minecraft.world.phys.Vec3 a = dev.exoarmors.compat.Ships.real(l, from), b = dev.exoarmors.compat.Ships.real(l, to); if (l.getNearestPlayer(a.x, a.y, a.z, 48, false) == null && l.getNearestPlayer(b.x, b.y, b.z, 48, false) == null) return;
        var all = ROUTES.computeIfAbsent(l, k -> new HashMap<>()); Route r = all.get(t); if (r == null || r.version != version) { if (all.size() > 1024) all.clear(); all.put(t, r = new Route(version, route(l, t.from, t.to))); } if (r.path.size() < 3) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(l, null, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, 48 + Math.sqrt(from.distSqr(to)) / 2, new dev.exoarmors.net.Net.Pulse(r.path, power, item));
    }
    /** O bloco principal da maquina a que esta celula pertence; nulo se nao e uma maquina. */
    private static BlockPos home(BlockGetter l, BlockPos p) {
        BlockState s = l.getBlockState(p); Block b = s.getBlock(); return b instanceof DockPartBlock ? DockPartBlock.center(s, p) : b instanceof FabPartBlock ? FabPartBlock.port(s) ? FabPartBlock.center(s, p) : null : b instanceof RackBlock ? RackBlock.base(s, p) : b instanceof ServerBlock ? ServerBlock.base(s, p) : b instanceof BenchBlock ? BenchBlock.base(s, p) : b instanceof MachineBlock ? p : null;
    }
    /** Caminho mais curto so por Cabos Exo. Vazio se as maquinas se tocam ou se a ligacao passa por rede de outro mod. */
    private static List<BlockPos> route(ServerLevel l, BlockPos from, BlockPos to) {
        Map<BlockPos, BlockPos> back = new HashMap<>(); ArrayDeque<BlockPos> open = new ArrayDeque<>(); BlockState f = l.getBlockState(from);
        if (f.getBlock() instanceof CableBlock) { back.put(from, from); open.add(from); } else for (BlockPos q : BlockPos.betweenClosed(from.offset(-1, 0, -1), from.offset(1, 3, 1))) if (l.isLoaded(q) && from.equals(home(l, q))) { back.put(q.immutable(), q.immutable()); open.add(q.immutable()); }
        while (!open.isEmpty() && back.size() < 1024) {
            BlockPos p = open.poll(); for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d); if (back.containsKey(n) || !l.isLoaded(n) || CableBlock.cut(l, p, d) || CableBlock.cut(l, n, d.getOpposite())) continue; boolean cable = l.getBlockState(n).getBlock() instanceof CableBlock, wire = l.getBlockState(p).getBlock() instanceof CableBlock;
                if (wire && to.equals(home(l, n))) { LinkedList<BlockPos> path = new LinkedList<>(); path.add(n); for (BlockPos q = p; ; q = back.get(q)) { path.addFirst(q); if (back.get(q).equals(q)) break; } return path.size() > 200 ? List.of() : List.copyOf(path); }
                if (cable) { back.put(n, p); open.add(n); }
            }
        }
        return List.of();
    }
    private ExoNet() {}
}

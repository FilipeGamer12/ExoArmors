package dev.exoarmors;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.data.*;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** O caminho da MK3 guiada pelo Jervis: por blocos livres ate o ceu e, entre mundos, pelos portais que o jogador ja usou. Nada atravessa paredes. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class Route {
    /** Uma travessia conhecida: de onde se entra e onde se sai. */
    public record Passage(GlobalPos from, GlobalPos to) { public static final Codec<Passage> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("from").forGetter(Passage::from), GlobalPos.CODEC.fieldOf("to").forGetter(Passage::to)).apply(i, Passage::new)); }
    /** why: o que impede, ou nulo. path: do jogador para fora, ate o ceu aberto, o portal ou a doca. sky: termina a ceu aberto, e dali o rumo e toward. */
    public record Way(String why, List<BlockPos> path, boolean worlds, boolean sky, BlockPos toward) { public Way(String why, boolean worlds) { this(why, List.of(), worlds, false, BlockPos.ZERO); } }
    private record Scan(boolean out, boolean hit, List<BlockPos> path, long time) {}
    private static final Direction[] SIDES = Direction.values();
    private static final int NODES = 60_000, QUEUE = 2048, FAR = 40, KNOWN = 32, HOPS = 3;

    // ------------------------------------------------------------------ quem pode
    /** Com o Jervis no capacete e a Navegacao liberada no servidor que atende o jogador. */
    public static boolean guided(ServerPlayer p, ItemStack helmet) { return SuitType.like(Suit.type(helmet), SuitType.MK3) && Modules.of(helmet).on(SuitModule.JERVIS) && ExoConfig.get(SuitModule.JERVIS.config().enabled) && JervisFn.NAV.in(Research.of(p).jervis.link); }
    /** back: do jogador para a doca. */
    public static Way find(ServerPlayer p, GlobalPos dock, boolean back) {
        ServerLevel here = p.serverLevel(), home = p.server.getLevel(dock.dimension()); if (home == null) return new Way("route_portal", false); BlockPos me = BlockPos.containing(p.getEyePosition()), bay = dock.pos().above(2);
        if (dev.exoarmors.compat.Ships.aboard(home, dock.pos())) { // primeiro ela sai do navio; dali em diante o caminho e o do mundo
            if (dev.exoarmors.compat.Ships.away(home, dock.pos())) return new Way("ship_away", here != home); if (!scan(home, bay, null, true).out) return new Way("route_blocked", here != home); bay = BlockPos.containing(dev.exoarmors.compat.Ships.real(home, bay));
        }
        if (here == home) {
            boolean close = me.distSqr(bay) < 64 * 64; Scan a = scan(here, me, close ? bay : null, false); if (a.hit) return new Way(null, a.path, false, false, bay); if (!a.out) return new Way("route_sealed", false);
            return scan(home, bay, null, true).out ? new Way(null, a.path, false, !here.dimensionType().hasCeiling(), bay) : new Way("route_blocked", false);
        }
        List<Passage> all = known(p); List<List<Passage>> chains = new ArrayList<>(); chain(all, back ? here.dimension() : home.dimension(), back ? home.dimension() : here.dimension(), new ArrayList<>(), chains); chains.sort(Comparator.comparingInt(List::size)); String why = "route_portal"; Scan alone = null;
        for (List<Passage> c : chains) {
            GlobalPos mine = back ? c.get(0).from : c.get(c.size() - 1).to, other = back ? c.get(c.size() - 1).to : c.get(0).from; if (!stands(p, c)) continue;
            Scan a = me.distSqr(mine.pos()) < 64 * 64 ? scan(here, me, mine.pos(), false) : alone == null ? alone = scan(here, me, null, false) : alone; if (!a.out && !a.hit) { why = "route_sealed"; continue; }
            if (!a.hit && !leaves(p, mine)) { why = "route_blocked"; continue; }
            Scan b = bay.distSqr(other.pos()) < 64 * 64 ? scan(home, bay, other.pos(), true) : scan(home, bay, null, true); if (!b.hit && !(b.out && leaves(p, other))) { why = "route_blocked"; continue; }
            boolean ok = true; for (int i = 0; i + 1 < c.size(); i++) ok &= leaves(p, c.get(i).to) && leaves(p, c.get(i + 1).from); if (!ok) { why = "route_blocked"; continue; }
            return new Way(null, a.path, true, !a.hit && !here.dimensionType().hasCeiling(), mine.pos());
        }
        return new Way(why, true);
    }
    private static void chain(List<Passage> all, net.minecraft.resources.ResourceKey<Level> at, net.minecraft.resources.ResourceKey<Level> to, List<Passage> done, List<List<Passage>> out) {
        if (at == to) { if (!done.isEmpty()) out.add(List.copyOf(done)); return; } if (done.size() >= HOPS || out.size() > 12) return;
        for (Passage q : all) if (q.from.dimension() == at && done.stream().noneMatch(d -> d.from.dimension() == q.to.dimension())) { done.add(q); chain(all, q.to.dimension(), to, done, out); done.remove(done.size() - 1); }
    }

    // ------------------------------------------------------------------ portais
    private static final Map<ServerPlayer, GlobalPos> CROSSING = new WeakHashMap<>();
    /** Bloco de portal deste ponto, do jogo ou de outro mod, ou nulo. */
    private static BlockPos portal(ServerLevel l, BlockPos p) { for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 2, 1))) if (l.getBlockState(q).getBlock() instanceof Portal) return q.immutable(); return null; }
    /** O portal pode ter sido quebrado desde entao. */
    private static boolean stands(ServerPlayer p, List<Passage> c) { for (Passage q : c) { ServerLevel l = p.server.getLevel(q.from.dimension()); if (l == null || portal(l, q.from.pos()) == null) return false; } return true; }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void leaving(EntityTravelToDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) { BlockPos q = portal(p.serverLevel(), p.blockPosition()); if (q == null) CROSSING.remove(p); else CROSSING.put(p, GlobalPos.of(p.level().dimension(), q)); } }
    @SubscribeEvent static void arrived(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return; GlobalPos from = CROSSING.remove(p); if (from == null || from.dimension() != e.getFrom()) return; BlockPos back = portal(p.serverLevel(), p.blockPosition()); GlobalPos to = GlobalPos.of(p.level().dimension(), back != null ? back : p.blockPosition());
        learn(p, new Passage(from, to)); if (back != null) learn(p, new Passage(to, from)); // portal dos dois lados serve para ir e voltar
    }
    public static void learn(ServerPlayer p, Passage n) { List<Passage> l = new ArrayList<>(p.getData(Reg.PASSAGES)); l.removeIf(q -> q.from.dimension() == n.from.dimension() && q.to.dimension() == n.to.dimension() && q.from.pos().distSqr(n.from.pos()) < 64); l.add(0, n); while (l.size() > KNOWN) l.remove(l.size() - 1); p.setData(Reg.PASSAGES, List.copyOf(l)); }
    private static List<Passage> known(ServerPlayer p) {
        List<Passage> l = new ArrayList<>(p.getData(Reg.PASSAGES)); ServerLevel end = p.server.getLevel(Level.END); if (l.stream().noneMatch(q -> q.to.dimension() == Level.END) && p.level() != end || end == null) return l;
        for (int y = 40; y < 100; y++) if (end.getBlockState(new BlockPos(1, y, 0)).is(Blocks.END_PORTAL)) { l.add(new Passage(GlobalPos.of(Level.END, new BlockPos(1, y, 0)), GlobalPos.of(Level.OVERWORLD, SPAWN))); break; } return l; // a saida do End e sempre no centro
    }
    /** Chegada ao mundo principal pelo End: a ceu aberto, sem ponto certo. */
    private static final BlockPos SPAWN = new BlockPos(0, 320, 0);

    // ------------------------------------------------------------------ busca
    private static final Map<GlobalPos, Scan> SEEN = new HashMap<>();
    private static boolean leaves(ServerPlayer p, GlobalPos g) { if (g.pos().equals(SPAWN)) return true; ServerLevel l = p.server.getLevel(g.dimension()); return l != null && scan(l, g.pos(), null, true).out; }
    /** Sai deste ponto por blocos livres. out: chegou ao ceu aberto ou, onde ha teto, foi longe; hit: chegou ao alvo. load: pode carregar os pedacos em volta. */
    private static Scan scan(ServerLevel l, BlockPos from, BlockPos goal, boolean load) {
        long now = l.getServer().overworld().getGameTime(); if (now != tick) { tick = now; NOW.clear(); } List<Object> ask = Arrays.asList(l.dimension(), from, goal, load); Scan had = NOW.get(ask); if (had == null) { had = DENIED.get(ask); if (had == null || Math.abs(now - had.time) > 20) { had = search(l, from, goal, load, now); DENIED.values().removeIf(k -> Math.abs(now - k.time) > 20); if (!had.out && !had.hit) DENIED.put(ask, had); } NOW.put(ask, had); } return had;
    }
    /** O mesmo pedido consulta a busca mais de uma vez no mesmo tick. */
    private static final Map<List<Object>, Scan> NOW = new HashMap<>(), /** um nao vale por um segundo */ DENIED = new HashMap<>(); private static long tick;
    private static Scan search(ServerLevel l, BlockPos from, BlockPos goal, boolean load, long now) {
        GlobalPos key = GlobalPos.of(l.dimension(), from); if (load && goal == null) { SEEN.values().removeIf(s -> Math.abs(now - s.time) > 60); Scan s = SEEN.get(key); if (s != null) return s; }
        boolean roof = l.dimensionType().hasCeiling(); Long2LongOpenHashMap prev = new Long2LongOpenHashMap(4096); LongArrayList[] open = new LongArrayList[QUEUE]; it.unimi.dsi.fastutil.ints.IntArrayList[] walked = new it.unimi.dsi.fastutil.ints.IntArrayList[QUEUE]; int low = 0; Chunks c = new Chunks(l, load ? 12 : 0); // fila por faixas de prioridade: sem ordenar nada
        long start = from.asLong(), found = 0, exit = 0; boolean out = false, hit = false, any = false, exits = false; prev.put(start, start); (open[0] = new LongArrayList()).add(start); (walked[0] = new it.unimi.dsi.fastutil.ints.IntArrayList()).add(0); int n = 0; BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        while (n++ < NODES) {
            while (low < QUEUE && (open[low] == null || open[low].isEmpty())) low++; if (low >= QUEUE) break; long at = open[low].removeLong(open[low].size() - 1); int g = walked[low].removeInt(walked[low].size() - 1), x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            if (goal != null && goal.distSqr(q.set(x, y, z)) <= 3) { found = at; hit = any = true; break; }
            if (!exits && (roof ? from.distSqr(q.set(x, y, z)) >= FAR * FAR : c.sky(x, y, z))) { exits = true; exit = at; if (goal == null || !roof) { out = any = true; found = at; break; } } // a ceu aberto, o resto do trajeto e livre
            for (Direction d : SIDES) {
                int a = x + d.getStepX(), b = y + d.getStepY(), e = z + d.getStepZ(); long k = BlockPos.asLong(a, b, e); if (prev.containsKey(k) || !c.free(a, b, e)) continue; prev.put(k, at);
                int h = goal != null && roof ? goal.distManhattan(q.set(a, b, e)) : roof ? Math.max(0, FAR - (int) Math.sqrt(from.distSqr(q.set(a, b, e)))) : c.under(a, b, e), f = Math.min(QUEUE - 1, g + 1 + h * 3); if (f < low) low = f;
                if (open[f] == null) { open[f] = new LongArrayList(); walked[f] = new it.unimi.dsi.fastutil.ints.IntArrayList(); } open[f].add(k); walked[f].add(g + 1);
            }
        }
        if (!any && exits) { out = any = true; found = exit; } List<BlockPos> path = new ArrayList<>(); if (any) for (long k = found; ; k = prev.get(k)) { path.add(0, BlockPos.of(k)); if (k == start) break; }
        Scan s = new Scan(out, hit, path, now); if (load && goal == null) SEEN.put(key, s); return s;
    }
    /** Leitura rapida de blocos, com um limite de pedacos a carregar. */
    private static final class Chunks {
        final ServerLevel l; int budget; final Long2ObjectOpenHashMap<LevelChunk> seen = new Long2ObjectOpenHashMap<>(); final BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(); Chunks(ServerLevel l, int budget) { this.l = l; this.budget = budget; }
        private long lastKey = Long.MIN_VALUE; private LevelChunk last;
        LevelChunk at(int x, int z) { long k = ChunkPos.asLong(x >> 4, z >> 4); if (k != lastKey) { last = find(x, z); lastKey = k; } return last; }
        private LevelChunk find(int x, int z) { long k = ChunkPos.asLong(x >> 4, z >> 4); if (seen.containsKey(k)) return seen.get(k); LevelChunk c = l.getChunkSource().getChunkNow(x >> 4, z >> 4); if (c == null && budget-- > 0) c = l.getChunk(x >> 4, z >> 4); seen.put(k, c); return c; }
        private int top(int x, int z) { LevelChunk c = at(x, z); return c == null ? Integer.MAX_VALUE : c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1; }
        boolean sky(int x, int y, int z) { return y >= top(x, z); } int under(int x, int y, int z) { int t = top(x, z); return t == Integer.MAX_VALUE ? 64 : Math.max(0, t - y); }
        /** Uma peca passa por aqui? Portas, alcapoes e porteiras o Jervis abre; lava, nao. */
        boolean free(int x, int y, int z) {
            if (y < l.getMinBuildHeight() || y > l.getMaxBuildHeight() + 8) return false; if (y >= l.getMaxBuildHeight()) return !l.dimensionType().hasCeiling(); LevelChunk c = at(x, z); if (c == null) return false; BlockState s = c.getBlockState(q.set(x, y, z)); if (s.isAir()) return true; if (s.getFluidState().is(FluidTags.LAVA)) return false;
            Block b = s.getBlock(); if (b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || s.is(BlockTags.CLIMBABLE)) return true; var v = s.getCollisionShape(l, q); return v.isEmpty() || v.max(Direction.Axis.Y) <= .25;
        }
    }
    /** Os pontos por onde as pecas passam, comecando longe e terminando no jogador; limit: tamanho do trecho que se ve. */
    public static List<Vec3> inbound(Way w, int limit) { List<Vec3> l = new ArrayList<>(); if (w.path.isEmpty()) return l; if (w.sky && w.path.size() - 1 <= limit) l.add(above(w)); for (int i = Math.min(w.path.size() - 1, limit); i > 0; i--) l.add(w.path.get(i).getCenter()); if (l.isEmpty()) l.add(w.path.get(0).getCenter()); return l; }
    /** far: some no horizonte em vez de seguir ate a doca. */
    public static List<Vec3> outbound(Way w, int limit, boolean far) { List<Vec3> l = new ArrayList<>(); if (w.path.isEmpty()) return l; for (int i = 1; i < Math.min(w.path.size(), limit); i++) l.add(w.path.get(i).getCenter()); if (far && w.sky && w.path.size() <= limit) l.add(above(w)); if (l.isEmpty()) l.add(w.path.get(0).getCenter()); return l; }
    /** Um ponto alto, na direcao da doca ou do portal. */
    private static Vec3 above(Way w) { Vec3 e = w.path.get(w.path.size() - 1).getCenter(), d = w.toward.getCenter().subtract(e).multiply(1, 0, 1); return e.add((d.lengthSqr() < 1 ? new Vec3(1, 0, 0) : d.normalize()).scale(30)).add(0, 16, 0); }
    private Route() {}
}

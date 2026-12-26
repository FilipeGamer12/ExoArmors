package dev.exoarmors.client;

import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.*;
import net.minecraft.core.*;
import net.minecraft.tags.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A MK1 nao voa: o Jervis a leva a pe. Procura o caminho por trechos, sobe degraus, desce, pula vaos de um bloco, nada e abre portas, desviando do que machuca. */
final class Walker {
    /** NEAREST: nao ha caminho ate la, e este e o ponto mais perto. */
    static final int GOING = 0, ARRIVED = 1, STUCK = 2, NEAREST = 3;
    private static final int DROP = 3;
    private static List<BlockPos> path = List.of(); private static int at, wait, still, fails, jams, knock; private static boolean on, last, jump, run; private static Vec3 dir = Vec3.ZERO; private static double left;
    private static final LongOpenHashSet BLOCKED = new LongOpenHashSet();
    /** No mesmo navio que o destino, o caminho todo e medido nas coordenadas dele: este e um bloco do navio. Nulo em terra. */
    private static BlockPos deck; /** Em terra, os navios por perto contam como blocos. */ private static dev.exoarmors.compat.Ships.Hulls hull;
    private static Vec3 me(Player p) { return deck == null ? p.position() : dev.exoarmors.compat.Ships.inside(p.level(), deck, p.position()); }
    private static BlockState state(Level l, BlockPos p) { BlockState s = l.getBlockState(p); if (hull == null || s.blocksMotion()) return s; BlockPos q = hull.at(p.getCenter()); return q == null ? s : l.getBlockState(q); }
    static float heading;
    static boolean on() { return on; }
    static void start(Player p) { stop(); on = true; heading = p.getYRot(); }
    static void stop() { on = last = jump = run = false; at = wait = still = fails = jams = knock = 0; path = List.of(); dir = Vec3.ZERO; BLOCKED.clear(); deck = null; hull = null; }

    /** Um tick de caminhada. to: o bloco de destino, que pode ser de um navio; spot: onde ele esta no mundo. */
    static int tick(Minecraft mc, LocalPlayer p, BlockPos end, Vec3 spot) {
        BlockPos on = dev.exoarmors.compat.Ships.block(p), ship = dev.exoarmors.compat.Ships.same(p.level(), on, end) ? end : null; if ((p.onGround() || p.isInWater()) && !Objects.equals(ship, deck)) { deck = ship; path = List.of(); at = still = wait = fails = 0; last = false; left = 1e9; BLOCKED.clear(); }
        BlockPos goal = deck != null ? deck : BlockPos.containing(spot); hull = deck != null ? null : dev.exoarmors.compat.Ships.around(p.level(), p.position(), 48); int r = step(mc, p, goal, me(p)); if (deck != null) { dir = dev.exoarmors.compat.Ships.out(p.level(), deck, dir).multiply(1, 0, 1); if (dir.lengthSqr() > 1e-4) dir = dir.normalize(); heading = dev.exoarmors.compat.Ships.yaw(p.level(), deck, heading); } return r;
    }
    private static int step(Minecraft mc, LocalPlayer p, BlockPos goal, Vec3 me) {
        Level l = p.level(); dir = Vec3.ZERO; jump = run = false; if (wait > 0) wait--; if (knock > 0) knock--; boolean wet = p.isInWater();
        if (there(me.x, me.y, me.z, goal)) return ARRIVED;
        while (at < path.size()) { BlockPos q = path.get(at); if (Math.hypot(q.getX() + .5 - me.x, q.getZ() + .5 - me.z) > .4 || Math.abs(height(l, q) - me.y) > (wet ? 1.3 : .65)) break; at++; still = 0; left = 1e9; fails = 0; if (at % 12 == 0 && jams > 0) jams--; }
        if (at >= path.size()) {
            if (last) return NEAREST; jump = wet; if (wait > 0 || !p.onGround() && !wet) return GOING; wait = 8;
            if (!plan(l, feet(l, me), goal, 6000) && !plan(l, feet(l, me), goal, 26000)) { BLOCKED.clear(); return ++fails > (edge ? 30 : 2) ? STUCK : GOING; } /* na beira do que ja carregou, espera o resto do mapa chegar */ if (path.isEmpty()) return last ? NEAREST : GOING;
        }
        BlockPos to = path.get(at), from = at > 0 ? path.get(at - 1) : BlockPos.containing(me); double tx = to.getX() + .5 - me.x, tz = to.getZ() + .5 - me.z, d = Math.hypot(tx, tz), up = height(l, to) - me.y; boolean gap = Math.abs(to.getX() - from.getX()) + Math.abs(to.getZ() - from.getZ()) == 2 && (to.getX() == from.getX() || to.getZ() == from.getZ());
        if (d < left - .04) { left = d; still = 0; } else if (++still > 32) { BLOCKED.add(to.asLong()); path = List.of(); last = false; at = still = 0; left = 1e9; return ++jams > 6 ? STUCK : GOING; }
        if (d > 3.4) { path = List.of(); at = 0; last = false; return GOING; } // foi empurrado para longe: refaz
        if (d > .05) dir = new Vec3(tx / d, 0, tz / d); BlockPos ahead = path.get(Math.min(path.size() - 1, at + 2)); double ax = ahead.getX() + .5 - me.x, az = ahead.getZ() + .5 - me.z; if (Math.hypot(ax, az) > .6) heading = (float) Math.toDegrees(Math.atan2(-ax, az));
        jump = wet ? up > -.5 || p.isUnderWater() && up > -1 : p.onGround() && (up > .6 && d < 1.4 || gap && d < 1.7 || p.horizontalCollision && up > .3);
        run = !wet && path.size() - at > 4; for (int i = at; run && i < at + 4; i++) { BlockPos a = i == 0 ? from : path.get(i - 1), b = path.get(i); run = a.getY() == b.getY() && Math.abs(a.getX() - b.getX()) < 2 && Math.abs(a.getZ() - b.getZ()) < 2; }
        for (int i = Math.max(0, at - 1); i < Math.min(path.size(), at + 2) && knock == 0; i++) for (int k = 0; k < 2; k++) { // porta ou portao no caminho
            BlockPos q = path.get(i).above(k); BlockState s = state(l, q); if (!door(s) || s.getValue(BlockStateProperties.OPEN) || q.getCenter().distanceTo(me.add(0, p.getEyeHeight(), 0)) > 3) continue; if (hull != null && hull.at(q.getCenter()) != null) q = hull.at(q.getCenter());
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(q.getCenter(), Direction.getNearest(-dir.x, 0, -dir.z), q, false)); p.swing(InteractionHand.MAIN_HAND); knock = 12; break;
        }
        return GOING;
    }
    /** Troca as teclas de andar pelo rumo, medido a partir da camera, que continua livre. */
    static void input(Player p, Input in) {
        double r = Math.toRadians(p.getYRot()), s = Math.sin(r), c = Math.cos(r); float f = (float) (dir.z * c - dir.x * s), e = (float) (dir.x * c + dir.z * s);
        in.forwardImpulse = f; in.leftImpulse = e; in.up = f > .1f; in.down = f < -.1f; in.left = e > .1f; in.right = e < -.1f; in.jumping = jump; in.shiftKeyDown = false; p.setSprinting(run && f > .8f && (p.getFoodData().getFoodLevel() > 6 || p.isCreative()));
    }
    private static boolean there(double x, double y, double z, BlockPos g) { double dy = g.getY() - y; return Math.hypot(g.getX() + .5 - x, g.getZ() + .5 - z) < 1.7 && dy < 2.2 && dy > -2.2; }

    // ------------------------------------------------------------------ caminho
    private static final class Node { final BlockPos p; final float g, f; Node(BlockPos p, float g, float f) { this.p = p; this.g = g; this.f = f; } }
    private static final Long2FloatOpenHashMap FLOOR = new Long2FloatOpenHashMap(); private static boolean edge;
    private static float far(BlockPos a, BlockPos g) { float x = Math.abs(a.getX() - g.getX()), z = Math.abs(a.getZ() - g.getZ()); return Math.max(x, z) + .414f * Math.min(x, z) + .6f * Math.abs(a.getY() - g.getY()); }
    private static BlockPos feet(Level l, Vec3 me) { BlockPos b = BlockPos.containing(me); for (BlockPos q : new BlockPos[]{b, b.above(), b.below()}) { float h = floor(l, q); if (!Float.isNaN(h) && Math.abs(h - me.y) < .7) return q; } BlockPos best = b; double m = 9; for (BlockPos q : BlockPos.betweenClosed(b.offset(-1, -1, -1), b.offset(1, 1, 1))) { float h = floor(l, q); double d = q.getBottomCenter().distanceTo(me); if (!Float.isNaN(h) && Math.abs(h - me.y) < .7 && d < m) { m = d; best = q.immutable(); } } return best; } // na beirada de um bloco
    /** Falso se o trecho achado nao aproxima do destino. */
    private static boolean plan(Level l, BlockPos start, BlockPos goal, int limit) {
        FLOOR.clear(); FLOOR.defaultReturnValue(-9999); edge = false; path = List.of(); at = still = 0; left = 1e9; last = false;
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Float.compare(a.f, b.f)); Long2FloatOpenHashMap cost = new Long2FloatOpenHashMap(); cost.defaultReturnValue(Float.MAX_VALUE); Long2ObjectOpenHashMap<BlockPos> back = new Long2ObjectOpenHashMap<>(); float h0 = far(start, goal), bh = h0; BlockPos best = start;
        open.add(new Node(start, 0, h0)); cost.put(start.asLong(), 0); int n = 0; boolean done = false;
        while (!open.isEmpty() && n < limit) {
            Node c = open.poll(); if (c.g > cost.get(c.p.asLong())) continue; n++; float h = far(c.p, goal); if (h < bh) { bh = h; best = c.p; }
            if (there(c.p.getX() + .5, c.p.getY(), c.p.getZ() + .5, goal) && Math.hypot(c.p.getX() - goal.getX(), c.p.getZ() - goal.getZ()) < 1.5) { best = c.p; done = true; break; } if (h0 - h > 60) { best = c.p; bh = h; break; } // ja e um bom trecho: o resto se ve de la
            spread(l, c, (q, w) -> { float g = c.g + w; long k = q.asLong(); if (BLOCKED.contains(k) || g >= cost.get(k)) return; cost.put(k, g); back.put(k, c.p); open.add(new Node(q, g, g + far(q, goal) * 1.15f)); });
        }
        last = done || open.isEmpty() && !edge && BLOCKED.isEmpty(); if (!done && !last && h0 - bh < 2) return false;
        LinkedList<BlockPos> r = new LinkedList<>(); for (BlockPos q = best; q != null && !q.equals(start); q = back.get(q.asLong())) r.addFirst(q); path = List.copyOf(r); return true;
    }
    private interface Out { void add(BlockPos p, float cost); }
    private static void spread(Level l, Node c, Out out) {
        BlockPos p = c.p; float h = floor(l, p); if (Float.isNaN(h)) h = p.getY(); boolean wet = water(l, p), tall = free(l, p.above(2)); boolean[] flat = new boolean[4];
        for (int i = 0; i < 4; i++) {
            Direction d = Direction.from2DDataValue(i); BlockPos n = p.relative(d); float f = floor(l, n); boolean w = water(l, n);
            if (!Float.isNaN(f)) { if (f - h < .61 || f - h < 1.21 && tall) { flat[i] = Math.abs(f - h) < .1 && !w; out.add(n, 1 + (w ? 2.5f : 0) + Math.max(0, f - h) * .5f); } continue; }
            BlockPos u = n.above(); f = floor(l, u); if (!Float.isNaN(f) && f - h < 1.21 && tall) { out.add(u, 1.7f); continue; }
            if (!free(l, n) || !free(l, n.above())) continue; boolean fell = false;
            for (int k = 1; k <= DROP; k++) { BlockPos m = n.below(k); f = floor(l, m); if (!Float.isNaN(f)) { out.add(m, 1 + k * .4f + (water(l, m) ? 2.5f : 0)); fell = true; break; } if (!free(l, m)) break; }
            BlockPos g = p.relative(d, 2); f = floor(l, g); if (!wet && tall && !Float.isNaN(f) && !water(l, g) && f - h < .1 && f - h > -1.1 && free(l, n.above(2)) && free(l, g.above(2))) out.add(g, fell ? 5 : 3.5f); // vao de um bloco
        }
        for (int i = 0; i < 4; i++) { int j = (i + 1) % 4; if (!flat[i] || !flat[j]) continue; BlockPos n = p.relative(Direction.from2DDataValue(i)).relative(Direction.from2DDataValue(j)); float f = floor(l, n); if (!Float.isNaN(f) && Math.abs(f - h) < .1) out.add(n, 1.414f + (water(l, n) ? 2.5f : 0)); }
        if (wet) { if (water(l, p.above()) && free(l, p.above(2))) out.add(p.above(), 1.5f); if (water(l, p.below()) && free(l, p)) out.add(p.below(), 4); }
    }
    /** Altura dos pes de quem para nesta celula; NaN se nao da para ficar nela. */
    private static float floor(Level l, BlockPos p) { long k = p.asLong(); float f = FLOOR.get(k); if (f != -9999) return f; f = measure(l, p); FLOOR.put(k, f); return f; }
    private static float height(Level l, BlockPos p) { float f = measure(l, p); return Float.isNaN(f) ? p.getY() : f; }
    private static float measure(Level l, BlockPos p) {
        if (l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) { edge |= deck == null; return Float.NaN; } /* no cliente, hasChunk diz sempre que sim; em volta do navio nao ha mais nada a carregar */ BlockState s = state(l, p); if (harms(s) || !free(l, p.above())) return Float.NaN; double own = door(s) ? 0 : top(l, p, s); if (own > .57 || own > .2 && !free(l, p.above(2))) return Float.NaN;
        if (own > 0) return (float) (p.getY() + own); if (s.getFluidState().is(FluidTags.WATER)) return p.getY(); BlockPos b = p.below(); BlockState u = state(l, b); if (harms(u) || u.is(Blocks.MAGMA_BLOCK)) return Float.NaN; double t = top(l, b, u); return t > .57 && t <= 1 ? (float) (b.getY() + t) : Float.NaN;
    }
    private static double top(Level l, BlockPos p, BlockState s) { VoxelShape c = s.getCollisionShape(l, p); return c.isEmpty() ? 0 : c.max(Direction.Axis.Y); }
    private static boolean water(Level l, BlockPos p) { return state(l, p).getFluidState().is(FluidTags.WATER); }
    /** O corpo passa por aqui? */
    private static boolean free(Level l, BlockPos p) { BlockState s = state(l, p); return !harms(s) && (door(s) || top(l, p, s) == 0); }
    private static boolean door(BlockState s) { return s.getBlock() instanceof DoorBlock d && d.type().canOpenByHand() || s.getBlock() instanceof FenceGateBlock; }
    private static boolean harms(BlockState s) {
        return s.getFluidState().is(FluidTags.LAVA) || s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES) || s.is(BlockTags.PORTALS) || s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.COBWEB) || s.is(Blocks.POINTED_DRIPSTONE);
    }
    private Walker() {}
}

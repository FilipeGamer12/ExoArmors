package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.compat.Ships;
import dev.exoarmors.data.SuitState;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Lanterna dos capacetes da Toupeira e da DeepSea. A luz e de verdade, mas so no mundo deste cliente: blocos de luz do jogo seguem o facho, sem o servidor saber e sem deixar nada para tras. */
public final class HeadLamp {
    private static final Map<BlockPos, BlockState> LIT = new HashMap<>(); /* lugar aceso e o que havia nele */ private static ClientLevel world; private static final int REACH = 26;
    public static int lit() { return LIT.size(); }
    static boolean on(Player p) { return Suit.state(p).has(SuitState.LAMP) && SuitType.lamp(Suit.at(p, EquipmentSlot.HEAD)) && !p.isSpectator() && (p.isCreative() || Suit.energy(p) > 0); }
    static void clear() { LIT.clear(); world = null; }

    static void tick(Minecraft mc) {
        if (world != mc.level) { LIT.clear(); world = mc.level; } if (world == null || LIT.isEmpty() && world.players().stream().noneMatch(HeadLamp::on) || world.getGameTime() % 2 != 0) return;
        Map<BlockPos, Integer> want = new HashMap<>(); for (Player p : world.players()) if (on(p) && p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) < 80 * 80) beam(p, want);
        for (var i = LIT.entrySet().iterator(); i.hasNext(); ) { var e = i.next(); if (want.containsKey(e.getKey())) continue; if (world.getBlockState(e.getKey()).is(Blocks.LIGHT)) put(e.getKey(), e.getValue()); i.remove(); } // se o servidor pos outro bloco ali, ele fica
        want.forEach((q, n) -> { BlockState s = world.getBlockState(q); boolean ours = LIT.containsKey(q) && s.is(Blocks.LIGHT); if (!ours && !free(s)) return; if (!ours) LIT.put(q, s); BlockState l = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, n).setValue(LightBlock.WATERLOGGED, LIT.get(q).is(Blocks.WATER)); if (s != l) put(q, l); });
    }
    private static boolean free(BlockState s) { return s.isAir() || s.is(Blocks.WATER) && s.getFluidState().isSource(); }
    private static void put(BlockPos q, BlockState s) { world.setBlock(q, s, 4 | 16); } // o proprio motor de luz redesenha o que mudou
    /** Um clarao onde o facho bate, outros pelo caminho e um fraco em volta do capacete. */
    private static void beam(Player p, Map<BlockPos, Integer> want) {
        Vec3 a = p.getEyePosition(), d = p.getLookAngle(); HitResult h = world.clip(new ClipContext(a, a.add(d.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); double far = h.getType() == HitResult.Type.MISS ? REACH : Math.min(REACH, Ships.hit(world, h).distanceTo(a));
        spot(a.add(d.scale(Math.max(0, far - .6))), h.getType() == HitResult.Type.MISS ? 11 : 15, want); for (double t = far - 7; t > 3; t -= 7) spot(a.add(d.scale(t)), 13, want); spot(a, 10, want);
    }
    /** A celula livre mais perto; fica na que ja esta acesa se ela servir, para a luz nao tremer. */
    private static void spot(Vec3 v, int n, Map<BlockPos, Integer> want) {
        BlockPos c = BlockPos.containing(v), best = null; double near = 2.2; for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) { boolean had = LIT.containsKey(q); if (!had && !free(world.getBlockState(q))) continue; double far = q.getCenter().distanceTo(v) - (had ? .45 : 0); if (far < near) { near = far; best = q.immutable(); } } if (best != null) want.merge(best, n, Math::max);
    }
    /** O facho visto de fora: um cone palido saindo da lampada. */
    static void render(net.minecraft.client.renderer.MultiBufferSource buf, Minecraft mc, Vec3 cam, float pt) {
        for (Player p : mc.level.players()) { if (!on(p) || p.isInvisible()) continue; if (Suit.at(p, EquipmentSlot.HEAD) == SuitType.MK26) { deep(Energy.to(buf), p, mc, cam, pt); continue; } if (mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson()) continue; VertexConsumer v = Energy.to(buf); Vec3 d = p.getViewVector(pt), a = p.getEyePosition(pt).add(d.scale(.42)).add(0, .22, 0).subtract(cam); for (int i = 0; i < 3; i++) ShieldFx.ribbon(v, a, a.add(d.scale(6.5 - i)), .1f, 1.35f - i * .4f, 0xFFC868, .15f, 0); }
    }
    /** Os dois farois azulados da DeepSea: cones vistos de fora e a mancha azul onde o facho bate. */
    private static void deep(VertexConsumer v, Player p, Minecraft mc, Vec3 cam, float pt) {
        Vec3 d = p.getViewVector(pt), eye = p.getEyePosition(pt), side = d.cross(new Vec3(0, 1, 0)); side = side.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot() + 90) : side.normalize(); HitResult h = p.level().clip(new ClipContext(eye, eye.add(d.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        boolean self = mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson(); if (h.getType() != HitResult.Type.MISS) { Vec3 at = Ships.hit(p.level(), h); double far = at.distanceTo(eye); float r = (float) (.9 + far * .24), a = (float) Math.min(.36, .52 - far * .014);
            if (self) { double k = .4; at = eye.add(at.subtract(eye).scale(k)).subtract(cam); ShieldFx.disc(v, at, (float) (r * k), BLUE, a); ShieldFx.disc(v, at, (float) (r * k * .45), 0xBFE6FF, a * .7f); } // mais perto do olho e menor na mesma medida: na tela e igual, mas nem o chao nem a parede a cortam
            else { Vec3 n = h instanceof BlockHitResult q ? Vec3.atLowerCornerOf(q.getDirection().getNormal()) : d.scale(-1); at = at.add(n.scale(.04)).subtract(cam); flat(v, at, n, r, BLUE, a); flat(v, at, n, r * .45f, 0xBFE6FF, a * .7f); } }
        if (self) return; Vec3 up = side.cross(d); for (int s = -1; s <= 1; s += 2) { Vec3 a = eye.add(d.scale(.3)).add(side.scale(.25 * s)).add(up.scale(.26)).subtract(cam); for (int i = 0; i < 3; i++) ShieldFx.ribbon(v, a, a.add(d.scale(6.5 - i)), .09f, 1.25f - i * .35f, BLUE, .13f, 0); }
    }
    /** Mancha deitada sobre a face iluminada. */
    private static void flat(VertexConsumer v, Vec3 c, Vec3 n, float r, int rgb, float a) {
        Vec3 x = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(n).normalize().scale(r), y = n.cross(x); int in = HeadLamp.argb(rgb, a), out = HeadLamp.argb(rgb, 0);
        for (int i = 0; i < 16; i += 2) for (int side = 0; side < 2; side++) { dot(v, c, in); for (int j = 0; j < 3; j++) { double t = (i + (side == 0 ? j : 2 - j)) * Math.PI / 8; dot(v, c.add(x.scale(Math.cos(t))).add(y.scale(Math.sin(t))), out); } } // dos dois lados
    }
    private static void dot(VertexConsumer v, Vec3 q, int c) { v.addVertex((float) q.x, (float) q.y, (float) q.z).setColor(c); }
    private static int argb(int rgb, float a) { return (int) (255 * Mth.clamp(a, 0, 1)) << 24 | rgb; }
    private static final int BLUE = 0x5FB4FF;
    private HeadLamp() {}
}

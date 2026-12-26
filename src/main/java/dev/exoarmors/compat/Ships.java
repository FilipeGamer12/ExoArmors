package dev.exoarmors.compat;

import dev.ryanhcode.sable.companion.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Navios do Sable, o motor do Create Aeronautics. Os blocos de um navio ficam guardados longe, num canto do mesmo mundo, e o Sable os mostra em outro lugar;
 * jogadores e pecas voando continuam nas coordenadas do mundo. Sem o Sable, tudo aqui devolve o que recebeu.
 */
public final class Ships {
    public static final boolean ON = ModList.get().isLoaded("sable");
    /** Onde um ponto dado nas coordenadas dos blocos esta de verdade. */
    public static Vec3 real(Level l, Vec3 p) { return ON && l != null ? Inner.real(l, p) : p; }
    public static Vec3 real(Level l, BlockPos p) { return real(l, p.getCenter()); }
    public static double distanceSqr(Level l, BlockPos p, Vec3 to) { return real(l, p).distanceToSqr(to); }
    /** Onde um raio bateu, no mundo: num navio, o jogo devolve o ponto nas coordenadas dele. */
    public static Vec3 hit(Level l, net.minecraft.world.phys.HitResult h) { return real(l, h.getLocation()); }
    /** O bloco de navio que ocupa este ponto do mundo, ou nulo. */
    public static BlockPos at(Level l, Vec3 world) { return ON ? Inner.at(l, world) : null; }
    /** O mesmo que real, no quadro que esta sendo desenhado: acompanha o navio sem tremer. So no cliente. */
    public static Vec3 seen(Level l, Vec3 p, float pt) { return ON && l != null ? Drawn.seen(l, p, pt) : p; }
    /** Um ponto do mundo, visto pelo navio que leva este bloco. */
    public static Vec3 inside(Level l, BlockPos home, Vec3 world) { return ON && l != null ? Inner.inside(l, home, world) : world; }
    /** Bloco em que a entidade esta: do navio onde ela pisa ou do mundo. */
    public static BlockPos block(Entity e) { return ON ? Inner.block(e) : e.blockPosition(); }
    /** Um rumo dos blocos (0 a 360) com o giro do navio. */
    public static float yaw(Level l, BlockPos home, float yaw) { return ON && l != null ? Inner.yaw(l, home, yaw) : yaw; }
    /** O contrario de yaw: um rumo do mundo, medido a partir do navio. */
    public static float heading(Level l, BlockPos home, float yaw) { return ON && l != null ? Inner.heading(l, home, yaw) : yaw; }
    /** A entidade esta sendo levada por um navio. */
    public static boolean riding(Entity e) { return ON && Inner.riding(e); }
    /** Quanto o jogador pode estar fora do ponto (ao quadrado) antes de o servidor puxa-lo de volta. Num navio em movimento o servidor o ve sempre um instante atrasado: ali quem acerta o ponto e o proprio cliente. */
    public static double slack(Entity e, double land) { return riding(e) ? .5 : land; }
    /** Onde e como desenhar um bloco de navio neste quadro: o canto dele no mundo e o giro. Nulo fora de navios. So no cliente. */
    public record Frame(Vec3 at, org.joml.Quaternionf turn) {}
    public static Frame frame(Level l, BlockPos p, float pt) { return aboard(l, p) ? Drawn.frame(p, pt) : null; }
    /** Os dois blocos sao do mesmo navio. */
    public static boolean same(Level l, BlockPos a, BlockPos b) { return ON && l != null && Inner.of(l, a) != null && Inner.of(l, a) == Inner.of(l, b); }
    /** Uma direcao dos blocos do navio, no mundo. */
    public static Vec3 out(Level l, BlockPos home, Vec3 dir) { return ON && l != null ? Inner.out(l, home, dir) : dir; }
    /** Os cascos em volta de um ponto, para muitas perguntas seguidas; nulo se nao ha nenhum. */
    public interface Hulls { /** O bloco de navio que ocupa este ponto do mundo, ou nulo. */ BlockPos at(Vec3 world); }
    public static Hulls around(Level l, Vec3 c, double r) { return ON && l != null ? Inner.around(l, c, r) : null; }
    /** O mundo que o cliente mostra; nulo no servidor. */
    public static Level screen() { return ON ? Drawn.level() : null; }
    /** Este bloco e de um navio. */
    public static boolean aboard(Level l, BlockPos p) { return ON && l != null && Inner.plot(l, p); }
    /** Este bloco e de um navio que agora nao esta carregado. */
    public static boolean away(Level l, BlockPos p) { return aboard(l, p) && Inner.of(l, p) == null; }

    private static final class Inner {
        static SubLevelAccess of(Level l, BlockPos p) { return SableCompanion.INSTANCE.getContaining(l, (Vec3i) p); }
        static boolean plot(Level l, BlockPos p) { return SableCompanion.INSTANCE.isInPlotGrid(l, (Vec3i) p); }
        static Vec3 real(Level l, Vec3 p) { return SableCompanion.INSTANCE.projectOutOfSubLevel(l, p); }
        static Vec3 inside(Level l, BlockPos home, Vec3 world) { SubLevelAccess s = of(l, home); return s == null ? world : s.logicalPose().transformPositionInverse(world); }
        static Vec3 out(Level l, BlockPos home, Vec3 d) { SubLevelAccess s = of(l, home); return s == null ? d : s.logicalPose().transformNormal(d); }
        static Hulls around(Level l, Vec3 c, double r) {
            java.util.List<SubLevelAccess> near = new java.util.ArrayList<>(); for (SubLevelAccess s : SableCompanion.INSTANCE.getAllIntersecting(l, new dev.ryanhcode.sable.companion.math.BoundingBox3d(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r))) near.add(s); if (near.isEmpty()) return null;
            return w -> { for (SubLevelAccess s : near) if (s.boundingBox().contains(w.x, w.y, w.z)) { BlockPos q = BlockPos.containing(s.logicalPose().transformPositionInverse(w)); if (!l.getBlockState(q).isAir()) return q; } return null; };
        }
        static BlockPos at(Level l, Vec3 w) { for (SubLevelAccess s : SableCompanion.INSTANCE.getAllIntersecting(l, new dev.ryanhcode.sable.companion.math.BoundingBox3d(w.x - .1, w.y - .1, w.z - .1, w.x + .1, w.y + .1, w.z + .1))) { BlockPos q = BlockPos.containing(s.logicalPose().transformPositionInverse(w)); if (!l.getBlockState(q).isAir()) return q; } return null; }
        static BlockPos block(Entity e) { SubLevelAccess s = SableCompanion.INSTANCE.getTrackingSubLevel(e); return s == null ? e.blockPosition() : BlockPos.containing(s.logicalPose().transformPositionInverse(e.position().add(0, .05, 0))); }
        static boolean riding(Entity e) { return SableCompanion.INSTANCE.getTrackingSubLevel(e) != null; }
        static float heading(Level l, BlockPos home, float yaw) { SubLevelAccess s = of(l, home); if (s == null) return yaw; Vec3 d = s.logicalPose().transformNormalInverse(Vec3.directionFromRotation(0, yaw)); return d.horizontalDistanceSqr() < 1e-6 ? yaw : (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
        static float yaw(Level l, BlockPos home, float yaw) { SubLevelAccess s = of(l, home); if (s == null) return yaw; Pose3dc q = s.logicalPose(); Vec3 d = q.transformNormal(Vec3.directionFromRotation(0, yaw)); return d.horizontalDistanceSqr() < 1e-6 ? yaw : (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
    }
    private static final class Drawn {
        static Vec3 seen(Level l, Vec3 p, float pt) { ClientSubLevelAccess s = SableCompanion.INSTANCE.isInPlotGrid(l, p) ? SableCompanion.INSTANCE.getContainingClient(p) : null; return s == null ? p : s.renderPose(pt).transformPosition(p); }
        static Level level() { return SableCompanion.INSTANCE.getClientLevel(); }
        static Frame frame(BlockPos p, float pt) { ClientSubLevelAccess s = SableCompanion.INSTANCE.getContainingClient((Vec3i) p); if (s == null) return null; Pose3dc q = s.renderPose(pt); return new Frame(q.transformPosition(Vec3.atLowerCornerOf(p)), new org.joml.Quaternionf(q.orientation())); }
    }
    private Ships() {}
}

package dev.exoarmors.entity;

import dev.exoarmors.*;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.joml.Vector3f;

/** Cabo da Toupeira: um tripe no chao e um gancho no bloco distante. Fica no mundo, e qualquer jogador se pendura nele, nos dois sentidos. */
public class ZiplineEntity extends Entity {
    private static final EntityDataAccessor<Vector3f> END = SynchedEntityData.defineId(ZiplineEntity.class, EntityDataSerializers.VECTOR3); private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(ZiplineEntity.class, EntityDataSerializers.OPTIONAL_UUID); private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(ZiplineEntity.class, EntityDataSerializers.INT);
    /** Altura do cabo no tripe, distancia das maos ate os pes, e o declive maximo (seno). */
    public static final double POST = 1.9, HANG = 2.15, STEEP = .75; private static final ResourceLocation RIDE = ExoArmors.id("zipline"); private BlockPos hook = BlockPos.ZERO;
    private final Tip tip = new Tip(this);
    public ZiplineEntity(EntityType<?> t, Level l) { super(t, l); blocksBuilding = true; setId(ENTITY_COUNTER.getAndAdd(2) + 1); }
    /** O gancho na outra ponta: bater nele tambem derruba o cabo. */
    public static final class Tip extends net.neoforged.neoforge.entity.PartEntity<ZiplineEntity> {
        private Tip(ZiplineEntity z) { super(z); refreshDimensions(); }
        @Override protected void defineSynchedData(SynchedEntityData.Builder b) {} @Override protected void readAdditionalSaveData(CompoundTag t) {} @Override protected void addAdditionalSaveData(CompoundTag t) {}
        @Override public boolean isPickable() { return !getParent().isRemoved(); } @Override public boolean hurt(DamageSource s, float n) { return getParent().hurt(s, n); } @Override public boolean is(Entity e) { return this == e || getParent() == e; } @Override public EntityDimensions getDimensions(Pose p) { return EntityDimensions.fixed(.8f, .8f); } @Override public boolean shouldBeSaved() { return false; }
    }
    @Override public boolean isMultipartEntity() { return true; } @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return new net.neoforged.neoforge.entity.PartEntity<?>[]{tip}; } @Override public void setId(int id) { super.setId(id); if (tip != null) tip.setId(id + 1); }
    private void end() { Vec3 b = b(); tip.setPos(b.x, b.y - .4, b.z); tip.xo = tip.xOld = b.x; tip.yo = tip.yOld = b.y - .4; tip.zo = tip.zOld = b.z; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(END, new Vector3f()); b.define(OWNER, Optional.empty()); b.define(AGE, 0); }
    public Vec3 a() { return position().add(0, POST, 0); } public Vec3 b() { Vector3f e = entityData.get(END); return a().add(e.x, e.y, e.z); } public double length() { return entityData.get(END).length(); } public Vec3 way() { return b().subtract(a()).normalize(); }
    public UUID owner() { return entityData.get(OWNER).orElse(null); }
    /** Quanto do cabo ja saiu, de 0 a 1. */
    public float grown(float pt) { return (float) Math.min(1, (entityData.get(AGE) + pt) * 2.6 / Math.max(.1, length())); } public boolean ready() { return grown(0) >= 1; }
    /** Ponto do cabo mais perto deste, em blocos a partir do tripe. */
    public double along(Vec3 v) { return Math.clamp(v.subtract(a()).dot(way()), 0, length()); } public Vec3 at(double d) { return a().add(way().scale(d)); }
    private static final Crew<ZiplineEntity> ALL = new Crew<>();
    @Override public void onAddedToLevel() { super.onAddedToLevel(); ALL.add(this); } @Override public void onRemovedFromLevel() { super.onRemovedFromLevel(); ALL.drop(this); }
    public static List<ZiplineEntity> near(Level l, Vec3 v, double r) { return ALL.all(l, z -> z.ready() && z.at(z.along(v)).distanceTo(v) <= r); }

    // ------------------------------------------------------------------ disparo
    /** Finca o tripe aos pes do jogador e prende o gancho onde ele olha. */
    public static void fire(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); if (!p.onGround()) { tell(p, "zip_ground"); return; } int range = ExoConfig.get(ExoConfig.ZIP_RANGE); Vec3 eye = p.getEyePosition(), foot = p.position(); if (dev.exoarmors.compat.Ships.aboard(l, dev.exoarmors.compat.Ships.block(p))) { tell(p, "zip_ship"); return; }
        BlockHitResult h = l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); if (h.getType() == HitResult.Type.MISS) { tell(p, "zip_far", range); return; } if (h.getLocation().distanceTo(eye) > range + 2) { tell(p, "zip_ship"); return; } // o casco de um navio responde de longe
        Vec3 a = foot.add(0, POST, 0), b = h.getLocation().add(Vec3.atLowerCornerOf(h.getDirection().getNormal()).scale(.15)), d = b.subtract(a); if (d.length() < 4) { tell(p, "zip_short"); return; } if (Math.abs(d.y) / d.length() > STEEP) { tell(p, "zip_steep"); return; }
        if (l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) { tell(p, "zip_blocked"); return; } if (!Suit.use(p, ExoConfig.get(ExoConfig.ZIP_COST))) { tell(p, "energy"); return; }
        List<ZiplineEntity> mine = new ArrayList<>(ALL.all(l, z -> p.getUUID().equals(z.owner()))); mine.sort(Comparator.comparingInt((ZiplineEntity z) -> z.entityData.get(AGE)).reversed()); for (int i = 0; i <= mine.size() - ExoConfig.get(ExoConfig.ZIP_COUNT); i++) mine.get(i).drop(); // o mais velho cai
        ZiplineEntity z = new ZiplineEntity(Reg.ZIPLINE.get(), l); z.moveTo(foot.x, foot.y, foot.z, p.getYRot(), 0); z.hook = h.getBlockPos().immutable(); z.entityData.set(OWNER, Optional.of(p.getUUID())); z.entityData.set(END, new Vector3f((float) d.x, (float) d.y, (float) d.z)); l.addFreshEntity(z);
        Net.fx(p, 1, p.position(), p.position()); l.playSound(null, p.getX(), p.getY(), p.getZ(), Reg.ZIP_FIRE.get(), SoundSource.PLAYERS, 1, 1); Awards.give(p, "zipline");
    }
    private static void tell(ServerPlayer p, String k, Object... a) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + k, a).withColor(0xFF6B5A), true); }
    /** O cabo se desfaz: os dois apoios soltam faisca e corrente. */
    public void drop() { if (level() instanceof ServerLevel l) { Vec3 a = a(), b = b(); for (double d = 0; d < length(); d += 1.5) { Vec3 q = at(d); l.sendParticles(ParticleTypes.CRIT, q.x, q.y, q.z, 1, .05, .05, .05, 0); } l.playSound(null, a.x, a.y, a.z, Reg.ZIP_BREAK.get(), SoundSource.PLAYERS, 1, .8f); l.playSound(null, b.x, b.y, b.z, Reg.ZIP_BREAK.get(), SoundSource.PLAYERS, 1, .8f); } discard(); }

    @Override public void tick() {
        super.tick(); end(); if (level().isClientSide) return; int t = entityData.get(AGE); if (t < 72_000) entityData.set(AGE, t + 1); if (t == (int) Math.ceil(length() / 2.6)) { Vec3 b = b(); level().playSound(null, b.x, b.y, b.z, Reg.ZIP_HOOK.get(), SoundSource.PLAYERS, 1, 1); ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, b.x, b.y, b.z, 10, .1, .1, .1, .2); }
        if (t % 20 == 10 && (level().isLoaded(hook) && level().getBlockState(hook).getCollisionShape(level(), hook).isEmpty() || level().noBlockCollision(null, new AABB(getX() - .2, getY() - .15, getZ() - .2, getX() + .2, getY() + .02, getZ() + .2)))) drop(); // sem apoio num dos lados
    }
    @Override public boolean hurt(DamageSource s, float n) { if (level().isClientSide || isRemoved() || !(s.getEntity() instanceof Player p) || !p.mayBuild()) return false; drop(); return true; }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; } @Override public AABB getBoundingBoxForCulling() { return new AABB(a(), b()).inflate(1); }
    @Override protected void addAdditionalSaveData(CompoundTag t) { Vector3f e = entityData.get(END); t.putFloat("X", e.x); t.putFloat("Y", e.y); t.putFloat("Z", e.z); t.putLong("Hook", hook.asLong()); t.putInt("Age", entityData.get(AGE)); if (owner() != null) t.putUUID("Owner", owner()); }
    @Override protected void readAdditionalSaveData(CompoundTag t) { entityData.set(END, new Vector3f(t.getFloat("X"), t.getFloat("Y"), t.getFloat("Z"))); hook = BlockPos.of(t.getLong("Hook")); entityData.set(AGE, t.getInt("Age")); if (t.hasUUID("Owner")) entityData.set(OWNER, Optional.of(t.getUUID("Owner"))); }

    // ------------------------------------------------------------------ quem esta pendurado (servidor)
    public static boolean riding(Player p) { return Suit.state(p).has(SuitState.RIDING); }
    /** O cliente do jogador conduz; aqui so se confere que ele esta mesmo junto do cabo. */
    public static void hold(ServerPlayer p, int id, boolean on) {
        SuitState s = Suit.state(p); boolean ok = on && !p.isSpectator() && p.isAlive() && !p.isPassenger() && !s.has(SuitState.DOCKED) && p.level().getEntity(id) instanceof ZiplineEntity z && z.ready() && close(z, p, 4.5); if (ok) { if (s.has(SuitState.FLIGHT)) SuitServer.setFlight(p, s, false); s.zip = id; p.stopFallFlying(); }
        if (s.set(SuitState.RIDING, ok)) Net.syncState(p); SuitServer.modifier(p, NeoForgeMod.CREATIVE_FLIGHT, RIDE, ok ? 1 : 0, AttributeModifier.Operation.ADD_VALUE); // o servidor nao pode tomar por trapaca quem esta parado no ar
    }
    private static boolean close(ZiplineEntity z, Player p, double r) { Vec3 v = p.position().add(0, HANG, 0); return z.at(z.along(v)).distanceTo(v) <= r; }
    public static void tick(ServerPlayer p, SuitState s) { if (!s.has(SuitState.RIDING)) return; if (!(p.level().getEntity(s.zip) instanceof ZiplineEntity z) || !close(z, p, 4.5) || !p.isAlive() || s.has(SuitState.DOCKED)) { hold(p, 0, false); return; } p.resetFallDistance(); }
}

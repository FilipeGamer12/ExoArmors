package dev.exoarmors.entity;

import dev.exoarmors.*;
import java.util.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Disparo de energia: pulso ionico (MK2), plasma teleguiado (MK3) ou zangao (MK3). Sem alvo, o zangao circula o dono ate aparecer um. */
public class ExoBolt extends Projectile {
    public static final int ION = 0, PLASMA = 1, DRONE = 2;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ExoBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(ExoBolt.class, EntityDataSerializers.INT);
    /** Vaga na roda em volta do dono, a partir de 1; 0 quando nao esta circulando. */
    private static final EntityDataAccessor<Integer> RING = SynchedEntityData.defineId(ExoBolt.class, EntityDataSerializers.INT);
    public static final int SWARM = 6;
    private float damage;
    private int target = -1, slot, chase, waited; private boolean brief;

    public ExoBolt(EntityType<? extends ExoBolt> t, Level l) { super(t, l); noPhysics = true; }
    public ExoBolt(LivingEntity owner, int kind, float damage, Vec3 pos, Vec3 vel) {
        this(Reg.BOLT.get(), owner.level());
        setOwner(owner); entityData.set(KIND, kind); entityData.set(COLOR, dev.exoarmors.data.Paint.light(owner)); this.damage = damage;
        moveTo(pos.x, pos.y, pos.z); setDeltaMovement(vel); ProjectileUtil.rotateTowardsMovement(this, 1);
    }
    public ExoBolt aim(Entity e) { target = e == null ? -1 : e.getId(); return this; }
    public ExoBolt slot(int i) { slot = i; return this; } public int slot() { return slot; }
    /** Zangao do Jervis: so vai atras de um alvo, nao fica esperando outro. */
    public ExoBolt brief() { brief = true; return this; }
    /** Alvo apontado pelo dono, que vale mais que qualquer outro. */
    public void order(Entity e) { aim(e); chase = 0; }
    public int target() { return target; }
    public boolean circling() { return entityData.get(RING) > 0; }
    /** Zangoes lancados por este jogador que ainda voam. */
    public static List<ExoBolt> swarm(Player p) { return p.level().getEntitiesOfClass(ExoBolt.class, p.getBoundingBox().inflate(96), b -> b.kind() == DRONE && !b.brief && b.getOwner() == p); }
    public int kind() { return entityData.get(KIND); }
    public int color() { return entityData.get(COLOR); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(KIND, 0); b.define(COLOR, 0x54E8FF); b.define(RING, 0); }

    /** Ameacas a vista do dono, da mais perto para a mais longe. O que esta atras de paredes nao conta: o zangao so bateria nelas. */
    public static List<LivingEntity> threats(Player p, double r) {
        List<LivingEntity> l = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e instanceof Enemy && e.isAlive() && e != p && p.hasLineOfSight(e)));
        l.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p))); return l;
    }
    private Entity prey() {
        Entity t = target >= 0 ? level().getEntity(target) : null; if (t != null && t.isAlive()) return t; if (target >= 0) { target = -1; chase = 0; }
        if (!brief && (tickCount + slot) % 5 == 0 && getOwner() instanceof Player p && p.level() == level()) { List<LivingEntity> l = threats(p, 32); if (!l.isEmpty()) { aim(t = l.get(slot % l.size())); return t; } } return null;
    }
    /** Um passo da roda acima da cabeca do dono. Roda igual nos dois lados, para o movimento sair liso. */
    private boolean circle(int n) {
        if (!(getOwner() instanceof Player p) || !p.isAlive() || p.level() != level() || Suit.core(p) == null) return false;
        double a = level().getGameTime() * .12 + n * Math.PI * 2 / SWARM; Vec3 eye = p.getEyePosition(), want = p.position().add(Math.cos(a) * 1.9, p.getBbHeight() + .85 + .16 * Math.sin(level().getGameTime() * .09 + n), Math.sin(a) * 1.9);
        HitResult h = level().clip(new ClipContext(eye, want, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); if (h.getType() != HitResult.Type.MISS) want = dev.exoarmors.compat.Ships.hit(level(), h).lerp(eye, .15); // em lugar apertado, a roda encolhe
        Vec3 d = want.subtract(position()); double far = d.length(), max = far > 24 ? 6 : 1.3 + p.position().distanceTo(new Vec3(p.xOld, p.yOld, p.zOld)); if (far > max) d = d.scale(max / far);
        setDeltaMovement(d); setPos(position().add(d)); ProjectileUtil.rotateTowardsMovement(this, .5f); return true;
    }
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int n) { if (!circling()) super.lerpTo(x, y, z, yaw, pitch, n); }
    @Override public void lerpMotion(double x, double y, double z) { if (!circling()) super.lerpMotion(x, y, z); }

    @Override public void tick() {
        super.tick();
        int kind = kind();
        Vec3 v = getDeltaMovement();
        if (!level().isClientSide) {
            if (kind != DRONE && tickCount > 70 || chase > 200) { burst(); return; }
            if (kind != ION && tickCount > (kind == DRONE ? 12 : 2)) {
                Entity t = kind == DRONE ? prey() : target >= 0 ? level().getEntity(target) : null;
                if (kind == DRONE) {
                    if (t == null) { // sem alvo: circula ate aparecer um ou o tempo acabar
                        if (brief || ++waited > ExoConfig.get(ExoConfig.DRONE_ORBIT) * 20) { burst(); return; } if (!circling()) entityData.set(RING, slot + 1); if (!circle(slot)) burst(); return;
                    }
                    if (circling()) entityData.set(RING, 0); chase++;
                }
                if (t != null && t.isAlive()) {
                    Vec3 want = t.getBoundingBox().getCenter().subtract(position()).normalize();
                    double sp = kind == DRONE ? Math.min(1.5, .5 + chase * .03) : v.length();
                    v = v.normalize().lerp(want, kind == DRONE ? .28 : .1).normalize().scale(sp);
                }
                setDeltaMovement(v); hasImpulse = true;
            }
        }
        else if (circling()) { circle(entityData.get(RING) - 1); return; }
        HitResult h = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (h.getType() != HitResult.Type.MISS && !net.neoforged.neoforge.event.EventHooks.onProjectileImpact(this, h)) hitTargetOrDeflectSelf(h);
        setPos(position().add(getDeltaMovement()));
        ProjectileUtil.rotateTowardsMovement(this, .5f);
    }
    @Override protected void onHitEntity(EntityHitResult h) {
        if (!level().isClientSide) {
            h.getEntity().invulnerableTime = 0;
            h.getEntity().hurt(damageSources().thrown(this, getOwner()), damage);
        }
    }
    @Override protected void onHit(HitResult h) { super.onHit(h); if (!level().isClientSide) burst(); }
    private void burst() {
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 14, .15, .15, .15, .25);
            l.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, .8f, 1.5f);
        }
        discard();
    }
    @Override protected boolean canHitEntity(Entity e) { return super.canHitEntity(e) && e != getOwner() && (kind() != DRONE || target < 0 || e.getId() == target) && !(e instanceof ExoBolt) && !(e instanceof SuitPieceEntity); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
}

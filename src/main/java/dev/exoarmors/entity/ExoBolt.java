package dev.exoarmors.entity;

import dev.exoarmors.Reg;
import java.util.Comparator;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Disparo de energia: pulso ionico (MK2), plasma teleguiado (MK3) ou zangao (MK3). */
public class ExoBolt extends Projectile {
    public static final int ION = 0, PLASMA = 1, DRONE = 2;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ExoBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(ExoBolt.class, EntityDataSerializers.INT);
    private float damage;
    private int target = -1;

    public ExoBolt(EntityType<? extends ExoBolt> t, Level l) { super(t, l); noPhysics = true; }
    public ExoBolt(LivingEntity owner, int kind, float damage, Vec3 pos, Vec3 vel) {
        this(Reg.BOLT.get(), owner.level());
        setOwner(owner); entityData.set(KIND, kind); entityData.set(COLOR, dev.exoarmors.data.Paint.light(owner)); this.damage = damage;
        moveTo(pos.x, pos.y, pos.z); setDeltaMovement(vel); ProjectileUtil.rotateTowardsMovement(this, 1);
    }
    public ExoBolt aim(Entity e) { target = e == null ? -1 : e.getId(); return this; }
    public int kind() { return entityData.get(KIND); }
    public int color() { return entityData.get(COLOR); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(KIND, 0); b.define(COLOR, 0x54E8FF); }

    public static LivingEntity nearestThreat(Level l, Entity from, Entity owner, double r) {
        return l.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(r), e -> e instanceof Enemy && e.isAlive() && e != owner).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(from))).orElse(null);
    }

    @Override public void tick() {
        super.tick();
        int kind = kind();
        Vec3 v = getDeltaMovement();
        if (!level().isClientSide) {
            if (tickCount > (kind == DRONE ? 200 : 70)) { burst(); return; }
            if (kind != ION && tickCount > (kind == DRONE ? 12 : 2)) {
                Entity t = target >= 0 ? level().getEntity(target) : null;
                if (kind == DRONE && (t == null || !t.isAlive())) { t = nearestThreat(level(), this, getOwner(), 32); aim(t); }
                if (t != null && t.isAlive()) {
                    Vec3 want = t.getBoundingBox().getCenter().subtract(position()).normalize();
                    double sp = kind == DRONE ? Math.min(1.5, .5 + tickCount * .02) : v.length();
                    v = v.normalize().lerp(want, kind == DRONE ? .28 : .1).normalize().scale(sp);
                } else if (kind == DRONE) v = v.scale(.92).add(0, .01, 0);
                setDeltaMovement(v); hasImpulse = true;
            }
        }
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
    @Override protected boolean canHitEntity(Entity e) { return super.canHitEntity(e) && e != getOwner() && !(e instanceof ExoBolt) && !(e instanceof SuitPieceEntity); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
}

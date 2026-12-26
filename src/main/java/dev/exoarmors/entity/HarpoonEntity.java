package dev.exoarmors.entity;

import dev.exoarmors.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Arpao da DeepSea. Traz ate o dono o que for pequeno; o que for grande puxa o dono. Um por jogador, sempre preso ao cabo. */
public class HarpoonEntity extends Projectile {
    private static final EntityDataAccessor<Integer> PREY = SynchedEntityData.defineId(HarpoonEntity.class, EntityDataSerializers.INT); private static final EntityDataAccessor<Boolean> BACK = SynchedEntityData.defineId(HarpoonEntity.class, EntityDataSerializers.BOOLEAN);
    private float damage; private int held;
    public HarpoonEntity(EntityType<? extends HarpoonEntity> t, Level l) { super(t, l); noPhysics = true; }
    public HarpoonEntity(LivingEntity owner, float damage, Vec3 at, Vec3 v) { this(Reg.HARPOON.get(), owner.level()); setOwner(owner); this.damage = damage; moveTo(at.x, at.y, at.z); setDeltaMovement(v); ProjectileUtil.rotateTowardsMovement(this, 1); }
    private static final Crew<HarpoonEntity> ALL = new Crew<>();
    @Override public void onAddedToLevel() { super.onAddedToLevel(); ALL.add(this); } @Override public void onRemovedFromLevel() { super.onRemovedFromLevel(); ALL.drop(this); }
    public static HarpoonEntity of(Player p) { for (HarpoonEntity h : ALL.all(p.level(), h -> h.getOwner() == p)) return h; return null; }
    public int age() { return tickCount; } public Entity prey() { int i = entityData.get(PREY); return i <= 0 ? null : level().getEntity(i - 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(PREY, 0); b.define(BACK, false); }
    /** Solta a presa e recolhe o cabo. */
    public void release() { entityData.set(PREY, 0); entityData.set(BACK, true); }
    /** Cabe no cabo: ate o porte de um jogador e sem ser um chefe. */
    public static boolean light(LivingEntity e) { return e.getBbWidth() <= 1.05f && e.getBbHeight() <= 2.1f && e.getMaxHealth() <= 40; }

    @Override public void tick() {
        super.tick(); Entity o = getOwner(); if (level().isClientSide) { if (prey() instanceof Entity e) setPos(e.getBoundingBox().getCenter()); else setPos(position().add(getDeltaMovement())); if (getDeltaMovement().lengthSqr() > .01) ProjectileUtil.rotateTowardsMovement(this, .6f); if (isInWater()) level().addParticle(ParticleTypes.BUBBLE, getX(), getY(), getZ(), 0, .02, 0); return; }
        if (!(o instanceof ServerPlayer p) || !p.isAlive() || p.level() != level() || !Deep.worn(p) || tickCount > 400) { discard(); return; } Vec3 hand = p.getEyePosition().add(0, -.4, 0); double far = position().distanceTo(hand);
        if (prey() instanceof LivingEntity e) { hold(p, e); return; } if (entityData.get(PREY) > 0) release();
        if (entityData.get(BACK)) { if (far < 2) { discard(); return; } setDeltaMovement(hand.subtract(position()).normalize().scale(Math.min(far, 2.6))); setPos(position().add(getDeltaMovement())); hasImpulse = true; return; }
        if (far > ExoConfig.get(ExoConfig.HARPOON_RANGE) * (isInWater() ? 1 : .6)) { release(); return; }
        HitResult h = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity); if (h.getType() != HitResult.Type.MISS && !net.neoforged.neoforge.event.EventHooks.onProjectileImpact(this, h)) hitTargetOrDeflectSelf(h);
        if (isRemoved() || entityData.get(BACK) || entityData.get(PREY) > 0) return; Vec3 v = getDeltaMovement(); setPos(position().add(v)); setDeltaMovement(isInWater() ? v : v.scale(.98).add(0, -.025, 0)); ProjectileUtil.rotateTowardsMovement(this, .6f);
    }
    private void hold(ServerPlayer p, LivingEntity e) {
        setPos(e.getBoundingBox().getCenter()); Vec3 way = p.position().subtract(e.position()); double d = way.length(), stop = 1.6 + e.getBbWidth() / 2; if (!e.isAlive() || ++held > 80 || d < stop || d > 72) { release(); return; }
        if (light(e)) { Vec3 v = way.normalize().scale(Math.min(.9, .25 + held * .04)); e.setDeltaMovement(v.x, v.y + (e.isInWater() ? 0 : .08), v.z); e.hurtMarked = true; e.resetFallDistance(); }
        else { Vec3 v = way.normalize().scale(-Math.min(1.1, .3 + held * .05)); p.setDeltaMovement(v.x, v.y + .05, v.z); p.hurtMarked = true; p.resetFallDistance(); }
    }
    @Override protected void onHitEntity(EntityHitResult h) {
        Entity e = h.getEntity(); e.invulnerableTime = 0; e.hurt(damageSources().thrown(this, getOwner()), damage); level().playSound(null, getX(), getY(), getZ(), Reg.HARPOON_HIT.get(), SoundSource.PLAYERS, 1, .9f);
        if (e instanceof LivingEntity l && l.isAlive()) { held = 0; entityData.set(PREY, e.getId() + 1); setDeltaMovement(Vec3.ZERO); } else release();
    }
    @Override protected void onHitBlock(BlockHitResult h) { super.onHitBlock(h); level().playSound(null, getX(), getY(), getZ(), Reg.HARPOON_HIT.get(), SoundSource.PLAYERS, .7f, 1.35f); if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.CRIT, h.getLocation().x, h.getLocation().y, h.getLocation().z, 6, .1, .1, .1, .1); release(); }
    @Override protected boolean canHitEntity(Entity e) { return super.canHitEntity(e) && e != getOwner() && !(e instanceof Projectile) && !(e instanceof Player q && getOwner() instanceof Player p && !p.canHarmPlayer(q)); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
}

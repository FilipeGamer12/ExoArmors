package dev.exoarmors.entity;

import dev.exoarmors.*;
import dev.exoarmors.block.DockBlockEntity;
import dev.exoarmors.item.ExoArmorItem;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Peca de armadura voando: ate o dono (chamada) ou de volta para a doca. Nunca perde o item. */
public class SuitPieceEntity extends Entity {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(SuitPieceEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Verdadeiro: a armadura inteira voando como uma nuvem de nanobos (MK4). */
    private static final EntityDataAccessor<Boolean> SWARM = SynchedEntityData.defineId(SuitPieceEntity.class, EntityDataSerializers.BOOLEAN);
    private final java.util.List<ItemStack> load = new java.util.ArrayList<>(); private boolean rush;
    public SuitPieceEntity carry(java.util.List<ItemStack> all) { load.clear(); all.forEach(s -> load.add(s.copy())); entityData.set(SWARM, true); return this; }
    /** Emergencia: sem espera e no dobro da velocidade. */
    public SuitPieceEntity rush() { rush = true; delay = 0; return this; }
    public boolean swarm() { return entityData.get(SWARM); }
    private java.util.List<ItemStack> all() { return load.isEmpty() ? java.util.List.of(item()) : java.util.List.copyOf(load); }
    private UUID owner;
    private BlockPos home;   // != null: voltando para a doca
    private int delay, age, bay = -1; private Vec3 away;
    /** So a imagem da peca, que parte nesta direcao e some ao longe: a de verdade ja esta guardada. */
    public SuitPieceEntity leaving(Vec3 dir) { away = dir.normalize(); return this; }
    /** Trecho a percorrer antes do destino: a peca segue o corredor em vez de atravessar a pedra. */
    private final java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>(); private boolean fade;
    public SuitPieceEntity follow(java.util.List<Vec3> way) { trail.addAll(way); return this; }
    /** So a imagem, que some no fim do trecho: a peca de verdade ja esta guardada. */
    public SuitPieceEntity fade() { fade = true; return this; }
    /** Um passo pelo trecho; falso quando ele acabou. */
    private boolean travel() {
        while (!trail.isEmpty() && position().distanceToSqr(trail.peek()) < .8) trail.poll(); if (trail.isEmpty()) return false; if (age <= delay) { setDeltaMovement(Vec3.ZERO); return true; }
        double sp = Math.min(rush ? 1.6 : .85, .25 + (age - delay) * .05); Vec3 at = position(); while (sp > 0 && !trail.isEmpty()) { Vec3 to = trail.peek().subtract(at); double d = to.length(); if (d <= sp) { at = trail.poll(); sp -= d; } else { at = at.add(to.scale(sp / d)); sp = 0; } } // anda sobre o trecho, sem cortar esquinas
        setDeltaMovement(at.subtract(position())); setPos(at); hasImpulse = true; return true;
    }
    @Override public boolean shouldBeSaved() { return away == null && !fade && super.shouldBeSaved(); }

    public SuitPieceEntity(EntityType<?> t, Level l) { super(t, l); noPhysics = true; setNoGravity(true); }
    public SuitPieceEntity(Level l, ItemStack s, UUID owner, BlockPos home, Vec3 at, int delay) {
        this(Reg.PIECE.get(), l);
        entityData.set(ITEM, s.copy()); this.owner = owner; this.home = home; this.delay = delay;
        moveTo(at.x, at.y, at.z); setDeltaMovement(0, .12, 0);
    }
    /** Vaga da doca reservada para esta peca. */
    public SuitPieceEntity bay(int b) { bay = b; return this; }
    public ItemStack item() { return entityData.get(ITEM); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(ITEM, ItemStack.EMPTY); b.define(SWARM, false); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        age++;
        ServerLevel l = (ServerLevel) level();
        if (fade) { if (!travel() || age > 400) discard(); return; }
        if (away != null) {
            if (age > delay + 55) { discard(); return; }
            setDeltaMovement(age <= delay ? getDeltaMovement().scale(.94) : getDeltaMovement().lerp(away.scale(Math.min(2.8, .3 + (age - delay) * .08)), .2));
            setPos(position().add(getDeltaMovement())); hasImpulse = true; return;
        }
        ServerPlayer p = owner == null ? null : l.getServer().getPlayerList().getPlayer(owner);
        Vec3 goal;
        if (home != null && dev.exoarmors.compat.Ships.away(l, home)) { home = null; trail.clear(); }
        if (home != null) { if (age % 20 == 0) home = dev.exoarmors.block.Moved.now(l.getServer(), GlobalPos.of(l.dimension(), home)).pos(); goal = dev.exoarmors.compat.Ships.real(l, home.getCenter().add(0, 1, 0)); }
        else if (p != null && p.isAlive() && p.level() == l) goal = p.position().add(0, height(), 0);
        else { all().forEach(this::drop); discard(); return; }

        if (travel()) { if (age > 600) trail.clear(); return; }
        Vec3 to = goal.subtract(position());
        double d = to.length();
        if (age > delay && (d < 1.1 || age > 700)) { land(l, p); return; }
        if (age <= delay) setDeltaMovement(getDeltaMovement().scale(.94));
        else {
            double sp = Math.min(2.6, .25 + (age - delay) * .07) * Math.min(1, .35 + d / 6) * (rush ? 2 : 1);
            Vec3 want = to.normalize().scale(sp);
            Vec3 v = getDeltaMovement().lerp(want, d < 4 ? .55 : .2); setDeltaMovement(v); double k = v.lengthSqr() < 1e-6 ? 0 : net.minecraft.util.Mth.clamp(to.dot(v) / v.lengthSqr(), 0, 1); if (to.subtract(v.scale(k)).length() < 1.1) { land(l, p); return; } // passa pelo destino dentro deste passo: chegou, em vez de dar a volta
        }
        setPos(position().add(getDeltaMovement())); hasImpulse = true;
    }
    private void land(ServerLevel l, ServerPlayer p) { if (home != null) store(l); else equip(p); }
    private double height() {
        if (swarm()) return 1; EquipmentSlot s = slot(item());
        return s == EquipmentSlot.HEAD ? 1.6 : s == EquipmentSlot.CHEST ? 1.1 : s == EquipmentSlot.LEGS ? .6 : .15;
    }
    private static EquipmentSlot slot(ItemStack s) { return s.getItem() instanceof ExoArmorItem a ? a.getEquipmentSlot() : EquipmentSlot.CHEST; }

    private void equip(ServerPlayer p) {
        for (ItemStack mine : all()) {
            ItemStack old = p.getItemBySlot(slot(mine));
            if (dev.exoarmors.SuitServer.blocks(old)) { p.getInventory().placeItemBackInInventory(mine.copy()); continue; } // vestiu outra enquanto ela vinha
            p.setItemSlot(slot(mine), mine.copy()); if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old.copy());
        }
        if (swarm()) { p.serverLevel().playSound(null, p.blockPosition(), Reg.NANO.get(), SoundSource.PLAYERS, 1, 1); discard(); return; }
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + height(), p.getZ(), 16, .3, .15, .3, .2);
        l.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1, .9f + slot(item()).getIndex() * .12f);
        discard();
    }
    private void store(ServerLevel l) {
        java.util.List<ItemStack> left = new java.util.ArrayList<>(all()); if (l.getBlockEntity(home) instanceof DockBlockEntity d) left.removeIf(s -> d.store(s.copy(), bay));
        if (left.size() < all().size()) l.playSound(null, home, swarm() ? Reg.NANO.get() : SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, .8f, 1.3f);
        left.forEach(this::drop); discard();
    }
    private void drop(ItemStack s) {
        ItemEntity i = new ItemEntity(level(), getX(), getY(), getZ(), s.copy());
        i.setGlowingTag(true); i.setUnlimitedLifetime();
        level().addFreshEntity(i);
    }
    @Override public boolean hurt(DamageSource s, float a) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {
        t.put("Item", item().saveOptional(registryAccess())); if (swarm()) { var l = new net.minecraft.nbt.ListTag(); load.forEach(s -> l.add(s.saveOptional(registryAccess()))); t.put("Load", l); }
        if (owner != null) t.putUUID("Owner", owner);
        if (home != null) { t.putLong("Home", home.asLong()); t.putInt("Bay", bay); }
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        entityData.set(ITEM, ItemStack.parseOptional(registryAccess(), t.getCompound("Item")));
        if (t.contains("Load")) { load.clear(); for (var q : t.getList("Load", 10)) load.add(ItemStack.parseOptional(registryAccess(), (CompoundTag) q)); entityData.set(SWARM, true); }
        if (t.hasUUID("Owner")) owner = t.getUUID("Owner");
        if (t.contains("Home")) { home = BlockPos.of(t.getLong("Home")); bay = t.getInt("Bay"); }
    }
}

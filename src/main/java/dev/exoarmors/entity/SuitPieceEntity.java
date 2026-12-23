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
    private UUID owner;
    private BlockPos home;   // != null: voltando para a doca
    private int delay, age, bay = -1; private Vec3 away;
    /** So a imagem da peca, que parte nesta direcao e some ao longe: a de verdade ja esta guardada. */
    public SuitPieceEntity leaving(Vec3 dir) { away = dir.normalize(); return this; }
    @Override public boolean shouldBeSaved() { return away == null && super.shouldBeSaved(); }

    public SuitPieceEntity(EntityType<?> t, Level l) { super(t, l); noPhysics = true; setNoGravity(true); }
    public SuitPieceEntity(Level l, ItemStack s, UUID owner, BlockPos home, Vec3 at, int delay) {
        this(Reg.PIECE.get(), l);
        entityData.set(ITEM, s.copy()); this.owner = owner; this.home = home; this.delay = delay;
        moveTo(at.x, at.y, at.z); setDeltaMovement(0, .12, 0);
    }
    /** Vaga da doca reservada para esta peca. */
    public SuitPieceEntity bay(int b) { bay = b; return this; }
    public ItemStack item() { return entityData.get(ITEM); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(ITEM, ItemStack.EMPTY); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        age++;
        ServerLevel l = (ServerLevel) level();
        if (away != null) {
            if (age > delay + 55) { discard(); return; }
            setDeltaMovement(age <= delay ? getDeltaMovement().scale(.94) : getDeltaMovement().lerp(away.scale(Math.min(2.8, .3 + (age - delay) * .08)), .2));
            setPos(position().add(getDeltaMovement())); hasImpulse = true; return;
        }
        ServerPlayer p = owner == null ? null : l.getServer().getPlayerList().getPlayer(owner);
        Vec3 goal;
        if (home != null) goal = home.getCenter().add(0, 1, 0);
        else if (p != null && p.isAlive() && p.level() == l) goal = p.position().add(0, height(), 0);
        else { drop(); return; }

        Vec3 to = goal.subtract(position());
        double d = to.length();
        if (age > delay && (d < 1.1 || age > 300)) { if (home != null) store(l); else equip(p); return; }
        if (age <= delay) setDeltaMovement(getDeltaMovement().scale(.94));
        else {
            double sp = Math.min(2.6, .25 + (age - delay) * .07) * Math.min(1, .35 + d / 6);
            Vec3 want = to.normalize().scale(sp);
            setDeltaMovement(getDeltaMovement().lerp(want, d < 4 ? .55 : .2));
        }
        setPos(position().add(getDeltaMovement())); hasImpulse = true;
    }
    private double height() {
        EquipmentSlot s = slot();
        return s == EquipmentSlot.HEAD ? 1.6 : s == EquipmentSlot.CHEST ? 1.1 : s == EquipmentSlot.LEGS ? .6 : .15;
    }
    private EquipmentSlot slot() { return item().getItem() instanceof ExoArmorItem a ? a.getEquipmentSlot() : EquipmentSlot.CHEST; }

    private void equip(ServerPlayer p) {
        ItemStack old = p.getItemBySlot(slot());
        if (dev.exoarmors.SuitServer.blocks(old)) { p.getInventory().placeItemBackInInventory(item().copy()); discard(); return; } // vestiu outra enquanto ela vinha
        p.setItemSlot(slot(), item().copy());
        if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old.copy());
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + height(), p.getZ(), 16, .3, .15, .3, .2);
        l.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1, .9f + slot().getIndex() * .12f);
        discard();
    }
    private void store(ServerLevel l) {
        if (l.getBlockEntity(home) instanceof DockBlockEntity d && d.store(item().copy(), bay)) {
            l.playSound(null, home, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, .8f, 1.3f); discard();
        } else drop();
    }
    private void drop() {
        ItemEntity i = new ItemEntity(level(), getX(), getY(), getZ(), item().copy());
        i.setGlowingTag(true); i.setUnlimitedLifetime();
        level().addFreshEntity(i); discard();
    }
    @Override public boolean hurt(DamageSource s, float a) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {
        t.put("Item", item().saveOptional(registryAccess()));
        if (owner != null) t.putUUID("Owner", owner);
        if (home != null) { t.putLong("Home", home.asLong()); t.putInt("Bay", bay); }
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        entityData.set(ITEM, ItemStack.parseOptional(registryAccess(), t.getCompound("Item")));
        if (t.hasUUID("Owner")) owner = t.getUUID("Owner");
        if (t.contains("Home")) { home = BlockPos.of(t.getLong("Home")); bay = t.getInt("Bay"); }
    }
}

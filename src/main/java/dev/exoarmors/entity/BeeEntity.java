package dev.exoarmors.entity;

import dev.exoarmors.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Uma das quatro abelhas da Operaria: leva um bloco por vez, e volta para a colmeia quando a obra acaba. */
public class BeeEntity extends Entity {
    private static final EntityDataAccessor<BlockState> LOAD = SynchedEntityData.defineId(BeeEntity.class, EntityDataSerializers.BLOCK_STATE); private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(BeeEntity.class, EntityDataSerializers.INT), COLOR = SynchedEntityData.defineId(BeeEntity.class, EntityDataSerializers.INT), COLOR2 = SynchedEntityData.defineId(BeeEntity.class, EntityDataSerializers.INT), LIGHT = SynchedEntityData.defineId(BeeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(BeeEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private Hive.Cell cell; private int rest, stuck; private boolean home; private Vec3 goal = Vec3.ZERO; private int steps;
    public BeeEntity(EntityType<?> t, Level l) { super(t, l); noPhysics = true; }
    public BeeEntity(ServerPlayer p, int slot) { this(Reg.BEE.get(), p.level()); entityData.set(SLOT, slot); entityData.set(OWNER, Optional.of(p.getUUID())); var c = dev.exoarmors.data.Paint.of(p.getItemBySlot(EquipmentSlot.CHEST)); entityData.set(COLOR, c.primary()); entityData.set(COLOR2, c.secondary()); entityData.set(LIGHT, c.light()); Vec3 v = berth(p, slot); moveTo(v.x, v.y, v.z, p.getYRot(), 0); rest = slot * 3; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(LOAD, Blocks.AIR.defaultBlockState()); b.define(SLOT, 0); b.define(COLOR, 0xE2AA34); b.define(COLOR2, 0x3A3C46); b.define(LIGHT, 0xFFC448); b.define(OWNER, Optional.empty()); }
    public BlockState load() { return entityData.get(LOAD); } public int slot() { return entityData.get(SLOT); } public dev.exoarmors.data.Paint paint() { return new dev.exoarmors.data.Paint(entityData.get(COLOR), entityData.get(COLOR2), entityData.get(LIGHT)); }
    public Player owner() { UUID u = entityData.get(OWNER).orElse(null); return u == null ? null : level().getPlayerByUUID(u); }
    public boolean working() { return !home; }
    private static final Crew<BeeEntity> ALL = new Crew<>();
    @Override public void onAddedToLevel() { super.onAddedToLevel(); ALL.add(this); } @Override public void onRemovedFromLevel() { super.onRemovedFromLevel(); ALL.drop(this); }
    public static List<BeeEntity> of(Player p) { return ALL.all(p.level(), b -> p.getUUID().equals(b.entityData.get(OWNER).orElse(null))); }
    /** Lugar de cada uma na colmeia, nas costas do jogador. */
    private static Vec3 berth(Player p, int i) { Vec3 back = Vec3.directionFromRotation(0, p.yBodyRot + 180), side = Vec3.directionFromRotation(0, p.yBodyRot + 90); return p.position().add(back.scale(.42)).add(side.scale(i % 2 == 0 ? .13 : -.13)).add(0, i < 2 ? 1.3 : 1, 0); }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int n) { goal = new Vec3(x, y, z); steps = 3; setYRot(yaw); }
    @Override public void tick() {
        super.tick(); if (level().isClientSide) { if (tickCount == 1 && hum != null) hum.accept(this); if (steps > 0) setPos(position().lerp(goal, 1d / steps--)); return; }
        if (!(owner() instanceof ServerPlayer p) || !p.isAlive() || !Hive.worn(p) || distanceToSqr(p) > 160 * 160) { discard(); return; } if (rest > 0) { rest--; return; }
        if (!home && cell == null) { cell = Hive.next(p); stuck = 0; if (cell == null) { if (Hive.busy(p) && ++idle < 12) return; home = true; } else idle = 0; entityData.set(LOAD, cell == null ? Blocks.AIR.defaultBlockState() : cell.state()); }
        Vec3 to = home ? berth(p, slot()) : dev.exoarmors.compat.Ships.real(level(), cell.pos()).add(0, .55, 0); double d = position().distanceTo(to);
        if (home && d < .9) { discard(); return; }
        if (!home && (d < .75 || ++stuck > 100)) { rest = Hive.place(p, cell); cell = null; entityData.set(LOAD, Blocks.AIR.defaultBlockState()); return; }
        double sp = Math.min(home ? 1.5 : 1.15, .28 + d * .3); Vec3 v = to.subtract(position()).normalize().scale(Math.min(sp, d)); setDeltaMovement(getDeltaMovement().lerp(v, .7)); setPos(position().add(getDeltaMovement())); if (v.horizontalDistanceSqr() > 1e-3) setYRot((float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90);
    }
    private int idle;
    /** O cliente liga aqui o motor de cada abelha. */
    public static java.util.function.Consumer<BeeEntity> hum;
    @Override public boolean isPickable() { return false; } @Override public boolean shouldBeSaved() { return false; } @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {} @Override protected void readAdditionalSaveData(CompoundTag t) {}
}

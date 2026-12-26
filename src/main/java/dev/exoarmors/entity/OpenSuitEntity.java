package dev.exoarmors.entity;

import dev.exoarmors.compat.Ships;
import net.minecraft.core.BlockPos;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;

/** A MK1 parada no mundo, aberta: qualquer um entra nela com um clique, e ela quebra a socos como um barco. */
public class OpenSuitEntity extends Entity {
    private static final EntityDataAccessor<Integer> PIECES = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.INT), MODE = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.INT), SHAKE = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BEGUN = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Optional<UUID>> WEARER = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    /** Presa ao conves de um navio: um bloco dele, a distancia ate esse bloco e para onde ela olha, tudo nas coordenadas do navio. Vazio em terra. */
    private static final EntityDataAccessor<Optional<BlockPos>> DECK = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<org.joml.Vector3f> SPOT = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(OpenSuitEntity.class, EntityDataSerializers.FLOAT);
    public static final int OPEN = 0, OPENING = 1, CLOSING = 2, OPEN_END = 26, CLOSE_END = 28;
    private final ItemStack[] items = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY}; private float damage;
    public OpenSuitEntity(EntityType<?> t, Level l) { super(t, l); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(PIECES, 0); b.define(MODE, OPEN); b.define(SHAKE, 0); b.define(BEGUN, 0L); b.define(WEARER, Optional.empty()); b.define(DECK, Optional.empty()); b.define(SPOT, new org.joml.Vector3f()); b.define(HEADING, 0f); }
    public boolean has(int i) { return (entityData.get(PIECES) & 1 << i) != 0; }
    /** Qual armadura esta aberta aqui. */
    public boolean mole() { return has(4); }
    public int mode() { return entityData.get(MODE); }
    public UUID wearer() { return entityData.get(WEARER).orElse(null); }
    public float shake(float pt) { return Math.max(0, entityData.get(SHAKE) - pt); }
    /** 0 fechada, 1 aberta. */
    public float open(float pt) { float t = level().getGameTime() - entityData.get(BEGUN) + pt; return switch (mode()) { case OPENING -> ease((t - 3) / 20); case CLOSING -> 1 - ease((t - 3) / 20); default -> 1; }; }
    private static float ease(float v) { v = Mth.clamp(v, 0, 1); return v * v * (3 - 2 * v); }
    private void mode(int m, ServerPlayer p) { entityData.set(MODE, m); entityData.set(BEGUN, level().getGameTime()); entityData.set(WEARER, Optional.ofNullable(p == null ? null : p.getUUID())); }
    private void sound(SoundEvent s, float v, float p) { level().playSound(null, getX(), getY() + 1, getZ(), s, SoundSource.PLAYERS, v, p); }
    private static void tell(ServerPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + k).withColor(0xFF6B5A), true); }

    public static boolean worn(ServerPlayer p) { for (EquipmentSlot s : Suit.SLOTS) if (SuitType.like(Suit.at(p, s), SuitType.MK1)) return true; return false; }
    /** Tecla de chamar com a MK1: ela abre onde esta e o jogador sai pela frente. Falso se ele nao veste uma. */
    public static boolean leave(ServerPlayer p) {
        if (!worn(p)) return false;
        if (p.level().getBlockEntity(Ships.block(p)) instanceof RackBlockEntity r && r.over(p)) { r.use(p); return true; } // em cima da Doca MK1, guarda nela
        if (!p.onGround() || p.isPassenger()) { tell(p, "mk1_ground"); return true; }
        OpenSuitEntity e = new OpenSuitEntity(Reg.OPEN_SUIT.get(), p.level()); e.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0); int n = 0;
        for (int i = 0; i < 4; i++) if (SuitType.like(Suit.at(p, Suit.SLOTS[i]), SuitType.MK1)) { e.items[i] = p.getItemBySlot(Suit.SLOTS[i]).copy(); p.setItemSlot(Suit.SLOTS[i], ItemStack.EMPTY); n |= 1 << i | mole(e.items[i]); }
        e.entityData.set(PIECES, n); SuitServer.ground(p); e.mode(OPENING, p); e.hold(p); p.level().addFreshEntity(e); SuitSteps.hinge(p.level(), e.getX(), e.getY() + 1, e.getZ(), false); return true;
    }
    @Override public InteractionResult interact(Player pl, InteractionHand h) {
        if (!(pl instanceof ServerPlayer p)) return InteractionResult.SUCCESS; if (mode() != OPEN || !p.isAlive() || Suit.state(p).has(SuitState.DOCKED)) return InteractionResult.PASS;
        if (Suit.wearing(p)) { tell(p, "already_worn"); return InteractionResult.CONSUME; } if (Suit.type(items[1].isEmpty() ? Arrays.stream(items).filter(i -> !i.isEmpty()).findFirst().orElse(ItemStack.EMPTY) : items[1]) instanceof SuitType k && !k.enabled()) { tell(p, "suit_disabled"); return InteractionResult.CONSUME; }
        p.stopRiding(); mode(CLOSING, p); hold(p, true); SuitSteps.hinge(level(), getX(), getY() + 1, getZ(), false); return InteractionResult.CONSUME;
    }
    private void hold(ServerPlayer p) { hold(p, false); }
    private void hold(ServerPlayer p, boolean force) { SuitState s = Suit.state(p); s.dockTicks = 3; p.resetFallDistance(); p.setDeltaMovement(Vec3.ZERO); if (s.set(SuitState.DOCKED | SuitState.RACK, true)) Net.syncState(p); if (p.position().distanceToSqr(position()) > (force ? .01 : Ships.slack(p, .01))) SuitServer.place(p, position()); }
    private void free(ServerPlayer p) { if (p != null && Suit.state(p).set(SuitState.DOCKED | SuitState.RACK, false)) Net.syncState(p); }

    // No cliente ela so vai aonde o servidor manda. Simular dos dois lados a fazia tremer em cima de um navio, que so carrega sozinho os seres vivos e os itens soltos.
    private Vec3 goal = Vec3.ZERO; private int steps;
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int n) { if (entityData.get(DECK).isPresent()) return; goal = new Vec3(x, y, z); steps = n; setYRot(yaw); }
    /** Servidor: anota em que ponto do conves ela esta. */
    private void board() {
        BlockPos on = Ships.block(this), home = entityData.get(DECK).orElse(null); if (!Ships.aboard(level(), on)) { if (home != null) entityData.set(DECK, Optional.empty()); return; }
        if (home == null || home.distManhattan(on) > 16) { entityData.set(DECK, Optional.of(home = on.immutable())); entityData.set(HEADING, Ships.heading(level(), home, getYRot())); }
        Vec3 v = Ships.inside(level(), home, position()).subtract(Vec3.atLowerCornerOf(home)); var f = new org.joml.Vector3f((float) v.x, (float) v.y, (float) v.z); if (f.distanceSquared(entityData.get(SPOT)) > 1e-6f) entityData.set(SPOT, f); face(home);
    }
    /** Cliente: fica nesse ponto, ou desliza ate onde o servidor a pos. */
    private void ride() {
        BlockPos home = entityData.get(DECK).orElse(null); if (home == null || Ships.away(level(), home)) { if (steps > 0) setPos(position().lerp(goal, 1d / steps--)); return; }
        var f = entityData.get(SPOT); steps = 0; setPos(Ships.real(level(), Vec3.atLowerCornerOf(home).add(f.x, f.y, f.z))); face(home);
    }
    /** Para onde ela olha agora, sem esperar o proximo tick dela. */
    public float facing() { BlockPos home = entityData.get(DECK).orElse(null); return home == null || Ships.away(level(), home) ? getYRot() : Ships.yaw(level(), home, entityData.get(HEADING)); }
    /** Gira com o navio. */
    private void face(BlockPos home) { setYRot(getYRot() + Mth.wrapDegrees(Ships.yaw(level(), home, entityData.get(HEADING)) - getYRot())); }
    @Override public void tick() {
        super.tick(); if (level().isClientSide) { ride(); return; } applyGravity(); move(MoverType.SELF, getDeltaMovement()); setDeltaMovement(getDeltaMovement().multiply(.6, .98, .6)); board();
        if (damage > 0) damage = Math.max(0, damage - .1f); if (entityData.get(SHAKE) > 0) entityData.set(SHAKE, entityData.get(SHAKE) - 1); if (mode() == OPEN) return;
        ServerPlayer p = wearer() == null ? null : (ServerPlayer) level().getPlayerByUUID(wearer()); int t = (int) (level().getGameTime() - entityData.get(BEGUN));
        if (p == null || !p.isAlive() || p.isSpectator() || t < 0 || p.distanceToSqr(this) > 16) { free(p); mode(OPEN, null); return; }
        hold(p); if (t == 10) SuitSteps.hinge(level(), getX(), getY() + 1, getZ(), true);
        if (mode() == OPENING) {
            if (t < OPEN_END) return; Vec3 f = Vec3.directionFromRotation(0, getYRot()), out = null; // sai pela frente; sem espaco, pelos lados
            for (Vec3 q : new Vec3[]{f, f.yRot(1.2f), f.yRot(-1.2f), f.scale(-1)}) { Vec3 to = position().add(q.scale(1.15)); if (level().noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(to).inflate(-.02))) { out = to; break; } }
            free(p); if (out != null) SuitServer.place(p, out); mode(OPEN, null);
        } else if (t >= CLOSE_END) {
            for (int i = 0; i < 4; i++) if (!items[i].isEmpty()) { ItemStack on = p.getItemBySlot(Suit.SLOTS[i]).copy(); Suit.swap(p, Suit.SLOTS[i], items[i]); items[i] = ItemStack.EMPTY; if (!on.isEmpty()) p.getInventory().placeItemBackInInventory(on); }
            sound(SoundEvents.FIRE_EXTINGUISH, .5f, .7f); discard(); // a trava da cena cai sozinha em 3 ticks, com a armadura ja no corpo
        }
    }
    @Override public boolean hurt(DamageSource s, float a) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(s) || mode() != OPEN) return false; damage += a; entityData.set(SHAKE, 10); sound(SoundEvents.ANVIL_LAND, .25f, 1.6f); boolean god = s.getEntity() instanceof Player p && p.getAbilities().instabuild;
        if (god || damage >= 6) { for (ItemStack i : items) if (!i.isEmpty()) spawnAtLocation(i.copy()); Arrays.fill(items, ItemStack.EMPTY); sound(SoundEvents.IRON_GOLEM_DAMAGE, .8f, .7f); discard(); } return true;
    }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override protected double getDefaultGravity() { return .04; }
    @Override protected void addAdditionalSaveData(CompoundTag t) { ListTag l = new ListTag(); for (ItemStack i : items) l.add(i.saveOptional(registryAccess())); t.put("Items", l); }
    @Override protected void readAdditionalSaveData(CompoundTag t) { ListTag l = t.getList("Items", Tag.TAG_COMPOUND); int n = 0; for (int i = 0; i < Math.min(4, l.size()); i++) { items[i] = ItemStack.parseOptional(registryAccess(), l.getCompound(i)); if (!items[i].isEmpty()) n |= 1 << i | mole(items[i]); } entityData.set(PIECES, n); }
    private static int mole(ItemStack s) { return Suit.type(s) == SuitType.MK15 ? 16 : 0; }
}

package dev.exoarmors.block;

import dev.exoarmors.*;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Doca MK1: guarda, recarrega aos poucos e deixa o jogador entrar na armadura aberta. */
public class RackBlockEntity extends BlockEntity {
    /** OPENED: aberta, esperando o jogador subir na base. CLOSING: ninguem subiu e ela se fecha. */
    public static final int DRESS = 1, UNDRESS = 2, OPENED = 3, CLOSING = 4;
    /** Tick em que as pecas trocam de dono; nesse instante a armadura esta fechada e o jogador parado dentro dela. */
    public static final int OPEN_END = 22, WAIT = 400, DRESS_SWAP = 36, DRESS_END = 46, UNDRESS_SWAP = 18, UNDRESS_END = 44, CLOSE_END = 24;
    /** Distancia do centro do bloco ate onde o traje fica pendurado, e ate onde o jogador para do lado de fora. */
    public static final float HANG = 3 / 16f, OUT = 1;
    public final ExoEnergy energy = new ExoEnergy(() -> ExoConfig.get(ExoConfig.RACK_CAPACITY), true, false, this::setChanged);
    public final ItemStackHandler items = new ItemStackHandler(4) {
        @Override protected void onContentsChanged(int s) { sync(); }
        @Override public int getSlotLimit(int s) { return 1; }
        @Override public boolean isItemValid(int s, ItemStack st) { return mode == 0 && st.getItem() instanceof ExoArmorItem a && fits(a.suit) && DockBlockEntity.slot(a.getEquipmentSlot()) == s; }
        @Override public ItemStack extractItem(int s, int n, boolean sim) { return mode == 0 ? super.extractItem(s, n, sim) : ItemStack.EMPTY; }
    };
    public final Owner owner = new Owner(); public final net.neoforged.neoforge.items.IItemHandler automation = new Guarded(items, owner);
    public int mode; public long begun; public UUID wearer; public boolean linked;
    private int shownEnergy; private final ExoNet.Cache net = new ExoNet.Cache();
    public RackBlockEntity(BlockPos p, BlockState s) { super(Reg.RACK_BE.get(), p, s); }

    /** A armadura guardada: a MK1, a Toupeira, ou nula com a doca vazia. Pecas das duas nao se misturam. */
    public SuitType kind() { for (int i = 0; i < 4; i++) { SuitType t = Suit.type(items.getStackInSlot(i)); if (t != null) return t; } return null; }
    private boolean fits(SuitType t) { return SuitType.steam(t) && (kind() == null || kind() == t); }

    public Direction facing() { return getBlockState().getValue(MachineBlock.FACING); }
    /** Ponto no chao a uma certa distancia a frente do centro. */
    public Vec3 spot(float ahead) { Direction f = facing(); return Vec3.atBottomCenterOf(worldPosition).add(f.getStepX() * ahead, 2 / 16d, f.getStepZ() * ahead); }
    private static float ease(float a, float b, float t) { float v = Mth.clamp((t - a) / (b - a), 0, 1); return v * v * (3 - 2 * v); }
    /** Quanto a armadura esta aberta (0-1) no tick t. */
    public static float open(int mode, float t) {
        return switch (mode) {
            case OPENED -> ease(3, OPEN_END, t); case DRESS -> 1 - ease(9, 32, t); case CLOSING -> 1 - ease(0, 20, t);
            case UNDRESS -> ease(UNDRESS_SWAP + 4, 42, t); default -> 0;
        };
    }
    /** Em cima da base da doca. */
    public boolean over(net.minecraft.world.entity.player.Player p) { Vec3 q = here(p); return Math.abs(q.x - worldPosition.getX() - .5) < .5 && Math.abs(q.z - worldPosition.getZ() - .5) < .5 && q.y - worldPosition.getY() > -.1 && q.y - worldPosition.getY() < .7; }
    /** O jogador nas coordenadas da doca, que pode estar num navio. */
    private Vec3 here(net.minecraft.world.entity.player.Player p) { return dev.exoarmors.compat.Ships.inside(level, worldPosition, p.position()); }
    /** Um ponto da doca no mundo. */
    public Vec3 real(Vec3 v) { return dev.exoarmors.compat.Ships.real(level, v); }

    boolean receive(ItemStack s, java.util.UUID who) { if (mode != 0 || !owner.admits(who) || !(s.getItem() instanceof ExoArmorItem a) || !fits(a.suit)) return false; int i = DockBlockEntity.slot(a.getEquipmentSlot()); if (!items.getStackInSlot(i).isEmpty()) return false; items.setStackInSlot(i, s.copy()); play(SoundEvents.ARMOR_EQUIP_IRON.value(), .8f, 1); return true; }
    public void sync() { setChanged(); if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    private void play(SoundEvent s, float v, float p) { level.playSound(null, worldPosition, s, SoundSource.BLOCKS, v, p); }
    private void tell(ServerPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + k).withColor(0xFF6B5A), true); }

    void tick() {
        ExoNet.View v = net.get((ServerLevel) level, worldPosition);
        ExoNet.feed((ServerLevel) level, worldPosition, v, energy, ExoConfig.get(ExoConfig.CABLE_RATE));
        if (linked == v.benches().isEmpty()) { linked = !linked; sync(); }
        if (level.getGameTime() % 40 == 0 && owner.refresh()) sync();
        if (mode == OPENED || mode == CLOSING) { waiting(); return; }
        if (mode != 0) { sequence(); return; }
        step();
        boolean dirty = false;
        for (int i = 0; i < 4; i++) { // recarga lenta: a doca MK2 e bem mais rapida e tambem conserta
            int n = ExoArmorItem.charge(items.getStackInSlot(i), Math.min(ExoConfig.get(ExoConfig.RACK_RATE), energy.getEnergyStored()), false);
            if (n > 0) { energy.use(n); dirty = true; }
        }
        if (level.getGameTime() % 20 == 0 && (dirty || energy.getEnergyStored() != shownEnergy)) { shownEnergy = energy.getEnergyStored(); sync(); }
    }

    /** Clique: abre a armadura guardada, ou recebe a que o jogador veste assim que ele estiver em cima da base. */
    public void use(ServerPlayer p) {
        if (!owner.check(p)) return;
        if (mode == OPENED) { shut(); return; }
        if (mode != 0) { tell(p, "busy"); return; }
        boolean worn = false, stored = false, other = false, full = false;
        for (int i = 0; i < 4; i++) {
            SuitType t = Suit.at(p, Suit.SLOTS[i]); boolean s = !items.getStackInSlot(i).isEmpty();
            worn |= SuitType.steam(t); other |= t != null && !SuitType.steam(t); stored |= s; full |= SuitType.steam(t) && (s || !fits(t));
        }
        String no = stored && !worn && !kind().enabled() ? "suit_disabled" : other ? "rack_mk1" : full ? "dock_full" : !worn && !stored ? "rack_empty" : energy.getEnergyStored() < ExoConfig.get(ExoConfig.RACK_USE_COST) ? linked ? "dock_energy" : "dock_offline" : null;
        if (no != null) { tell(p, no); return; }
        if (worn && !over(p)) { awaited = p.getUUID(); awaitUntil = level.getGameTime() + WAIT; note(p, "rack_step"); return; } // guarda assim que ele subir
        if (worn) { begin(p, UNDRESS); return; }
        mode = OPENED; begun = level.getGameTime(); wearer = null; hinge(false); note(p, "rack_open"); sync();
    }
    private UUID awaited; private long awaitUntil; private final java.util.Set<UUID> ready = new java.util.HashSet<>();
    private void note(ServerPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors." + k).withColor(0xFFB45A), true); }
    private void begin(ServerPlayer p, int m) {
        energy.use(ExoConfig.get(ExoConfig.RACK_USE_COST)); awaited = null; ready.clear();
        mode = m; begun = level.getGameTime(); wearer = p.getUUID(); SuitServer.ground(p); p.stopRiding(); hold(p); sync();
    }
    private void shut() { mode = CLOSING; begun = level.getGameTime(); hinge(false); sync(); }
    private void hinge(boolean more) { SuitSteps.hinge(level, worldPosition.getX() + .5, worldPosition.getY() + 1.5, worldPosition.getZ() + .5, more); }
    /** Parada: quem veste a MK1 e agacha em cima da base a guarda. So vale agachar depois de subir, para nao prender quem acabou de vestir. */
    private void step() {
        if (!ready.isEmpty()) ready.removeIf(u -> !(level.getPlayerByUUID(u) instanceof ServerPlayer q) || !over(q));
        if (awaited != null && level.getGameTime() > awaitUntil) awaited = null;
        for (ServerPlayer p : ((ServerLevel) level).players()) {
            if (!over(p) || !p.isAlive() || p.isSpectator() || Suit.state(p).has(SuitState.DOCKED)) continue;
            boolean go = p.getUUID().equals(awaited) || p.isShiftKeyDown() && ready.contains(p.getUUID());
            if (!p.isShiftKeyDown()) ready.add(p.getUUID());
            if (!go) continue;
            ready.remove(p.getUUID()); awaited = null; boolean mk1 = false; for (EquipmentSlot e : Suit.SLOTS) mk1 |= SuitType.steam(Suit.at(p, e));
            if (mk1) { use(p); return; }
        }
    }
    /** Aberta: o primeiro jogador liberado que subir na base e quem veste. */
    private void waiting() {
        int t = (int) (level.getGameTime() - begun);
        if (t == 10) hinge(true); if (mode == CLOSING) { if (t < 0 || t >= CLOSE_END) { mode = 0; sync(); } return; }
        if (t < 0 || t > WAIT) { shut(); return; }
        if (t < OPEN_END) return;
        for (ServerPlayer p : ((ServerLevel) level).players()) if (over(p) && p.isAlive() && !p.isSpectator() && !Suit.wearing(p) && owner.allows(p) && !Suit.state(p).has(SuitState.DOCKED)) {
            if (energy.getEnergyStored() < ExoConfig.get(ExoConfig.RACK_USE_COST)) { tell(p, "dock_energy"); shut(); } else begin(p, DRESS);
            return;
        }
    }
    private void hold(ServerPlayer p) {
        SuitState s = Suit.state(p); s.dockTicks = 3; p.resetFallDistance();
        if (s.set(SuitState.DOCKED | SuitState.RACK, true)) Net.syncState(p);
    }
    private void sequence() {
        ServerPlayer p = wearer == null ? null : (ServerPlayer) level.getPlayerByUUID(wearer);
        int t = (int) (level.getGameTime() - begun);
        if (p == null || !p.isAlive() || p.isSpectator() || t < 0 || here(p).distanceToSqr(spot(0)) > 36) { finish(p); return; }
        hold(p);
        boolean dress = mode == DRESS;
        int move = dress ? 9 : UNDRESS_SWAP + 4; if (t == move) hinge(false); if (t == move + 10) hinge(true); // quando as placas de fato se mexem
        if (dress && t == DRESS_END - 6) play(SoundEvents.FIRE_EXTINGUISH, .5f, .7f); // valvulas soltando pressao
        if (t == (dress ? DRESS_SWAP : UNDRESS_SWAP)) {
            // garante que o jogador esta mesmo dentro, ainda que algo tenha atrapalhado o caminho
            Vec3 in = real(spot(HANG)); if (p.position().distanceToSqr(in) > .1) SuitServer.place(p, in);
            for (int i = 0; i < 4; i++) {
                EquipmentSlot es = Suit.SLOTS[i]; ItemStack here = items.getStackInSlot(i).copy(), on = p.getItemBySlot(es).copy();
                if (dress) { if (here.isEmpty()) continue; items.setStackInSlot(i, ItemStack.EMPTY); Suit.swap(p, es, here); if (!on.isEmpty()) p.getInventory().placeItemBackInInventory(on); }
                else if (SuitType.steam(Suit.type(on)) && here.isEmpty()) { p.setItemSlot(es, ItemStack.EMPTY); items.setStackInSlot(i, on); }
            }
        }
        if (t < (dress ? DRESS_END : UNDRESS_END)) return;
        finish(p);
        if (!dress) { // direto para o bloco da frente, se houver espaco; a armadura se fecha atras dele
            Vec3 out = real(spot(OUT)); if (level.noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(out))) SuitServer.place(p, out);
            shut();
        }
    }
    private void finish(ServerPlayer p) {
        mode = 0; wearer = null;
        if (p != null && Suit.state(p).set(SuitState.DOCKED | SuitState.RACK, false)) Net.syncState(p);
        sync();
    }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); t.putInt("energy", energy.getEnergyStored()); t.put("items", items.serializeNBT(r)); owner.save(t); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r); energy.set(t.getInt("energy")); items.deserializeNBT(r, t.getCompound("items")); owner.load(t);
        mode = t.getInt("mode"); begun = t.getLong("begun"); linked = t.getBoolean("linked"); wearer = t.hasUUID("wearer") ? t.getUUID("wearer") : null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = saveCustomOnly(r); t.putInt("mode", mode); t.putLong("begun", begun); t.putBoolean("linked", linked); if (wearer != null) t.putUUID("wearer", wearer); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

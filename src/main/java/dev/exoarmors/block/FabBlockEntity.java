package dev.exoarmors.block;

import dev.exoarmors.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** So mostra o trabalho: a fila, a energia e os materiais ficam na bancada que a comanda. */
public class FabBlockEntity extends BlockEntity {
    public ItemStack job = ItemStack.EMPTY; public float done; public int time; /** Quando done foi medido. */ public long at; /** Instante em que a ultima peca ficou pronta. */ public long ready = -1000;
    private BlockPos bench; private long seen; private final ExoNet.Cache net = new ExoNet.Cache();
    /** Alem do que a bancada paga pela receita, os bracos e o feixe gastam a energia da propria fabrica. on: tem alguma; sem nenhuma, as luzes apagam. */
    public final ExoEnergy energy = new ExoEnergy(() -> ExoConfig.get(ExoConfig.FAB_CAPACITY) * (tier() == 2 ? 5 : 1), true, false, this::setChanged); public boolean on; /** Carga de 0 a 1, para o painel. */ public float fill;
    public static int cost(int tier) { return ExoConfig.get(tier == 2 ? ExoConfig.FAB_COST2 : ExoConfig.FAB_COST); }
    private boolean working() { return !job.isEmpty(); }
    /** Ha energia para este tick de montagem? */
    boolean powered() { return energy.getEnergyStored() >= cost(tier()); }
    /** Cliente: ponta suavizada de cada braco. */
    public final float[][] tips = new float[4][]; public float lastTime = -1, beam; /** Nivel com que o vidro do mapa foi feito. */ public int glass;
    public FabBlockEntity(BlockPos p, BlockState s) { super(Reg.FAB_BE.get(), p, s); }
    public int tier() { return getBlockState().getValue(FabBlock.TIER); }
    /** Livre para esta bancada? */
    boolean free(BlockPos b) { return bench == null || bench.equals(b); }
    /** Chamada pela bancada a cada tick de montagem. */
    public void work(BlockPos b, ItemStack out, int progress, int total) {
        boolean fresh = !b.equals(bench) || !ItemStack.isSameItem(job, out); bench = b; seen = level.getGameTime(); if (!fresh && level.getGameTime() % 20 != 0) return;
        job = out.copyWithCount(1); done = progress / (float) Math.max(1, total); time = total; at = level.getGameTime(); if (fresh) level.playSound(null, worldPosition, Reg.HATCH.get(), SoundSource.BLOCKS, .9f, 1); sync();
    }
    void finish() { ready = level.getGameTime(); clear(); level.playSound(null, worldPosition.above(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, .7f, tier() == 2 ? 1.5f : 1.2f); }
    private void clear() { job = ItemStack.EMPTY; done = 0; bench = null; sync(); }
    void tick() {
        energy.spare(working() ? cost(tier()) : 0); ExoNet.feed((ServerLevel) level, worldPosition, net.get((ServerLevel) level, worldPosition), energy, ExoConfig.get(ExoConfig.CABLE_RATE)); boolean now = energy.getEnergyStored() > 0; float full = energy.getEnergyStored() / (float) Math.max(1, energy.getMaxEnergyStored()); if (now != on || level.getGameTime() % 10 == 0 && Math.abs(full - fill) > .01f) { on = now; fill = full; sync(); }
        if (bench == null) return; long g = level.getGameTime(); if (g - seen > 40 || g < seen) { clear(); return; }
        if (g == seen && g % 26 == 0) level.playSound(null, worldPosition.above(), Reg.SERVO_SOUND.get(), SoundSource.BLOCKS, .45f, tier() == 2 ? 1.25f : .95f); if (g == seen && g % 9 == 0) level.playSound(null, worldPosition.above(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .06f, 1.9f);
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); t.putInt("energy", energy.getEnergyStored()); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); energy.set(t.getInt("energy")); }
    Component status() { return say().copy().append(Component.literal("  " + String.format("%,d / %,d FE", energy.getEnergyStored(), energy.getMaxEnergyStored())).withColor(0xFFC23C)); }
    private Component say() { if (!powered()) return Component.translatable("message.exoarmors.fab.power").withColor(0xFF6B5A); return job.isEmpty() ? Component.translatable("message.exoarmors.fab.idle", tier()).withColor(tier() == 2 ? 0x46FFC8 : 0xFF9E3C) : Component.translatable("message.exoarmors.fab.busy", job.getHoverName(), Math.round(100 * done)).withColor(0x46D6C4); }
    private void sync() { setChanged(); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = new CompoundTag(); t.put("job", job.saveOptional(r)); t.putFloat("done", done); t.putInt("time", time); t.putLong("at", at); t.putLong("ready", ready); t.putBoolean("on", on); t.putFloat("fill", fill); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void handleUpdateTag(CompoundTag t, HolderLookup.Provider r) { job = ItemStack.parseOptional(r, t.getCompound("job")); done = t.getFloat("done"); time = t.getInt("time"); at = t.getLong("at"); ready = t.getLong("ready"); on = t.getBoolean("on"); fill = t.getFloat("fill"); }
    @Override public void onDataPacket(Connection c, ClientboundBlockEntityDataPacket p, HolderLookup.Provider r) { handleUpdateTag(p.getTag(), r); }
}

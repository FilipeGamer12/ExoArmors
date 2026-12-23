package dev.exoarmors.block;

import dev.exoarmors.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

/** O que a chave escolheu para cada lado de um cabo. So trabalha a cada tick se algum lado puxar energia. */
public class CableBlockEntity extends BlockEntity {
    private int modes; // 2 bits por lado
    public CableBlockEntity(BlockPos p, BlockState s) { super(Reg.CABLE_BE.get(), p, s); }
    public int mode(Direction d) { return modes >> d.ordinal() * 2 & 3; }
    void mode(Direction d, int m) { int n = modes & ~(3 << d.ordinal() * 2) | m << d.ordinal() * 2; if (n == modes) return; modes = n; setChanged(); ExoNet.changed(); if (level != null) { level.invalidateCapabilities(worldPosition); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); } }
    private boolean pulls() { return (modes >> 1 & ~modes & 0x555) != 0; }
    void tick() {
        if (!pulls()) return; ServerLevel l = (ServerLevel) level; int rate = ExoConfig.get(ExoConfig.CABLE_RATE);
        for (Direction d : Direction.values()) if (mode(d) == CableBlock.PULL) {
            var from = l.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite()); if (from == null || !from.canExtract()) continue;
            var to = ExoNet.sink(l, worldPosition, d); int n = to.receiveEnergy(from.extractEnergy(rate, true), true); if (n > 0) to.receiveEnergy(from.extractEnergy(n, false), false);
        }
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); if (modes != 0) t.putInt("modes", modes); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); int was = modes; modes = t.getInt("modes"); if (was != modes && level != null && level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = saveCustomOnly(r); t.putInt("modes", modes); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

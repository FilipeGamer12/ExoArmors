package dev.exoarmors.block;

import dev.exoarmors.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** O que a chave escolheu para cada lado de um cabo. So trabalha a cada tick se algum lado puxar energia. */
public class CableBlockEntity extends BlockEntity {
    private int modes; // 2 bits por lado
    /** Bloco que a fachada imita; nulo sem fachada. */
    public BlockState look;
    /** Poe ou tira a fachada; quem tira cuida do item. */
    public void cover(BlockState k) { look = k; setChanged(); if (level == null) return; int o = FacadeBlock.opacity(k); if (getBlockState().getValue(CableBlock.COVER) != o) level.setBlock(worldPosition, getBlockState().setValue(CableBlock.COVER, o), 3); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    @Override public net.neoforged.neoforge.client.model.data.ModelData getModelData() { return look == null ? net.neoforged.neoforge.client.model.data.ModelData.EMPTY : net.neoforged.neoforge.client.model.data.ModelData.of(FacadeBlockEntity.COVER, look); }
    public CableBlockEntity(BlockPos p, BlockState s) { super(Reg.CABLE_BE.get(), p, s); }
    public int mode(Direction d) { return modes >> d.ordinal() * 2 & 3; }
    void mode(Direction d, int m) { int n = modes & ~(3 << d.ordinal() * 2) | m << d.ordinal() * 2; if (n == modes) return; modes = n; setChanged(); ExoNet.changed(); if (level != null) { level.invalidateCapabilities(worldPosition); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); } }
    private boolean pulls() { return (modes >> 1 & ~modes & 0x555) != 0; }
    void tick() {
        if (pulls()) for (Direction d : Direction.values()) if (mode(d) == CableBlock.PULL) ExoNet.draw((ServerLevel) level, worldPosition, d);
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); if (modes != 0) t.putInt("modes", modes); if (look != null) t.put("cover", FacadeBlockEntity.write(look)); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); int was = modes; modes = t.getInt("modes"); BlockState l0 = look; look = FacadeBlockEntity.read(t, r); if (l0 != look) requestModelDataUpdate(); if ((was != modes || l0 != look) && level != null && level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = saveCustomOnly(r); t.putInt("modes", modes); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

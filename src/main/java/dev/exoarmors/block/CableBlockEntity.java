package dev.exoarmors.block;

import dev.exoarmors.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** O que a chave escolheu para cada lado de um cabo, a fachada e a parte dele na reserva da rede. Nao tem tick: quem trabalha e a rede. */
public class CableBlockEntity extends BlockEntity {
    private int modes; // 2 bits por lado
    /** A rede de que ele faz parte, e a energia que guarda enquanto nao esta em nenhuma. */
    ExoGrid grid; long energy;
    @Override public void onLoad() { super.onLoad(); if (level instanceof ServerLevel l) ExoGrid.wake(l, worldPosition); }
    @Override public void setRemoved() { if (grid != null) grid.leave(this); super.setRemoved(); }
    /** Bloco que a fachada imita; nulo sem fachada. */
    public BlockState look;
    /** Poe ou tira a fachada; quem tira cuida do item. */
    public void cover(BlockState k) { look = k; setChanged(); if (level == null) return; int o = FacadeBlock.opacity(k); if (getBlockState().getValue(CableBlock.COVER) != o) level.setBlock(worldPosition, getBlockState().setValue(CableBlock.COVER, o), 3); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    @Override public net.neoforged.neoforge.client.model.data.ModelData getModelData() { return look == null ? net.neoforged.neoforge.client.model.data.ModelData.EMPTY : net.neoforged.neoforge.client.model.data.ModelData.of(FacadeBlockEntity.COVER, look); }
    public CableBlockEntity(BlockPos p, BlockState s) { super(Reg.CABLE_BE.get(), p, s); }
    public int mode(Direction d) { return modes >> d.ordinal() * 2 & 3; }
    void mode(Direction d, int m) { int n = modes & ~(3 << d.ordinal() * 2) | m << d.ordinal() * 2; if (n == modes) return; modes = n; setChanged(); if (level != null) ExoNet.cable(level, worldPosition); if (level != null) { level.invalidateCapabilities(worldPosition); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); } }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); long fe = grid == null ? energy : grid.share(this); if (fe > 0) t.putLong("fe", fe); if (modes != 0) t.putInt("modes", modes); if (look != null) t.put("cover", FacadeBlockEntity.write(look)); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); int was = modes; modes = t.getInt("modes"); if (grid == null) energy = Math.max(0, t.getLong("fe")); BlockState l0 = look; look = FacadeBlockEntity.read(t, r); if (l0 != look) requestModelDataUpdate(); if ((was != modes || l0 != look) && level != null && level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = saveCustomOnly(r); t.remove("fe"); t.putInt("modes", modes); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

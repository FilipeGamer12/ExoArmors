package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.*;

/** Guarda o bloco que a fachada imita. */
public class FacadeBlockEntity extends BlockEntity {
    /** Bloco a desenhar no lugar deste; vale tambem para cabos cobertos. */
    public static final ModelProperty<BlockState> COVER = new ModelProperty<>();
    public BlockState look;
    public FacadeBlockEntity(BlockPos p, BlockState s) { super(Reg.FACADE_BE.get(), p, s); }
    void set(BlockState s) { look = s; setChanged(); if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    static CompoundTag write(BlockState s) { return NbtUtils.writeBlockState(s); }
    static BlockState read(CompoundTag t, HolderLookup.Provider r) { if (!t.contains("cover")) return null; BlockState s = NbtUtils.readBlockState(r.lookupOrThrow(Registries.BLOCK), t.getCompound("cover")); return s.is(Blocks.AIR) ? null : s; }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); if (look != null) t.put("cover", write(look)); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); BlockState was = look; look = read(t, r); if (was != look && level != null && level.isClientSide) { requestModelDataUpdate(); level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); } }
    @Override public ModelData getModelData() { return look == null ? ModelData.EMPTY : ModelData.of(COVER, look); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = saveCustomOnly(r); t.putBoolean("sync", true); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

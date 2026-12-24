package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Nao guarda nada: existe porque o XNet e outros mods so conversam com blocos que tem uma, e as bordas das docas e a segunda metade da bancada repassam energia e itens. */
public class PartBlockEntity extends BlockEntity { public PartBlockEntity(BlockPos p, BlockState s) { super(Reg.PART_BE.get(), p, s); } }

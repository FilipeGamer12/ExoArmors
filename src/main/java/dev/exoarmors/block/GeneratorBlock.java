package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.items.IItemHandler;

public class GeneratorBlock extends MachineBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final MapCodec<GeneratorBlock> CODEC = simpleCodec(GeneratorBlock::new);
    public GeneratorBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(LIT, false)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(LIT); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new GeneratorBlockEntity(p, s); }
    @Override protected IItemHandler drops(BlockEntity be) { return ((GeneratorBlockEntity) be).items; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, Reg.GENERATOR_BE.get(), (lv, p, st, be) -> be.tick());
    }
    @Override public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (s.getValue(LIT)) l.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, .04, 0);
    }
}

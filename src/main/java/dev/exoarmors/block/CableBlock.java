package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Cabo Exo: liga a bancada as docas e leva energia entre elas. Tambem aceita FE de qualquer gerador encostado. */
public class CableBlock extends PipeBlock {
    public static final MapCodec<CableBlock> CODEC = simpleCodec(CableBlock::new);
    public CableBlock(Properties p) {
        super(.15625f, p); BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) s = s.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        registerDefaultState(s);
    }
    @Override protected MapCodec<? extends PipeBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(NORTH, EAST, SOUTH, WEST, UP, DOWN); }

    private static boolean connects(LevelReader l, BlockPos n, BlockState s, Direction side) {
        if (s.getBlock() instanceof CableBlock || s.getBlock() instanceof MachineBlock || s.getBlock() instanceof DockPartBlock || s.is(ExoNet.LINKABLE)) return true;
        return l instanceof Level v && !s.isAir() && v.getCapability(Capabilities.EnergyStorage.BLOCK, n, side) != null;
    }
    private static BlockState shape(LevelReader l, BlockPos p, BlockState s) {
        for (Direction d : Direction.values()) { BlockPos n = p.relative(d); s = s.setValue(PROPERTY_BY_DIRECTION.get(d), connects(l, n, l.getBlockState(n), d.getOpposite())); }
        return s;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return shape(c.getLevel(), c.getClickedPos(), defaultBlockState()); }
    @Override protected BlockState updateShape(BlockState s, Direction d, BlockState ns, LevelAccessor l, BlockPos p, BlockPos np) { return s.setValue(PROPERTY_BY_DIRECTION.get(d), connects(l, np, ns, d.getOpposite())); }
    @Override protected void neighborChanged(BlockState s, Level l, BlockPos p, Block b, BlockPos from, boolean moved) {
        if (l.isClientSide) return;
        ExoNet.changed(); BlockState n = shape(l, p, s); if (n != s) l.setBlock(p, n, 2);
    }
    @Override protected void onPlace(BlockState s, Level l, BlockPos p, BlockState o, boolean moved) { super.onPlace(s, l, p, o, moved); ExoNet.changed(); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) { super.onRemove(s, l, p, n, moved); ExoNet.changed(); }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType t) { return false; }
}

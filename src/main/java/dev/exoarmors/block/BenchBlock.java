package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.Reg;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.IItemHandler;

/** Bancada Exo, 2 blocos de largura. Tudo fica na metade principal; a outra, a direita de quem olha, repassa para ela. */
public class BenchBlock extends MachineBlock {
    public static final MapCodec<BenchBlock> CODEC = simpleCodec(BenchBlock::new);
    public static final BooleanProperty SIDE = BooleanProperty.create("side");
    private static final VoxelShape DESK = box(0, 0, 0, 16, 14, 16);
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    static { double[][] b = {{0, 14, 3, 16, 27, 5}, {11, 14, 0, 13, 27, 16}, {0, 14, 11, 16, 27, 13}, {3, 14, 0, 5, 27, 16}}; for (Direction d : Direction.Plane.HORIZONTAL) { double[] q = b[d.get2DDataValue()]; SHAPES[d.get2DDataValue()] = Shapes.or(DESK, box(q[0], q[1], q[2], q[3], q[4], q[5])); } }
    public BenchBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(SIDE, false)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(SIDE); }
    private static Direction toSide(BlockState s) { return s.getValue(FACING).getCounterClockWise(); }
    /** A outra metade e a principal, a partir de qualquer uma delas. */
    public static BlockPos other(BlockState s, BlockPos p) { return p.relative(s.getValue(SIDE) ? toSide(s).getOpposite() : toSide(s)); }
    public static BlockPos base(BlockState s, BlockPos p) { return s.getValue(SIDE) ? other(s, p) : p; }
    /** As duas metades estao no lugar. Bancadas de versoes antigas podem estar sem espaco para a segunda. */
    public static boolean whole(BlockGetter l, BlockPos p, BlockState s) { BlockState o = l.getBlockState(other(s, p)); return o.getBlock() instanceof BenchBlock && o.getValue(SIDE) != s.getValue(SIDE) && o.getValue(FACING) == s.getValue(FACING); }
    static void widen(Level l, BlockPos p, BlockState s) { BlockPos o = other(s, p); if (l.isLoaded(o) && !whole(l, p, s) && l.getBlockState(o).canBeReplaced()) l.setBlock(o, s.setValue(SIDE, true), 3); }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[s.getValue(FACING).get2DDataValue()]; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(SIDE) ? new PartBlockEntity(p, s) : new BenchBlockEntity(p, s); }
    @Override protected IItemHandler drops(BlockEntity be) { return be instanceof BenchBlockEntity b ? b.items : null; }
    @Override protected InteractionResult open(Level l, BlockPos p, Player pl) { return super.open(l, base(l.getBlockState(p), p), pl); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = super.getStateForPlacement(c); BlockPos o = other(s, c.getClickedPos());
        if (c.getLevel().getBlockState(o).canBeReplaced(c) && c.getLevel().getWorldBorder().isWithinBounds(o)) return s;
        if (c.getPlayer() != null && c.getLevel().isClientSide) c.getPlayer().displayClientMessage(Component.translatable("message.exoarmors.fail.bench_space").withColor(0xFF6B5A), true);
        return null;
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack st) { if (!l.isClientSide) l.setBlock(other(s, p), s.setValue(SIDE, true), 3); }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && s.getValue(SIDE) && whole(l, p, s)) l.destroyBlock(base(s, p), !pl.isCreative() && pl.hasCorrectToolForDrops(s), pl);
        return super.playerWillDestroy(l, p, s, pl);
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        boolean gone = !s.is(n.getBlock()), pair = gone && !l.isClientSide && whole(l, p, s); if (gone && moved) { super.onRemove(s, l, p, n, true); Moved.orphans(l, p, 0); return; }
        if (gone && l.getBlockEntity(p) instanceof BenchBlockEntity b) b.empty().forEach(i -> popResource(l, p, i));
        super.onRemove(s, l, p, n, moved);
        if (!pair) return;
        if (s.getValue(SIDE)) l.destroyBlock(base(s, p), true); else l.setBlock(other(s, p), Blocks.AIR.defaultBlockState(), 3);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, Reg.BENCH_BE.get(), (lv, p, st, be) -> be.tick());
    }
}

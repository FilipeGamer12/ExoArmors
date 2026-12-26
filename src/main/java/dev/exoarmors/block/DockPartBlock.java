package dev.exoarmors.block;

import dev.exoarmors.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Borda da plataforma 3x3. Repassa tudo para o bloco central; uma delas carrega a tela. */
public class DockPartBlock extends Block implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 8);
    public static final BooleanProperty CONSOLE = BooleanProperty.create("console");
    private static final VoxelShape[] TALL = {Shapes.empty(), box(5, 5, 0, 11, 22, 6), Shapes.empty(), box(0, 5, 5, 6, 22, 11), Shapes.empty(), box(10, 5, 5, 16, 22, 11), Shapes.empty(), box(5, 5, 10, 11, 22, 16), Shapes.empty()};
    final boolean nano;
    public DockPartBlock(Properties p) { this(p, false); }
    public DockPartBlock(Properties p, boolean nano) { super(p); this.nano = nano; registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(CONSOLE, false)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(CELL, CONSOLE); }
    public static BlockPos center(BlockState s, BlockPos p) { int i = s.getValue(CELL); return p.offset(1 - i % 3, 0, 1 - i / 3); }

    @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PartBlockEntity(p, s); }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(CONSOLE) ? Shapes.or(DockBlock.SHAPE, TALL[s.getValue(CELL)]) : DockBlock.SHAPE; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public ItemStack getCloneItemStack(LevelReader l, BlockPos p, BlockState s) { return new ItemStack(nano ? Reg.NANO_DOCK.get() : Reg.DOCK.get()); }
    /** Com o bau erguido, nada da doca pode ser quebrado. */
    @Override protected float getDestroyProgress(BlockState s, Player pl, BlockGetter l, BlockPos p) { return DockBlock.sealed(l, center(s, p), pl) ? 0 : super.getDestroyProgress(s, pl, l, p); }
    @Override public float getExplosionResistance(BlockState s, BlockGetter l, BlockPos p, Explosion e) { return DockBlock.sealed(l, center(s, p), null) ? 3_600_000 : super.getExplosionResistance(s, l, p, e); }

    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        BlockPos c = center(s, p);
        return l.getBlockState(c).getBlock() instanceof DockBlock d ? d.insert(st, l, c, pl) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) {
        BlockPos c = center(s, p);
        return l.getBlockState(c).getBlock() instanceof DockBlock d ? d.activate(l, c, pl, s.getValue(CONSOLE)) : InteractionResult.PASS;
    }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        BlockPos c = center(s, p);
        if (!l.isClientSide && l.getBlockState(c).getBlock() instanceof DockBlock d && d.nano == nano) l.destroyBlock(c, !pl.isCreative(), pl);
        return super.playerWillDestroy(l, p, s, pl);
    }
    @Override protected void tick(BlockState s, net.minecraft.server.level.ServerLevel l, BlockPos p, net.minecraft.util.RandomSource r) { Moved.orphan(s, l, p); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        BlockPos c = center(s, p);
        if (!moved && !s.is(n.getBlock()) && !l.isClientSide && l.getBlockState(c).getBlock() instanceof DockBlock d && d.nano == nano) l.destroyBlock(c, true); // explosoes etc.
        super.onRemove(s, l, p, n, moved);
    }
}

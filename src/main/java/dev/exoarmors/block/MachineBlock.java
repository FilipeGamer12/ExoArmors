package dev.exoarmors.block;

import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

/** Base das maquinas: orientacao, tick e derrubar conteudo ao quebrar. */
public abstract class MachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    protected MachineBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override protected void onPlace(BlockState s, Level l, BlockPos p, BlockState o, boolean moved) { super.onPlace(s, l, p, o, moved); if (!s.is(o.getBlock())) ExoNet.machine(l, p); }
    protected abstract IItemHandler drops(BlockEntity be);

    @Override protected void tick(BlockState s, net.minecraft.server.level.ServerLevel l, BlockPos p, net.minecraft.util.RandomSource r) { Moved.orphan(s, l, p); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) {
            ExoNet.machine(l, p);
            BlockEntity be = moved ? null : l.getBlockEntity(p); // levada por um navio ou trem: o que ha dentro vai junto
            if (be != null) {
                IItemHandler h = drops(be);
                for (int i = 0; h != null && i < h.getSlots(); i++) Containers.dropItemStack(l, p.getX() + .5, p.getY() + .5, p.getZ() + .5, h.getStackInSlot(i).copy());
            }
        }
        super.onRemove(s, l, p, n, moved);
    }

    protected InteractionResult open(Level l, BlockPos p, Player pl) {
        if (pl instanceof ServerPlayer sp && l.getBlockEntity(p) instanceof MenuProvider m) sp.openMenu(m, p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) { return open(l, p, pl); }
}

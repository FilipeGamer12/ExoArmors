package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.*;
import dev.exoarmors.data.Research;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.IItemHandler;

/** Estacao de fabricacao, 3x3 com 4 de altura. Este e o centro do piso; o resto sao FabPartBlock. Quem manda nela e a Bancada Exo, pelo cabo. */
public class FabBlock extends MachineBlock {
    public static final MapCodec<FabBlock> CODEC = simpleCodec(FabBlock::new);
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 1, 2);
    public static final int CELLS = 36, MID = 4;
    public FabBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(TIER, 1)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(TIER); }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return FabPartBlock.SHAPES[MID]; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new FabBlockEntity(p, s); }
    @Override protected IItemHandler drops(BlockEntity be) { return null; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return l.isClientSide ? null : createTickerHelper(t, Reg.FAB_BE.get(), (lv, p, st, be) -> be.tick()); }

    static BlockPos cell(BlockPos c, int i) { return c.offset(i % 3 - 1, i / 9, i / 3 % 3 - 1); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos p = c.getClickedPos(); Level l = c.getLevel(); boolean ok = p.getY() + 3 < l.getMaxBuildHeight(); for (int i = 0; ok && i < CELLS; i++) { BlockPos q = cell(p, i); ok = i == MID || l.getBlockState(q).canBeReplaced() && l.getWorldBorder().isWithinBounds(q); }
        if (ok) return super.getStateForPlacement(c); if (c.getPlayer() != null && l.isClientSide) c.getPlayer().displayClientMessage(Component.translatable("message.exoarmors.fail.fab_space").withColor(0xFF6B5A), true); return null;
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack st) { if (!l.isClientSide) for (int i = 0; i < CELLS; i++) if (i != MID) l.setBlock(cell(p, i), Reg.FAB_PART.get().defaultBlockState().setValue(FabPartBlock.CELL, i), 3); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        super.onRemove(s, l, p, n, moved); if (s.is(n.getBlock())) return; if (moved) { Moved.orphans(l, p, 3); return; } if (s.getValue(TIER) == 2 && !l.isClientSide) popResource(l, p, new ItemStack(Reg.FAB_KIT.get()));
        for (int i = 0; i < CELLS; i++) { BlockPos q = cell(p, i); BlockState b = l.getBlockState(q); if (i != MID && b.is(Reg.FAB_PART.get()) && b.getValue(FabPartBlock.CELL) == i) l.setBlock(q, Blocks.AIR.defaultBlockState(), 3); }
    }
    /** Kit MK2: converte no lugar. */
    ItemInteractionResult use(ItemStack st, Level l, BlockPos p, Player pl) {
        if (!st.is(Reg.FAB_KIT.get()) || !(l.getBlockEntity(p) instanceof FabBlockEntity f)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; if (!(pl instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        String no = f.tier() == 2 ? "fab_done" : !f.job.isEmpty() ? "busy" : !Research.unlocked(sp, ExoArmors.id("nano_theory")) ? "need_nano" : null; if (no != null) { sp.displayClientMessage(Component.translatable("message.exoarmors.fail." + no).withColor(0xFF6B5A), true); return ItemInteractionResult.CONSUME; }
        l.setBlock(p, l.getBlockState(p).setValue(TIER, 2), 3); ExoNet.machine(l, p); st.consume(1, pl); l.playSound(null, p, Reg.NANO.get(), SoundSource.BLOCKS, 1, .8f); Awards.give(sp, "fab2"); return ItemInteractionResult.CONSUME;
    }
    InteractionResult status(Level l, BlockPos p, Player pl) {
        if (pl instanceof ServerPlayer sp && l.getBlockEntity(p) instanceof FabBlockEntity f) sp.displayClientMessage(f.status(), true); return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) { return use(st, l, p, pl); }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) { return status(l, p, pl); }
}

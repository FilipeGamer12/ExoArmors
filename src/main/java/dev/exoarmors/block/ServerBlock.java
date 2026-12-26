package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.Reg;
import dev.exoarmors.net.Net;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.IItemHandler;

/** Servidor: rack de dois blocos onde o Jervis mora. Agachado, abre e fecha a porta; com ela aberta, o clique mostra a tela. */
public class ServerBlock extends MachineBlock {
    public static final MapCodec<ServerBlock> CODEC = simpleCodec(ServerBlock::new);
    public static final BooleanProperty UPPER = BooleanProperty.create("upper"), OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape SHAPE = box(.4, 0, .4, 15.6, 16, 15.6);
    public ServerBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(OPEN, false)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(UPPER, OPEN); }
    public static BlockPos base(BlockState s, BlockPos p) { return s.getValue(UPPER) ? p.below() : p; }
    private static BlockPos other(BlockState s, BlockPos p) { return s.getValue(UPPER) ? p.below() : p.above(); }
    private boolean pair(BlockGetter l, BlockPos p, BlockState s) { BlockState o = l.getBlockState(other(s, p)); return o.is(this) && o.getValue(UPPER) != s.getValue(UPPER); }
    private static ServerBlockEntity at(BlockGetter l, BlockPos p, BlockState s) { return l.getBlockEntity(base(s, p)) instanceof ServerBlockEntity e ? e : null; }

    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; } // o rack e animado; o modelo do bloco so tem o vidro da porta (GlassModel)
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(UPPER) ? new PartBlockEntity(p, s) : new ServerBlockEntity(p, s); }
    @Override protected IItemHandler drops(BlockEntity be) { return null; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return l.isClientSide ? null : createTickerHelper(t, Reg.SERVER_BE.get(), (lv, p, st, be) -> be.tick()); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos u = c.getClickedPos().above(); if (u.getY() < c.getLevel().getMaxBuildHeight() && c.getLevel().getBlockState(u).canBeReplaced(c)) return super.getStateForPlacement(c);
        if (c.getPlayer() != null && c.getLevel().isClientSide) c.getPlayer().displayClientMessage(Component.translatable("message.exoarmors.fail.server_space").withColor(0xFF6B5A), true); return null;
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack st) {
        if (l.isClientSide) return; l.setBlock(p.above(), s.setValue(UPPER, true), 3); if (l.getBlockEntity(p) instanceof ServerBlockEntity be) { if (e instanceof Player o) be.owner.set(o); be.sync(); }
    }
    private static boolean sealed(BlockState s, BlockGetter l, BlockPos p, Player pl) { ServerBlockEntity e = at(l, p, s); return e != null && e.owner.locked && (pl == null || !e.owner.rules(pl)); }
    @Override protected float getDestroyProgress(BlockState s, Player pl, BlockGetter l, BlockPos p) { return sealed(s, l, p, pl) ? 0 : super.getDestroyProgress(s, pl, l, p); }
    @Override public float getExplosionResistance(BlockState s, BlockGetter l, BlockPos p, Explosion e) { return sealed(s, l, p, null) ? 3_600_000 : super.getExplosionResistance(s, l, p, e); }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { if (!l.isClientSide && s.getValue(UPPER) && pair(l, p, s)) l.destroyBlock(p.below(), !pl.isCreative() && pl.hasCorrectToolForDrops(s), pl); return super.playerWillDestroy(l, p, s, pl); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        boolean gone = !s.is(n.getBlock()), both = gone && !l.isClientSide && pair(l, p, s); if (gone && moved) { super.onRemove(s, l, p, n, true); if (!s.getValue(UPPER) && l instanceof ServerLevel sl) ServerData.get(sl.getServer()).remove(GlobalPos.of(l.dimension(), p.immutable())); Moved.orphans(l, p, 1); return; } /* sem sinal ate assentar */ if (gone && !s.getValue(UPPER) && l instanceof ServerLevel sl) ServerData.get(sl.getServer()).remove(GlobalPos.of(l.dimension(), p.immutable()));
        if (gone && !l.isClientSide && l.getBlockEntity(p) instanceof ServerBlockEntity k && k.boosters > 0) popResource(l, p, new ItemStack(Reg.BOOSTER.get(), k.boosters));
        super.onRemove(s, l, p, n, moved); if (both) { if (s.getValue(UPPER)) l.destroyBlock(p.below(), true); else l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 3); }
    }
    /** Abre ou fecha a porta nas duas metades. */
    public static void door(Level l, BlockPos b, boolean open) {
        for (int i = 0; i < 2; i++) { BlockPos q = b.above(i); BlockState k = l.getBlockState(q); if (k.getBlock() instanceof ServerBlock) l.setBlock(q, k.setValue(OPEN, open), 2); } l.playSound(null, b, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, .8f, 1.25f);
    }
    /** Comunicador na mao: vincula. Range Booster: instala. */
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        boolean comm = st.is(Reg.COMMUNICATOR.get()); if (!comm && !st.is(Reg.BOOSTER.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; ServerBlockEntity e = at(l, p, s); if (e == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; if (!(pl instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        if (!comm) { e.boost(sp, true); return ItemInteractionResult.CONSUME; } if (!e.owner.check(sp)) return ItemInteractionResult.CONSUME;
        st.set(Reg.SERVER_LINK.get(), GlobalPos.of(l.dimension(), e.getBlockPos().immutable())); l.playSound(null, p, Reg.LOCK.get(), SoundSource.BLOCKS, .7f, 1.3f); sp.displayClientMessage(Component.translatable("message.exoarmors.server.linked").withColor(0x46D6C4), true); dev.exoarmors.JervisServer.link(sp); return ItemInteractionResult.CONSUME;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) {
        ServerBlockEntity e = at(l, p, s); if (e == null) return InteractionResult.PASS; if (!(pl instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!e.owner.check(sp)) return InteractionResult.CONSUME; if (sp.isSecondaryUseActive()) { door(l, e.getBlockPos(), !s.getValue(OPEN)); return InteractionResult.CONSUME; }
        if (!s.getValue(OPEN)) { sp.displayClientMessage(Component.translatable("message.exoarmors.server.closed").withColor(0xFFD27A), true); return InteractionResult.CONSUME; }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new Net.OpenModules(e.getBlockPos())); return InteractionResult.CONSUME;
    }
}

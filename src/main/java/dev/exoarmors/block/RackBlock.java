package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.*;
import dev.exoarmors.data.Research;
import dev.exoarmors.item.ExoArmorItem;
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
import net.neoforged.neoforge.items.*;

/** Doca MK1: suporte com painel de status, tres blocos de altura. Vira a MK2 com o Kit de Conversao. */
public class RackBlock extends MachineBlock {
    public static final MapCodec<RackBlock> CODEC = simpleCodec(RackBlock::new);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
    public RackBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(PART, 0)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(PART); }
    static BlockPos base(BlockState s, BlockPos p) { return p.below(s.getValue(PART)); }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        VoxelShape post = switch (s.getValue(FACING)) { case NORTH -> box(4, 0, 13, 12, 16, 16); case SOUTH -> box(4, 0, 0, 12, 16, 3); case WEST -> box(13, 0, 4, 16, 16, 12); default -> box(0, 0, 4, 3, 16, 12); };
        return s.getValue(PART) == 0 ? Shapes.or(box(0, 0, 0, 16, 2, 16), post) : post;
    }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(PART) == 0 ? new RackBlockEntity(p, s) : null; }
    @Override protected IItemHandler drops(BlockEntity be) { return ((RackBlockEntity) be).items; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return l.isClientSide ? null : createTickerHelper(t, Reg.RACK_BE.get(), (lv, p, st, be) -> be.tick()); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos p = c.getClickedPos();
        for (int i = 1; i < 3; i++) if (p.getY() + i >= c.getLevel().getMaxBuildHeight() || !c.getLevel().getBlockState(p.above(i)).canBeReplaced()) {
            if (c.getPlayer() != null && c.getLevel().isClientSide) c.getPlayer().displayClientMessage(Component.translatable("message.exoarmors.fail.rack_space").withColor(0xFF6B5A), true);
            return null;
        }
        return super.getStateForPlacement(c);
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack st) {
        if (!l.isClientSide) for (int i = 1; i < 3; i++) l.setBlock(p.above(i), s.setValue(PART, i), 3);
        if (e instanceof Player o && l.getBlockEntity(p) instanceof RackBlockEntity be) { be.owner.set(o); be.sync(); }
    }
    private static boolean sealed(BlockState s, BlockGetter l, BlockPos p, Player pl) { return l.getBlockEntity(base(s, p)) instanceof RackBlockEntity be && be.owner.locked && (pl == null || !be.owner.rules(pl)); }
    @Override protected float getDestroyProgress(BlockState s, Player pl, BlockGetter l, BlockPos p) { return sealed(s, l, p, pl) ? 0 : super.getDestroyProgress(s, pl, l, p); }
    @Override public float getExplosionResistance(BlockState s, BlockGetter l, BlockPos p, Explosion e) { return sealed(s, l, p, null) ? 3_600_000 : super.getExplosionResistance(s, l, p, e); }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && s.getValue(PART) > 0 && l.getBlockState(base(s, p)).is(this)) l.destroyBlock(base(s, p), !pl.isCreative(), pl);
        return super.playerWillDestroy(l, p, s, pl);
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        super.onRemove(s, l, p, n, moved);
        if (s.is(n.getBlock()) || l.isClientSide) return; if (moved) { Moved.orphans(l, p, 2); return; }
        BlockPos b = base(s, p);
        if (s.getValue(PART) > 0) { if (l.getBlockState(b).is(this)) l.destroyBlock(b, true); }
        else for (int i = 1; i < 3; i++) { BlockState u = l.getBlockState(b.above(i)); if (u.is(this) && u.getValue(PART) == i) l.setBlock(b.above(i), Blocks.AIR.defaultBlockState(), 3); }
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        BlockPos b = base(s, p);
        if (!(l.getBlockEntity(b) instanceof RackBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!be.owner.allows(pl)) { if (pl instanceof ServerPlayer sp) be.owner.check(sp); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        if (st.is(Reg.KIT.get())) { if (pl instanceof ServerPlayer sp && upgrade(l, b, be, sp)) st.consume(1, pl); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        if (st.getItem() instanceof ExoArmorItem a && be.mode == 0) {
            int i = DockBlockEntity.slot(a.getEquipmentSlot());
            if (!SuitType.steam(a.suit)) { if (!l.isClientSide) tell(pl, "rack_mk1"); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
            if (be.items.getStackInSlot(i).isEmpty() && be.items.isItemValid(i, st)) { if (!l.isClientSide) be.items.setStackInSlot(i, st.split(1)); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    private static void tell(Player p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + k).withColor(0xFF6B5A), true); }
    /** Troca o suporte por uma doca MK2 no mesmo lugar, levando armadura e energia. */
    public static boolean upgrade(Level l, BlockPos b, RackBlockEntity be, ServerPlayer p) {
        if (!Research.unlocked(p, ExoArmors.id("ion_theory"))) { tell(p, "need_ion"); return false; }
        if (!be.owner.rules(p)) { p.displayClientMessage(Component.translatable("message.exoarmors.fail.not_owner", be.owner.name).withColor(0xFF6B5A), true); return false; }
        if (be.mode != 0) { tell(p, "busy"); return false; }
        if (!DockBlock.clear(l, b)) { tell(p, "space"); return false; }
        ItemStack[] it = new ItemStack[4]; int fe = be.energy.getEnergyStored();
        for (int i = 0; i < 4; i++) { it[i] = be.items.getStackInSlot(i).copy(); be.items.setStackInSlot(i, ItemStack.EMPTY); }
        l.setBlock(b, Reg.DOCK.get().defaultBlockState().setValue(FACING, be.getBlockState().getValue(FACING)), 3);
        DockBlock.fill(l, b);
        if (l.getBlockEntity(b) instanceof DockBlockEntity d) { d.energy.insert(fe, false); d.display = true; d.owner.copy(be.owner); if (d.owner.id == null) d.owner.set(p); for (int i = 0; i < 4; i++) d.items.setStackInSlot(i, it[i]); }
        l.playSound(null, b, Reg.HATCH.get(), SoundSource.BLOCKS, 1, .8f);
        DockBlock.link(p, b, false); Awards.give(p, "dock");
        return true;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) {
        if (pl instanceof ServerPlayer sp && l.getBlockEntity(base(s, p)) instanceof RackBlockEntity be) {
            if (!sp.isSecondaryUseActive() || be.over(sp) && SuitType.steam(Suit.core(sp))) be.use(sp);
            else if (be.owner.check(sp)) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new dev.exoarmors.net.Net.OpenModules(be.getBlockPos()));
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}

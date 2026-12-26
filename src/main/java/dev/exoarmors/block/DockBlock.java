package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.IItemHandler;

/** Doca MK2, centro da plataforma 3x3. Na tela: estoque, bau, exibicao e pintura. De cima dela: veste ou guarda. Agachar + clicar vincula. */
public class DockBlock extends MachineBlock {
    public static final MapCodec<DockBlock> CODEC = simpleCodec(p -> new DockBlock(p)), NANO = simpleCodec(p -> new DockBlock(p, true));
    /** Doca MK3: dois bracos rapidos e nanobos nos cantos. */
    public final boolean nano;
    DockPartBlock part() { return nano ? Reg.NANO_DOCK_PART.get() : Reg.DOCK_PART.get(); }
    /** Bau erguido no elevador. */
    public static final BooleanProperty CRATE = BooleanProperty.create("crate");
    static final VoxelShape SHAPE = box(0, 0, 0, 16, 5, 16), WITH_CRATE = Shapes.or(SHAPE, box(2, 5, 2, 14, 17, 14));
    public DockBlock(Properties p) { this(p, false); }
    public DockBlock(Properties p, boolean nano) { super(p); this.nano = nano; registerDefaultState(defaultBlockState().setValue(CRATE, false)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(CRATE); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return nano ? NANO : CODEC; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(CRATE) ? WITH_CRATE : SHAPE; }
    @Override protected float getDestroyProgress(BlockState s, Player pl, BlockGetter l, BlockPos p) { return sealed(l, p, pl) ? 0 : super.getDestroyProgress(s, pl, l, p); }
    @Override public float getExplosionResistance(BlockState s, BlockGetter l, BlockPos p, Explosion e) { return sealed(l, p, null) ? 3_600_000 : super.getExplosionResistance(s, l, p, e); }
    /** Com o bau erguido ninguem quebra a doca; privada, so o dono (e nenhuma explosao). */
    static boolean sealed(BlockGetter l, BlockPos p, Player pl) {
        return l.getBlockEntity(p) instanceof DockBlockEntity d && (d.crate || d.owner.locked && (pl == null || !d.owner.rules(pl)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new DockBlockEntity(p, s); }
    @Override protected IItemHandler drops(BlockEntity be) { return ((DockBlockEntity) be).items; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, Reg.DOCK_BE.get(), (lv, p, st, be) -> be.tick());
    }

    // ---- 3x3 ----
    /** Area livre ao redor do centro (o proprio centro nao conta). */
    static boolean clear(Level l, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 0, 1))) if (!q.equals(p) && !l.getBlockState(q).canBeReplaced() || !l.getWorldBorder().isWithinBounds(q)) return false;
        return true;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        if (!clear(c.getLevel(), c.getClickedPos())) {
            if (c.getPlayer() != null && c.getLevel().isClientSide) c.getPlayer().displayClientMessage(Component.translatable("message.exoarmors.fail.space").withColor(0xFF6B5A), true);
            return null;
        }
        return super.getStateForPlacement(c);
    }
    /** Completa as bordas que faltarem e poe a tela na borda direita (tambem atualiza docas de versoes anteriores). */
    static void fill(Level l, BlockPos p) {
        if (!(l.getBlockState(p).getBlock() instanceof DockBlock me)) return; DockPartBlock part = me.part();
        Direction side = l.getBlockState(p).getValue(FACING).getCounterClockWise();
        for (int i = 0; i < 9; i++) {
            BlockPos q = p.offset(i % 3 - 1, 0, i / 3 - 1); BlockState now = l.getBlockState(q);
            BlockState want = part.defaultBlockState().setValue(DockPartBlock.CELL, i).setValue(DockPartBlock.CONSOLE, q.equals(p.relative(side)));
            if (i != 4 && now != want && (now.canBeReplaced() || now.is(part) && now.getValue(DockPartBlock.CELL) == i)) l.setBlock(q, want, 3);
        }
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack st) {
        super.setPlacedBy(l, p, s, e, st);
        if (!l.isClientSide) fill(l, p);
        if (e instanceof Player o && l.getBlockEntity(p) instanceof DockBlockEntity d) { d.owner.set(o); d.sync(); }
        if (e instanceof ServerPlayer sp) link(sp, p, false);
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (moved && !s.is(n.getBlock())) { super.onRemove(s, l, p, n, true); Moved.lift(l, p); Moved.orphans(l, p, 0); return; }
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof DockBlockEntity d && d.bays > DockBlockEntity.START) popResource(l, p, new ItemStack(Reg.BAY.get(), (d.bays - DockBlockEntity.START) / 2));
        super.onRemove(s, l, p, n, moved);
        if (!(n.getBlock() instanceof DockBlock) && l instanceof net.minecraft.server.level.ServerLevel sl) { GlobalPos g = GlobalPos.of(l.dimension(), p.immutable()); for (ServerPlayer q : sl.getServer().getPlayerList().getPlayers()) if (Research.of(q).docks.remove(g)) Net.syncData(q); } // quem esta fora do jogo limpa a lista ao usa-la
        if (!s.is(n.getBlock())) for (int i = 0; i < 9; i++) {
            BlockPos q = p.offset(i % 3 - 1, 0, i / 3 - 1); BlockState b = l.getBlockState(q);
            if (i != 4 && b.is(part()) && b.getValue(DockPartBlock.CELL) == i) l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    // ---- uso ----
    /** Vincula a doca; se toggle e ja estiver vinculada, desvincula. */
    public static void link(ServerPlayer p, BlockPos pos, boolean toggle) {
        PlayerData d = Research.of(p);
        if (p.level().getBlockEntity(pos) instanceof DockBlockEntity k && !d.docks.contains(GlobalPos.of(p.level().dimension(), pos)) && !k.owner.check(p)) return;
        GlobalPos g = GlobalPos.of(p.level().dimension(), pos.immutable());
        String msg; if (d.docks.size() >= ExoConfig.get(ExoConfig.MAX_DOCKS)) d.docks.removeIf(q -> !q.equals(g) && Moved.lifted(p.server, q)); // so entao as que viajam perdem a vez
        if (d.docks.contains(g)) { if (!toggle) return; d.docks.remove(g); msg = "dock_unlinked"; }
        else if (d.docks.size() >= ExoConfig.get(ExoConfig.MAX_DOCKS)) msg = "fail.dock_limit";
        else { d.docks.add(g); msg = "dock_linked"; }
        Net.syncData(p);
        p.displayClientMessage(Component.translatable("message.exoarmors." + msg, d.docks.size()).withColor(0xB862FF), true);
    }
    /** Clicar com uma peca guarda; clicar com um modulo aumenta o estoque. */
    ItemInteractionResult insert(ItemStack st, Level l, BlockPos p, Player pl) {
        if (!(l.getBlockEntity(p) instanceof DockBlockEntity be) || pl.isSecondaryUseActive()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!be.owner.allows(pl) && (st.is(Reg.BAY.get()) || st.getItem() instanceof ExoArmorItem)) { if (pl instanceof ServerPlayer sp) be.owner.check(sp); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        if (st.is(Reg.BAY.get())) {
            if (l.isClientSide) return ItemInteractionResult.SUCCESS;
            if (be.bays >= DockBlockEntity.BAYS) { pl.displayClientMessage(Component.translatable("message.exoarmors.fail.bays").withColor(0xFF6B5A), true); return ItemInteractionResult.CONSUME; }
            be.bays += 2; be.sync(); st.consume(1, pl);
            l.playSound(null, p, Reg.LOCK.get(), SoundSource.BLOCKS, 1, .8f);
            pl.displayClientMessage(Component.translatable("message.exoarmors.bays", be.bays).withColor(0x46D6C4), true);
            return ItemInteractionResult.CONSUME;
        }
        if (st.is(Reg.NANO_KIT.get()) && !nano) { if (pl instanceof ServerPlayer sp && evolve(l, p, be, sp)) st.consume(1, pl); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        if (st.getItem() instanceof NanoCoreItem) { if (pl instanceof ServerPlayer sp && be.owner.check(sp)) be.core(sp, st); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        if (st.is(Reg.SUITCASE.get())) { if (pl instanceof ServerPlayer sp && be.owner.check(sp) && be.unpack(sp, st)) st.shrink(1); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
        if (!(st.getItem() instanceof ExoArmorItem) || be.mode != 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (l.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!be.takes(st)) { pl.displayClientMessage(Component.translatable("message.exoarmors.fail.mk4_dock").withColor(0xFF6B5A), true); return ItemInteractionResult.CONSUME; }
        ItemStack one = st.copyWithCount(1);
        if (!be.store(one, be.selected)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        st.shrink(1); l.playSound(null, p, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, .8f, 1.2f);
        return ItemInteractionResult.CONSUME;
    }
    /** Kit MK3: troca a plataforma no lugar, levando vagas, armaduras, energia e dono. */
    public static boolean evolve(Level l, BlockPos p, DockBlockEntity be, ServerPlayer sp) {
        String no = !Research.unlocked(sp, ExoArmors.id("nano_theory")) ? "need_nano" : !be.owner.rules(sp) ? "not_yours" : be.mode != 0 ? "busy" : be.crate ? "crate_up" : null;
        if (no != null) { sp.displayClientMessage(Component.translatable("message.exoarmors.fail." + no).withColor(0xFF6B5A), true); return false; }
        net.minecraft.nbt.CompoundTag t = be.saveWithoutMetadata(l.registryAccess()); BlockState now = l.getBlockState(p);
        for (int i = 0; i < be.items.getSlots(); i++) be.items.setStackInSlot(i, ItemStack.EMPTY); be.bays = DockBlockEntity.START; // ja estao em t: nada cai no chao
        l.setBlock(p, Reg.NANO_DOCK.get().defaultBlockState().setValue(FACING, now.getValue(FACING)), 3); fill(l, p);
        if (l.getBlockEntity(p) instanceof DockBlockEntity d) { d.loadWithComponents(t, l.registryAccess()); d.sync(); }
        l.playSound(null, p, Reg.NANO.get(), SoundSource.BLOCKS, 1, .8f); Awards.give(sp, "nano_dock"); return true;
    }
    InteractionResult activate(Level l, BlockPos p, Player pl, boolean console) {
        if (pl instanceof ServerPlayer sp && l.getBlockEntity(p) instanceof DockBlockEntity be) {
            if (!be.owner.check(sp)) return InteractionResult.CONSUME;
            if (sp.isSecondaryUseActive()) { if (!be.absorb(sp)) link(sp, p, true); }
            else if (console) be.openScreen(sp);
            else if (be.crate) be.openCrate(sp);
            else if (be.over(sp)) be.start(sp);
            else be.openScreen(sp);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) { return insert(st, l, p, pl); }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) { return activate(l, p, pl, false); }
    @Override protected boolean hasAnalogOutputSignal(BlockState s) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) { return l.getBlockEntity(p) instanceof DockBlockEntity d ? d.signal() : 0; }
}

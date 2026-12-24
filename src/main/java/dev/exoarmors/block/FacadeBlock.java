package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.Reg;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.*;

/** Fachada: um bloco oco com a cara de outro. Sozinha serve de parede; num Cabo Exo, esconde o cabo sem desliga-lo. */
public class FacadeBlock extends Block implements EntityBlock {
    public static final MapCodec<FacadeBlock> CODEC = simpleCodec(FacadeBlock::new);
    public FacadeBlock(Properties p) { super(p); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new FacadeBlockEntity(p, s); }

    /** Serve de fachada qualquer bloco inteiro e desenhado por modelo comum. */
    public static boolean fits(ItemStack s) {
        if (!(s.getItem() instanceof BlockItem b) || b.getBlock() instanceof FacadeBlock) return false; BlockState k = b.getBlock().defaultBlockState();
        return k.getRenderShape() == RenderShape.MODEL && Block.isShapeFullBlock(k.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }
    /** O bloco copiado, virado como se tivesse sido posto ali; nulo se a fachada esta em branco. */
    static BlockState look(ItemStack st, UseOn c) {
        BlockState k = st.get(Reg.COVER.get()); if (k == null) return null; BlockState t = null;
        try { t = k.getBlock().getStateForPlacement(new BlockPlaceContext(c.player, c.hand, new ItemStack(k.getBlock()), c.hit)); } catch (RuntimeException e) { /* bloco que so aceita ser posto de verdade */ }
        return t == null || !t.is(k.getBlock()) ? k : t;
    }
    record UseOn(Player player, InteractionHand hand, BlockHitResult hit) {}
    static int opacity(BlockState s) { return s == null ? 0 : s.canOcclude() ? 2 : 1; }
    static ItemStack item(BlockState look) { ItemStack s = new ItemStack(Reg.FACADE.get()); if (look != null) s.set(Reg.COVER.get(), look.getBlock().defaultBlockState()); return s; }

    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack st) {
        if (l.getBlockEntity(p) instanceof FacadeBlockEntity f) { BlockState k = e instanceof Player o ? look(st, new UseOn(o, InteractionHand.MAIN_HAND, new BlockHitResult(p.getCenter(), Direction.UP, p, true))) : st.get(Reg.COVER.get()); f.set(k); }
    }
    @Override protected java.util.List<ItemStack> getDrops(BlockState s, net.minecraft.world.level.storage.loot.LootParams.Builder b) { return java.util.List.of(item(b.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY) instanceof FacadeBlockEntity f ? f.look : null)); }
    @Override public ItemStack getCloneItemStack(BlockState s, HitResult h, LevelReader l, BlockPos p, Player pl) { return item(l.getBlockEntity(p) instanceof FacadeBlockEntity f ? f.look : null); }
    @Override public SoundType getSoundType(BlockState s, LevelReader l, BlockPos p, net.minecraft.world.entity.Entity e) { return l.getBlockEntity(p) instanceof FacadeBlockEntity f && f.look != null ? f.look.getSoundType() : super.getSoundType(s, l, p, e); }
    /** Um cabo passado por dentro da fachada ja posta. */
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (!st.is(Reg.CABLE.get().asItem()) || !pl.mayBuild() || !(l.getBlockEntity(p) instanceof FacadeBlockEntity f)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; if (l.isClientSide) return ItemInteractionResult.SUCCESS;
        BlockState look = f.look; l.setBlock(p, Reg.CABLE.get().defaultBlockState(), 3); CableBlock.refresh(l, p); if (l.getBlockEntity(p) instanceof CableBlockEntity c) c.cover(look); st.consume(1, pl); l.playSound(null, p, SoundType.COPPER.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1); return ItemInteractionResult.CONSUME;
    }
}

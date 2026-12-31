package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.*;
import dev.exoarmors.data.Research;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

public class GeneratorBlock extends MachineBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final MapCodec<GeneratorBlock> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(propertiesCodec(), com.mojang.serialization.Codec.intRange(1, 4).fieldOf("tier").forGetter(b -> b.tier)).apply(i, GeneratorBlock::new));
    private static final int[] PACE = {1, 3, 6, 12}; public final int tier;
    static int tier(BlockState s) { return s.getBlock() instanceof GeneratorBlock g ? g.tier : 1; }
    /** Ticks de queima gastos por tick; a energia por combustivel cresce menos que a potencia. */
    static int pace(int tier) { return PACE[tier - 1]; }
    /** Quanto o mesmo combustivel rende a mais que no MK1. */
    public String yield() { double y = (double) ExoConfig.get(ExoConfig.GENERATOR_RATES[tier - 1]) / pace(tier) / ExoConfig.get(ExoConfig.GENERATOR_RATE); return String.format("%.1f", y); }
    /** Base, fornalha com dinamo, caldeira, chamine, volante e as duas tomadas; medidas de tools/generator.py. */
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][4];
    static {
        double[][][] all = {{{1, 0, 1, 15, 1.7, 15}, {2, 1.7, 1, 12, 6.9, 14.5}, {3.3, 5.9, 1.5, 10.7, 13, 14.3}, {5, 13, 6, 9, 15.8, 13.6}, {12, 1.7, 1.3, 15.8, 9.9, 13.9}, {6, 6, 14, 10, 10, 16}, {0, 6, 6, 4, 10, 10}},
            {{1, 0, 1, 15, 1.8, 15}, {2.3, 1.8, 1.9, 13.7, 6.3, 14.1}, {3.9, 5.7, 1.5, 12.1, 13.9, 14.1}, {5.2, 13, 5.5, 10.8, 14.8, 10.6}, {6, 6, 14, 10, 10, 16}, {0, 6, 6, 4.5, 10, 10}, {11.5, 6, 6, 16, 10, 10}},
            {{1, 0, 1, 15, 2.2, 15}, {1.8, 2.2, 1.8, 14.2, 13.6, 14.2}, {1.2, 13.6, 1.2, 14.8, 15.8, 14.8}, {6, 6, 14, 10, 10, 16}, {0, 6, 6, 2, 10, 10}, {14, 6, 6, 16, 10, 10}},
            {{.9, 0, .9, 15.1, 1.5, 15.1}, {1.2, 1.5, 1.2, 14.8, 13.4, 14.8}, {6, 6, 14.5, 10, 10, 16}, {0, 6, 6, 1.5, 10, 10}, {14.5, 6, 6, 16, 10, 10}}};
        for (int t = 0; t < 4; t++) for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty(); for (double[] q : all[t]) s = Shapes.or(s, switch (d) { case SOUTH -> box(16 - q[3], q[1], 16 - q[5], 16 - q[0], q[4], 16 - q[2]); case EAST -> box(16 - q[5], q[1], q[0], 16 - q[2], q[4], q[3]); case WEST -> box(q[2], q[1], 16 - q[3], q[5], q[4], 16 - q[0]); default -> box(q[0], q[1], q[2], q[3], q[4], q[5]); });
            SHAPES[t][d.get2DDataValue()] = s.optimize();
        }
    }
    public GeneratorBlock(Properties p, int tier) { super(p); this.tier = tier; registerDefaultState(defaultBlockState().setValue(LIT, false)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(LIT); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[tier - 1][s.getValue(FACING).get2DDataValue()]; }
    /** Tochas, placas e alavancas continuam presas nele, como quando o modelo ocupava o bloco inteiro. */
    @Override protected VoxelShape getBlockSupportShape(BlockState s, BlockGetter l, BlockPos p) { return Shapes.block(); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new GeneratorBlockEntity(p, s); }
    @Override protected IItemHandler drops(BlockEntity be) { GeneratorBlockEntity g = (GeneratorBlockEntity) be; return new CombinedInvWrapper(g.items, g.cell, g.mods); }
    @Override protected void neighborChanged(BlockState s, Level l, BlockPos p, Block b, BlockPos from, boolean moved) { super.neighborChanged(s, l, p, b, from, moved); if (l.getBlockEntity(p) instanceof GeneratorBlockEntity g) g.look(); }
    @Override protected boolean hasAnalogOutputSignal(BlockState s) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) { return l.getBlockEntity(p) instanceof GeneratorBlockEntity g ? g.signal() : 0; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return createTickerHelper(t, Reg.GENERATOR_BE.get(), l.isClientSide ? (lv, p, st, be) -> be.animate() : (lv, p, st, be) -> be.tick());
    }
    /** Kit de Melhoria: troca o gerador pelo do nivel seguinte, no lugar. */
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        int to = st.is(Reg.GENERATOR_KIT2.get()) ? 2 : st.is(Reg.GENERATOR_KIT3.get()) ? 3 : st.is(Reg.GENERATOR_KIT4.get()) ? 4 : 0; if (to == 0 || !(l.getBlockEntity(p) instanceof GeneratorBlockEntity g)) return super.useItemOn(st, s, l, p, pl, h, r); if (!(pl instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        String need = to == 2 ? "ion" : to == 3 ? "swarm" : "nano"; Component no = to != tier + 1 ? Component.translatable("message.exoarmors.fail.generator_kit", Reg.GENERATORS.get(to - 2).get().getName()) : !Research.unlocked(sp, ExoArmors.id(need + "_theory")) ? Component.translatable("message.exoarmors.fail.need_" + need) : null;
        if (no != null) { sp.displayClientMessage(no.copy().withColor(0xFF6B5A), true); return ItemInteractionResult.CONSUME; }
        var data = g.empty(); l.setBlock(p, Reg.GENERATORS.get(to - 1).get().defaultBlockState().setValue(FACING, s.getValue(FACING)).setValue(LIT, s.getValue(LIT)), 3); if (l.getBlockEntity(p) instanceof GeneratorBlockEntity n) { n.loadWithComponents(data, l.registryAccess()); n.setChanged(); l.sendBlockUpdated(p, n.getBlockState(), n.getBlockState(), 2); }
        st.consume(1, pl); l.playSound(null, p, to == 4 ? Reg.NANO.get() : Reg.SERVO_SOUND.get(), SoundSource.BLOCKS, 1, .9f); if (to == 4) Awards.give(sp, "generator4"); return ItemInteractionResult.CONSUME;
    }
    /** Zumbido dos niveis sem vapor; cada sopro do som emenda no seguinte. */
    static void hum(Level l, BlockPos p, int tier, float speed) { l.playLocalSound(p.getX() + .5, p.getY() + .5, p.getZ() + .5, Reg.GENERATOR_HUM.get(), SoundSource.BLOCKS, .22f * speed, tier == 2 ? 1.12f : tier == 3 ? .84f : 1.4f, false); }
    /** Fumaca pela chamine e o sopro do cilindro, no ritmo do volante. */
    static void puff(Level l, BlockPos p, BlockState s, float speed, boolean thick) {
        Direction f = s.getValue(FACING), r = f.getClockWise(); if (tier(s) == 2) { if (thick) l.addParticle(ParticleTypes.SMOKE, p.getX() + .5, p.getY() + .95, p.getZ() + .5, 0, .03, 0); return; } double back = 3.6 / 16, side = -1 / 16., x = p.getX() + .5 - f.getStepX() * back + r.getStepX() * side, z = p.getZ() + .5 - f.getStepZ() * back + r.getStepZ() * side;
        l.addParticle(thick ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SMOKE, x, p.getY() + 1, z, 0, .035 + l.random.nextFloat() * .01, 0);
        l.playLocalSound(p.getX() + .5, p.getY() + .5, p.getZ() + .5, Reg.GENERATOR_CHUG.get(), SoundSource.BLOCKS, .3f * speed, .94f + l.random.nextFloat() * .12f, false);
    }
}

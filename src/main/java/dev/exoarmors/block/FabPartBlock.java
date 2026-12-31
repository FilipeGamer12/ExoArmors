package dev.exoarmors.block;

import dev.exoarmors.Reg;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Uma das 35 partes da estacao em volta do centro. cell = andar * 9 + linha * 3 + coluna. */
public class FabPartBlock extends Block implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, FabBlock.CELLS - 1);
    /** O modelo em caixas, em pixels a partir do centro do piso: {x0, y0, z0, x1, y1, z1}. As mesmas medidas de tools/machines.py. */
    private static final List<double[]> BODY = new ArrayList<>(); static final VoxelShape[] SHAPES = new VoxelShape[FabBlock.CELLS]; private static final VoxelShape[] WHOLE = new VoxelShape[4], FRONT = new VoxelShape[4];
    /** Octogono: duas caixas em cruz e um bloco em cada canto. */
    private static void octo(double y0, double y1, double r, double c) { double in = r - c, m = r - c / 2, k = c / 4; BODY.add(new double[]{-r, y0, -in, r, y1, in}); BODY.add(new double[]{-in, y0, -r, in, y1, r}); for (int x = -1; x < 2; x += 2) for (int z = -1; z < 2; z += 2) BODY.add(new double[]{x * m - k, y0, z * m - k, x * m + k, y1, z * m + k}); }
    private static double[] console(Direction d) { int x = d.getStepX(), z = d.getStepZ(); return new double[]{x == 0 ? -5 : x > 0 ? 22 : -23.9, 8, z == 0 ? -5 : z > 0 ? 22 : -23.9, x == 0 ? 5 : x > 0 ? 23.9 : -22, 15, z == 0 ? 5 : z > 0 ? 23.9 : -22}; }
    private static VoxelShape cut(double[] b, int i) { double ox = (i % 3 - 1) * 16 - 8, oy = i / 9 * 16, oz = (i / 3 % 3 - 1) * 16 - 8, x0 = Math.max(0, b[0] - ox), y0 = Math.max(0, b[1] - oy), z0 = Math.max(0, b[2] - oz), x1 = Math.min(16, b[3] - ox), y1 = Math.min(16, b[4] - oy), z1 = Math.min(16, b[5] - oz); return x1 - x0 < .05 || y1 - y0 < .05 || z1 - z0 < .05 ? Shapes.empty() : box(x0, y0, z0, x1, y1, z1); }
    /** A maquina inteira, a partir do canto do bloco central, para o contorno de quem aponta para ela. */
    public static VoxelShape whole(Direction d) { int k = d.get2DDataValue(); if (WHOLE[k] == null) { VoxelShape s = Shapes.empty(); List<double[]> l = new ArrayList<>(BODY); l.add(console(d)); for (double[] b : l) s = Shapes.joinUnoptimized(s, Shapes.create(b[0] / 16 + .5, b[1] / 16, b[2] / 16 + .5, b[3] / 16 + .5, b[4] / 16, b[5] / 16 + .5), BooleanOp.OR); WHOLE[k] = s.optimize(); } return WHOLE[k]; }
    /** So a base e o teto tem tomada para cabos; o meio e vidro. */
    public static boolean port(BlockState s) { return s.getBlock() instanceof FabPartBlock && (s.getValue(CELL) < 9 || s.getValue(CELL) >= 27); }
    static {
        octo(0, 3, 23.8, 9); octo(3, 8, 22.6, 9); octo(8, 8.8, 20.6, 8); BODY.add(new double[]{-11, 8.8, -11, 11, 9.7, 11}); // base e plataforma
        for (int x = -1; x < 2; x += 2) for (int z = -1; z < 2; z += 2) BODY.add(new double[]{x * 17.4 - 1.5, 8, z * 17.4 - 1.5, x * 17.4 + 1.5, 55, z * 17.4 + 1.5}); // colunas
        for (int k = -1; k < 2; k += 2) { BODY.add(new double[]{-15.9, 8, k * 19 - .3, 15.9, 55, k * 19 + .3}); BODY.add(new double[]{k * 19 - .3, 8, -15.9, k * 19 + .3, 55, 15.9}); } // vidros
        octo(54, 55, 20.6, 8); octo(55, 61, 23.2, 9); octo(61, 64, 21.5, 9); // teto
        for (int i = 0; i < SHAPES.length; i++) { VoxelShape s = Shapes.empty(); for (double[] b : BODY) s = Shapes.joinUnoptimized(s, cut(b, i), BooleanOp.OR); SHAPES[i] = s.optimize(); }
    }
    public FabPartBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(CELL, 0)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(CELL); }
    public static BlockPos center(BlockState s, BlockPos p) { int i = s.getValue(CELL); return p.offset(1 - i % 3, -(i / 9), 1 - i / 3 % 3); }
    @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PartBlockEntity(p, s); } // o vidro tambem: o Jade so le a energia de quem tem uma
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; } // so o vidro, e so com shaders (GlassModel)
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        int i = s.getValue(CELL); if (i > 8 || i % 2 == 0) return SHAPES[i]; BlockState m = l.getBlockState(center(s, p)); if (!(m.getBlock() instanceof FabBlock)) return SHAPES[i]; // o painel fica no meio da frente
        Direction d = m.getValue(MachineBlock.FACING); if (i != FabBlock.MID + d.getStepX() + 3 * d.getStepZ()) return SHAPES[i]; int k = d.get2DDataValue(); if (FRONT[k] == null) FRONT[k] = Shapes.or(SHAPES[i], cut(console(d), i)); return FRONT[k];
    }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override public ItemStack getCloneItemStack(LevelReader l, BlockPos p, BlockState s) { return new ItemStack(Reg.FAB.get()); }
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) { BlockPos c = center(s, p); return l.getBlockState(c).getBlock() instanceof FabBlock f ? f.use(st, l, c, pl) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) { BlockPos c = center(s, p); return l.getBlockState(c).getBlock() instanceof FabBlock f ? f.status(l, c, pl) : InteractionResult.PASS; }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { BlockPos c = center(s, p); if (!l.isClientSide && l.getBlockState(c).getBlock() instanceof FabBlock) l.destroyBlock(c, !pl.isCreative() && pl.hasCorrectToolForDrops(s), pl); return super.playerWillDestroy(l, p, s, pl); }
    @Override protected void tick(BlockState s, net.minecraft.server.level.ServerLevel l, BlockPos p, net.minecraft.util.RandomSource r) { Moved.orphan(s, l, p); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) { BlockPos c = center(s, p); if (!moved && !s.is(n.getBlock()) && !l.isClientSide && l.getBlockState(c).getBlock() instanceof FabBlock) l.destroyBlock(c, true); super.onRemove(s, l, p, n, moved); }
}

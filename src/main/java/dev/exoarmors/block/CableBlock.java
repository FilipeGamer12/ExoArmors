package dev.exoarmors.block;

import com.mojang.serialization.MapCodec;
import dev.exoarmors.Reg;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Cabo Exo: liga a bancada as docas e leva energia entre elas e qualquer maquina encostada; quem reparte e a ExoGrid. A Chave Exo muda o que cada lado faz. */
public class CableBlock extends PipeBlock implements EntityBlock {
    public static final MapCodec<CableBlock> CODEC = simpleCodec(CableBlock::new);
    /** O que um lado faz: aceita e entrega energia sozinho, esta desligado, so puxa do vizinho ou so entrega a ele. */
    public static final int AUTO = 0, CUT = 1, PULL = 2, PUSH = 3; public static final String[] MODES = {"auto", "cut", "pull", "push"};
    /** Fachada por cima: 0 nenhuma, 1 vazada (vidro), 2 opaca. */
    public static final IntegerProperty COVER = IntegerProperty.create("cover", 0, 2);
    public static final TagKey<Item> WRENCHES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    public CableBlock(Properties p) {
        super(.15625f, p); BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) s = s.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        registerDefaultState(s.setValue(COVER, 0));
    }
    @Override protected MapCodec<? extends PipeBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, COVER); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(COVER) > 0 ? Shapes.block() : super.getShape(s, l, p, c); }
    @Override protected int getLightBlock(BlockState s, BlockGetter l, BlockPos p) { return s.getValue(COVER) == 2 ? 15 : 0; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return s.getValue(COVER) < 2; }
    @Override public SoundType getSoundType(BlockState s, LevelReader l, BlockPos p, net.minecraft.world.entity.Entity e) { return l.getBlockEntity(p) instanceof CableBlockEntity c && c.look != null ? c.look.getSoundType() : super.getSoundType(s, l, p, e); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new CableBlockEntity(p, s); }

    public static int mode(BlockGetter l, BlockPos p, Direction d) { return l.getBlockEntity(p) instanceof CableBlockEntity c ? c.mode(d) : AUTO; }
    /** Passa algo entre este cabo e o vizinho daquele lado? */
    static boolean cut(BlockGetter l, BlockPos p, Direction d) { return l.getBlockState(p).getBlock() instanceof CableBlock && mode(l, p, d) == CUT; }
    private static boolean own(BlockState s) { return s.getBlock() instanceof MachineBlock && !(s.getBlock() instanceof GeneratorBlock) || s.getBlock() instanceof DockPartBlock || FabPartBlock.port(s) || s.is(ExoNet.LINKABLE); }
    private static boolean connects(LevelReader l, BlockPos p, Direction d, BlockState s) {
        BlockPos n = p.relative(d); if (mode(l, p, d) == CUT || cut(l, n, d.getOpposite())) return false;
        if (s.getBlock() instanceof CableBlock || s.getBlock() instanceof MachineBlock || s.getBlock() instanceof DockPartBlock || FabPartBlock.port(s) || s.is(ExoNet.LINKABLE) || ExoNet.conduit(l, n, d.getOpposite())) return true;
        return l instanceof Level v && !s.isAir() && v.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite()) != null;
    }
    static boolean joins(LevelReader l, BlockPos p, Direction d) { return connects(l, p, d, l.getBlockState(p.relative(d))); }
    private static BlockState shape(LevelReader l, BlockPos p, BlockState s) {
        for (Direction d : Direction.values()) s = s.setValue(PROPERTY_BY_DIRECTION.get(d), connects(l, p, d, l.getBlockState(p.relative(d))));
        return s;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return shape(c.getLevel(), c.getClickedPos(), defaultBlockState()); }
    @Override protected BlockState updateShape(BlockState s, Direction d, BlockState ns, LevelAccessor l, BlockPos p, BlockPos np) { return s.setValue(PROPERTY_BY_DIRECTION.get(d), connects(l, p, d, ns)); }
    @Override protected void neighborChanged(BlockState s, Level l, BlockPos p, Block b, BlockPos from, boolean moved) { if (!l.isClientSide) refresh(l, p); }
    static void refresh(Level l, BlockPos p) { BlockState s = l.getBlockState(p); if (!(s.getBlock() instanceof CableBlock)) return; BlockState n = shape(l, p, s); if (n != s) l.setBlock(p, n, 2); }
    @Override protected void onPlace(BlockState s, Level l, BlockPos p, BlockState o, boolean moved) { super.onPlace(s, l, p, o, moved); if (!o.is(this) || o.setValue(COVER, s.getValue(COVER)) != s) ExoNet.cable(l, p); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) { if (!moved && !s.is(n.getBlock()) && !l.isClientSide && l.getBlockEntity(p) instanceof CableBlockEntity c && c.look != null) popResource(l, p, FacadeBlock.item(c.look)); super.onRemove(s, l, p, n, moved); if (!s.is(n.getBlock())) ExoNet.cable(l, p); }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType t) { return false; }

    // ------------------------------------------------------------------ chave
    /** O braco apontado; no miolo, o lado da face clicada. */
    public static Direction side(BlockPos p, BlockHitResult h) {
        Vec3 v = h.getLocation().subtract(p.getCenter()); double x = Math.abs(v.x), y = Math.abs(v.y), z = Math.abs(v.z), m = Math.max(x, Math.max(y, z)); if (m < .19) return h.getDirection();
        return m == x ? v.x > 0 ? Direction.EAST : Direction.WEST : m == y ? v.y > 0 ? Direction.UP : Direction.DOWN : v.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }
    /** Proximo modo daquele lado. Entre cabos e maquinas do mod so existe ligado e desligado: a energia ja se reparte sozinha. */
    public static int cycle(Level l, BlockPos p, Direction d) {
        if (!(l.getBlockEntity(p) instanceof CableBlockEntity c)) return AUTO; BlockPos n = p.relative(d); BlockState s = l.getBlockState(n); int now = c.mode(d), next;
        if (s.getBlock() instanceof CableBlock) { boolean off = now == CUT || cut(l, n, d.getOpposite()); next = off ? AUTO : CUT; if (off && l.getBlockEntity(n) instanceof CableBlockEntity k) k.mode(d.getOpposite(), AUTO); }
        else { boolean port = !own(s) && !ExoNet.conduit(l, n, d.getOpposite()) && l.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite()) != null; next = port ? switch (now) { case AUTO -> PULL; case PULL -> PUSH; case PUSH -> CUT; default -> AUTO; } : now == CUT ? AUTO : CUT; }
        c.mode(d, next); refresh(l, p); refresh(l, n); return next;
    }
    /** De maos vazias, um clique conta como vai a rede. */
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) {
        if (!pl.getMainHandItem().isEmpty() || !pl.getOffhandItem().isEmpty() || pl.isSecondaryUseActive()) return InteractionResult.PASS; if (!(l instanceof net.minecraft.server.level.ServerLevel v)) return InteractionResult.SUCCESS; ExoGrid g = ExoGrid.of(v, p); if (g == null) return InteractionResult.PASS;
        pl.displayClientMessage(Component.translatable("cable.exoarmors.net", n(g.cables()), n(g.links()), n(g.inflow()), n(g.outflow()), Math.round(100.0 * g.stored() / Math.max(1, g.capacity()))).withColor(0x46D6C4), true); return InteractionResult.CONSUME;
    }
    private static String n(long v) { return String.format("%,d", v); }
    @Override protected ItemInteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (st.is(Reg.FACADE.get().asItem()) && l.getBlockEntity(p) instanceof CableBlockEntity c && pl.mayBuild()) {
            BlockState k = FacadeBlock.look(st, new FacadeBlock.UseOn(pl, h, r)); if (k == null) { if (!l.isClientSide) pl.displayClientMessage(Component.translatable("message.exoarmors.fail.facade_blank").withColor(0xFF6B5A), true); return ItemInteractionResult.sidedSuccess(l.isClientSide); }
            if (c.look != null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; if (l.isClientSide) return ItemInteractionResult.SUCCESS;
            c.cover(k); st.consume(1, pl); l.playSound(null, p, k.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 1); return ItemInteractionResult.CONSUME;
        }
        if (!st.is(WRENCHES) || pl.isSecondaryUseActive()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; if (l.isClientSide) return ItemInteractionResult.SUCCESS;
        Direction d = side(p, r); int m = cycle(l, p, d); l.playSound(null, p, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, .8f, 1.1f + m * .15f);
        pl.displayClientMessage(Component.translatable("cable.exoarmors.set", Component.translatable("cable.exoarmors.side." + d.getName()), Component.translatable("cable.exoarmors." + MODES[m])).withColor(new int[]{0x46D6C4, 0x9AA8B6, 0x5AB8FF, 0xFFA04A}[m]), true); return ItemInteractionResult.CONSUME;
    }
}

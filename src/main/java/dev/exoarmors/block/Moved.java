package dev.exoarmors.block;

import dev.exoarmors.ExoArmors;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Maquinas levadas inteiras para outro lugar, com tudo dentro: um navio do Create Aeronautics que monta ou desmonta, um trem do Create. Os vinculos vao atras. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class Moved extends SavedData {
    private static final int KEEP = 1024; private final LinkedHashMap<GlobalPos, GlobalPos> to = new LinkedHashMap<>(); /** Erguidas do chao e ainda sem pouso: num trem, num rolamento. */ private final LinkedHashSet<GlobalPos> up = new LinkedHashSet<>();
    private static Moved get(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Moved::new, (t, r) -> load(t)), "exoarmors_moved"); }

    /** Levaram a maquina com tudo dentro. Ate ela assentar em algum lugar, quem tem vinculo com ela espera. */
    static void lift(Level l, BlockPos p) { if (!(l instanceof ServerLevel s)) return; Moved m = get(s.getServer()); m.up.add(GlobalPos.of(l.dimension(), p.immutable())); while (m.up.size() > KEEP) m.up.remove(m.up.iterator().next()); m.setDirty(); }
    public static boolean lifted(MinecraftServer s, GlobalPos g) { return get(s).up.contains(g); }
    /** Por que esta maquina nao responde agora, ou nulo. */
    public static String why(MinecraftServer s, GlobalPos g) { return lifted(s, g) ? "dock_moving" : dev.exoarmors.compat.Ships.away(s.getLevel(g.dimension()), g.pos()) ? "ship_away" : null; }
    /** Primeiro tick de uma maquina. was: onde ela estava quando foi salva. Devolve onde ela esta. */
    static GlobalPos arrive(BlockEntity be, GlobalPos was) {
        ServerLevel l = (ServerLevel) be.getLevel(); GlobalPos here = GlobalPos.of(l.dimension(), be.getBlockPos().immutable()); Moved m = get(l.getServer()); if (m.up.remove(here) | was != null && m.up.remove(was)) m.setDirty(); if (here.equals(was)) return here; be.setChanged(); if (was == null) return here;
        ServerLevel old = l.getServer().getLevel(was.dimension()); BlockEntity left = old == null ? null : old.getBlockEntity(was.pos()); if (left != null && left.getType() == be.getType()) return here; // e uma copia: a original continua la
        m.move(l.getServer(), was, here); if (be instanceof ServerBlockEntity) ServerData.get(l.getServer()).remove(was); return here;
    }
    private void move(MinecraftServer s, GlobalPos from, GlobalPos here) {
        to.replaceAll((a, b) -> b.equals(from) ? here : b); to.remove(here); to.put(from, here); to.entrySet().removeIf(e -> e.getKey().equals(e.getValue())); while (to.size() > KEEP) to.remove(to.keySet().iterator().next()); setDirty();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) follow(p);
    }
    /** Onde esta agora a maquina que estava neste ponto. */
    public static GlobalPos now(MinecraftServer s, GlobalPos g) { return g == null ? null : get(s).to.getOrDefault(g, g); }
    private void follow(ServerPlayer p) {
        dev.exoarmors.item.CommunicatorItem.follow(p);
        List<GlobalPos> l = Research.of(p).docks; boolean any = false; for (int i = 0; i < l.size(); i++) { GlobalPos g = to.get(l.get(i)); if (g != null) { l.set(i, g); any = true; } } if (any) { List<GlobalPos> one = new ArrayList<>(new LinkedHashSet<>(l)); l.clear(); l.addAll(one); Net.syncData(p); }
    }
    @SubscribeEvent static void joined(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) get(p.server).follow(p); }

    // ------------------------------------------------------------------ maquinas de varios blocos
    /** O bloco principal da maquina a que este pertence, ou nulo se ela for de um bloco so. */
    public static BlockPos root(BlockState s, BlockPos p) {
        return switch (s.getBlock()) { case DockBlock b -> p; case DockPartBlock b -> DockPartBlock.center(s, p); case BenchBlock b -> BenchBlock.base(s, p); case RackBlock b -> RackBlock.base(s, p); case ServerBlock b -> ServerBlock.base(s, p); case FabBlock b -> p; case FabPartBlock b -> FabPartBlock.center(s, p); default -> null; };
    }
    /** Dois blocos vizinhos sao da mesma maquina: quem leva um leva o outro. */
    public static boolean together(BlockGetter l, BlockPos a, BlockPos b) { BlockPos r = root(l.getBlockState(a), a); return r != null && r.equals(root(l.getBlockState(b), b)) && l.getBlockState(r).getBlock() instanceof MachineBlock; }
    /** Levaram so um pedaco: o que ficou sem o bloco principal desaparece. */
    static void orphans(Level l, BlockPos around, int up) { if (l.isClientSide) return; for (BlockPos q : BlockPos.betweenClosed(around.offset(-1, 0, -1), around.offset(1, up, 1))) if (root(l.getBlockState(q), q) != null) l.scheduleTick(q.immutable(), l.getBlockState(q).getBlock(), 3); }
    static void orphan(BlockState s, ServerLevel l, BlockPos p) { BlockPos r = root(s, p); if (r != null && !r.equals(p) && !together(l, p, r)) l.removeBlock(p, false); }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag l = new ListTag(); to.forEach((a, b) -> { CompoundTag c = new CompoundTag(); c.put("from", write(a)); c.put("to", write(b)); l.add(c); }); t.put("moved", l); ListTag u = new ListTag(); up.forEach(a -> u.add(write(a))); t.put("up", u); return t;
    }
    private static Moved load(CompoundTag t) { Moved m = new Moved(); for (Tag q : t.getList("moved", Tag.TAG_COMPOUND)) { GlobalPos a = read(((CompoundTag) q).get("from")), b = read(((CompoundTag) q).get("to")); if (a != null && b != null) m.to.put(a, b); } for (Tag q : t.getList("up", Tag.TAG_COMPOUND)) { GlobalPos a = read(q); if (a != null) m.up.add(a); } return m; }
    static Tag write(GlobalPos g) { return GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, g).getOrThrow(); }
    static GlobalPos read(Tag t) { return t == null ? null : GlobalPos.CODEC.parse(NbtOps.INSTANCE, t).result().orElse(null); }
}

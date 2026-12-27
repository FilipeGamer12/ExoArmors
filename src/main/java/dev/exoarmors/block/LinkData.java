package dev.exoarmors.block;

import dev.exoarmors.*;
import dev.exoarmors.net.Net;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Cabos de outros mods que receberam um acoplador, por dimensao. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class LinkData extends SavedData {
    private final LongLinkedOpenHashSet ports = new LongLinkedOpenHashSet();
    public static LinkData get(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new Factory<>(LinkData::new, (t, r) -> { LinkData d = new LinkData(); for (long p : t.getLongArray("ports")) d.ports.add(p); return d; }), "exoarmors_links"); }
    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) { t.putLongArray("ports", ports.toLongArray()); return t; }

    public boolean has(BlockPos p) { return ports.contains(p.asLong()); }
    public List<BlockPos> all() { List<BlockPos> l = new ArrayList<>(); for (long p : ports) l.add(BlockPos.of(p)); return l; }
    public void set(ServerLevel l, BlockPos p, boolean on) {
        if (on ? !ports.add(p.asLong()) : !ports.remove(p.asLong())) return;
        setDirty(); ExoNet.cable(l, p); for (ServerPlayer q : l.players()) Net.sendLinks(q);
    }
    @SubscribeEvent static void tick(LevelTickEvent.Post e) { // o cabo foi quebrado: devolve o acoplador
        if (!(e.getLevel() instanceof ServerLevel l) || l.getGameTime() % 10 != 0) return;
        LinkData d = get(l); if (d.ports.isEmpty()) return;
        for (BlockPos p : d.all()) if (l.isLoaded(p) && !l.getBlockState(p).is(ExoNet.LINKABLE)) { d.set(l, p, false); Block.popResource(l, p, new ItemStack(Reg.COUPLER.get())); }
    }
    @SubscribeEvent static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) Net.sendLinks(p); }
    @SubscribeEvent static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) Net.sendLinks(p); }
    @SubscribeEvent static void respawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) Net.sendLinks(p); }
}

package dev.exoarmors.compat;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Identidade da rede (AE2, Refined Storage ou XNet) a que um cabo pertence; dois cabos da mesma rede devolvem o mesmo objeto. */
public final class ForeignNet {
    public static Object of(ServerLevel l, BlockPos p) {
        Object n = ModList.get().isLoaded("ae2") ? Ae.net(l, p) : null;
        if (n == null && ModList.get().isLoaded("refinedstorage")) n = Rs.net(l, p);
        return n == null && ModList.get().isLoaded("xnet") ? Xn.net(l, p) : n;
    }
    static Object ae(ServerLevel l, BlockPos p) { return Ae.net(l, p); }
    static Object rs(ServerLevel l, BlockPos p) { return Rs.net(l, p); }
    private static final class Ae {
        static Object net(ServerLevel l, BlockPos p) {
            var h = l.getCapability(appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST, p, null);
            if (h != null) for (Direction d : Direction.values()) { var n = h.getGridNode(d); if (n != null && n.getGrid() != null) return n.getGrid(); }
            return null;
        }
    }
    private static final class Rs {
        static Object net(ServerLevel l, BlockPos p) {
            var c = com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability();
            for (Direction d : Direction.values()) { var h = l.getCapability(c, p, d); if (h != null) for (var k : h.getContainers()) if (k.getNode().getNetwork() != null) return k.getNode().getNetwork(); }
            return null;
        }
    }
    private static final class Xn {
        /** Os controladores que alcancam este cabo: dois cabos da mesma cor e rede tem o mesmo conjunto. Sem controlador, a rede do XNet nao existe. */
        static Object net(ServerLevel l, BlockPos p) { var n = mcjty.xnet.multiblock.XNetBlobData.get(l).getWorldBlob(l).getNetworksAt(p); return n.isEmpty() ? null : java.util.Set.copyOf(n); }
    }
    private ForeignNet() {}
}

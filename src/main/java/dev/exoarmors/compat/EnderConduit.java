package dev.exoarmors.compat;

import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.*;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;
import com.enderio.enderio.api.conduits.connection.*;
import com.enderio.enderio.api.conduits.connection.config.*;
import com.enderio.enderio.api.conduits.network.ConduitNetwork;
import com.enderio.enderio.api.conduits.network.node.ConduitNode;
import com.enderio.enderio.api.conduits.ticker.ConduitTickerBase;
import com.enderio.enderio.api.io.RedstoneControl;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.*;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exocabo no padrao do Ender IO: divide o bloco com os outros condutos e faz o que o Cabo Exo faz, ligar bancada, docas e energia. */
public final class EnderConduit {
    static final DeferredRegister<ConduitType<?, ?>> TYPES = DeferredRegister.create(EnderIORegistries.Keys.CONDUIT_TYPE, ExoArmors.ID);
    static final DeferredRegister<ConnectionConfigType<?>> SIDES = DeferredRegister.create(EnderIORegistries.Keys.CONDUIT_CONNECTION_CONFIG_TYPE, ExoArmors.ID);
    public static final Supplier<ConduitType<Exo, Side>> EXO = TYPES.register("exo", () -> ConduitType.builder(Exo.CODEC, Side.TYPE).exposeCapability(Capabilities.EnergyStorage.BLOCK).doesRequireNetworkCaches().ticker(new Ticker(), 1).build());

    static void register(IEventBus bus) {
        SIDES.register("exo", () -> Side.TYPE); TYPES.register(bus); SIDES.register(bus); ExoNet.conduits = new Net();
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) EnderConduitScreen.register(bus);
    }

    /** O que um lado faz. Nas maquinas do mod basta estar ligado; nos outros blocos, extrair traz energia para a rede e inserir manda para fora o que sobrar. */
    public record Side(boolean isInsert, boolean isExtract, RedstoneControl control, DyeColor channel) implements IOConnectionConfig, RedstoneSensitiveConnectionConfig {
        static final Side DEFAULT = new Side(true, true, RedstoneControl.ALWAYS_ACTIVE, DyeColor.RED);
        static final MapCodec<Side> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.BOOL.fieldOf("insert").forGetter(Side::isInsert), Codec.BOOL.fieldOf("extract").forGetter(Side::isExtract), RedstoneControl.CODEC.fieldOf("redstone").forGetter(Side::control), DyeColor.CODEC.fieldOf("channel").forGetter(Side::channel)).apply(i, Side::new));
        static final StreamCodec<io.netty.buffer.ByteBuf, Side> STREAM = StreamCodec.composite(ByteBufCodecs.BOOL, Side::isInsert, ByteBufCodecs.BOOL, Side::isExtract, RedstoneControl.STREAM_CODEC, Side::control, DyeColor.STREAM_CODEC, Side::channel, Side::new);
        public static final ConnectionConfigType<Side> TYPE = new ConnectionConfigType<>(CODEC, STREAM.cast(), () -> DEFAULT);
        @Override public ConnectionConfigType<?> type() { return TYPE; }
        @Override public ConnectionConfig reconnected() { return new Side(true, true, control, channel); }
        @Override public ConnectionConfig disconnected() { return new Side(false, false, control, channel); }
        @Override public DyeColor insertChannel() { return DyeColor.CYAN; }
        @Override public DyeColor extractChannel() { return DyeColor.CYAN; }
        @Override public boolean canExtract(ConduitRedstoneSignalAware s) { return isExtract && (!control.isRedstoneSensitive() ? control == RedstoneControl.ALWAYS_ACTIVE : control.isActive(s.hasRedstoneSignal(channel))); }
        @Override public List<DyeColor> getRedstoneSignalColors() { return control.isRedstoneSensitive() ? List.of(channel) : List.of(); }
        Side insert(boolean v) { return new Side(v, isExtract, control, channel); }
        Side extract(boolean v) { return new Side(isInsert, v, control, channel); }
        Side control(RedstoneControl v) { return new Side(isInsert, isExtract, v, channel); }
        Side channel(DyeColor v) { return new Side(isInsert, isExtract, control, v); }
    }

    public record Exo(ResourceLocation texture, Component description) implements Conduit<Exo, Side> {
        static final MapCodec<Exo> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(ResourceLocation.CODEC.fieldOf("texture").forGetter(Conduit::texture), ComponentSerialization.CODEC.fieldOf("description").forGetter(Conduit::description)).apply(i, Exo::new));
        @Override public ConduitType<Exo, Side> type() { return EXO.get(); }
        @Override public boolean hasMenu() { return true; }
        @Override public int compareTo(Exo o) { return 0; }
        @Override public boolean canConnectToBlock(Level l, ConduitCapabilityAccessor caps, BlockPos p, Direction d) {
            BlockPos n = p.relative(d); var energy = caps.getSidedCapability(Capabilities.EnergyStorage.BLOCK, d); // sempre consultado: e assim que o Ender IO passa a avisar das mudancas
            if (l.getBlockState(n).getBlock() instanceof CableBlock) return CableBlock.mode(l, n, d.getOpposite()) != CableBlock.CUT;
            return energy != null || ExoNet.machine(l.getBlockState(n));
        }
        @SuppressWarnings("unchecked") @Override public <T, C> T proxyCapability(Level l, ConnectionReader r, ConduitNode node, BlockCapability<T, C> cap, C context) {
            if (cap != Capabilities.EnergyStorage.BLOCK || !(context instanceof Direction d) || r.getConnectionStatus(d) == ConnectionStatus.DISABLED) return null;
            if (!(l instanceof ServerLevel s) || node == null || !r.isConnectedToBlock(d)) return (T) IDLE;
            if (shared(l, node.pos(), d)) return null; // um conduto de energia no mesmo lado fica com o que o vizinho empurra
            return (T) (r.getConnectionConfig(d, Side.TYPE).canExtract(node::hasRedstoneSignal) ? ExoNet.sink(s, node.pos(), d) : IDLE);
        }
        private static boolean shared(Level l, BlockPos p, Direction d) { if (l.getBlockEntity(p) instanceof ConduitBundle b) for (var c : b.getConnectedConduits(d)) if (c.value().type() != EXO.get() && c.value().type().exposedCapabilities().contains(Capabilities.EnergyStorage.BLOCK)) return true; return false; }
        @Override public void onCreated(ConduitNode n, Level l, BlockPos p, Player pl) { ExoNet.changed(); }
        @Override public void onRemoved(ConduitNode n, Level l, BlockPos p) { ExoNet.changed(); l.invalidateCapabilities(p); }
        @Override public void onConnectionsUpdated(ConduitNode n, Level l, BlockPos p, Set<Direction> s) { ExoNet.changed(); }
        @Override public void onConnectTo(ConduitNode a, ConduitNode b) { ExoNet.changed(); }
        @Override public void addToTooltip(Item.TooltipContext c, Consumer<Component> t, TooltipFlag f) { t.accept(Component.translatable("tooltip.exoarmors.exo_conduit.0", String.format("%,d", ExoConfig.get(ExoConfig.CABLE_RATE))).withStyle(ChatFormatting.GRAY)); t.accept(Component.translatable("tooltip.exoarmors.exo_conduit.1").withStyle(ChatFormatting.GRAY)); }
    }
    /** So existe para o vizinho saber que pode encostar. */
    private static final IEnergyStorage IDLE = new EnergyStorage(0) { @Override public boolean canReceive() { return true; } };

    private static final class Ticker extends ConduitTickerBase<Exo> {
        Ticker() { super(() -> EXO.get()); }
        @Override protected void tickNetwork(ServerLevel l, ConduitNetwork n, List<Holder<Conduit<?, ?>>> due) {
            for (ConduitBlockConnection c : List.copyOf(n.blockConnections())) if (c.node().isLoaded() && c.connectionConfig(Side.TYPE).canExtract(c.node()::hasRedstoneSignal) && !ExoNet.machine(l.getBlockState(c.connectedBlockPos()))) ExoNet.draw(l, c.node().pos(), c.connectionSide());
        }
    }

    private static final class Net implements ExoNet.Bridge {
        private static Holder<Conduit<?, ?>> exo(BlockGetter l, BlockPos p) { return l.getBlockEntity(p) instanceof ConduitBundle b ? b.getConduitByType(EXO.get()) : null; }
        @Override public boolean is(BlockState s) { return s.hasBlockEntity() && s.getBlock().builtInRegistryHolder().key().location().getNamespace().equals("enderio"); }
        @Override public boolean joins(BlockGetter l, BlockPos p, Direction d) { var c = exo(l, p); return c != null && ((ConduitBundle) l.getBlockEntity(p)).getConnectionStatus(c, d) != ConnectionStatus.DISABLED; }
        @Override public List<ExoNet.Port> ports(ServerLevel l, BlockPos p, Direction from) {
            var c = exo(l, p); if (c == null) return List.of(); ConduitBundle b = (ConduitBundle) l.getBlockEntity(p); if (from != null && !b.getConnectionStatus(c, from).isEndpoint()) return List.of();
            ConduitNode node = b.getConduitNode(c); if (!node.isLoaded()) return List.of(); ConduitNetwork n = node.getNetwork(); if (n == null) return List.of(); n.ensureCachesReady();
            List<ExoNet.Port> r = new ArrayList<>(); for (ConduitBlockConnection q : n.blockConnections()) if (q.node().isLoaded()) { Side s = q.connectionConfig(Side.TYPE); r.add(new ExoNet.Port(q.node().pos(), q.connectionSide(), s.isInsert(), s.isExtract())); } return r;
        }
    }
    private EnderConduit() {}
}

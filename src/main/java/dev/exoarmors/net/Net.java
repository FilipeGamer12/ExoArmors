package dev.exoarmors.net;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class Net {
    public enum Key { FLIGHT, BOOST, PRIMARY, SECONDARY, NIGHT_VISION, MINING, SHIELD, CALL, STEAM_JUMP, BEAM }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String n) { return new CustomPacketPayload.Type<>(ExoArmors.id(n)); }

    public record Input(int key, boolean on) implements CustomPacketPayload {
        public static final Type<Input> TYPE = Net.type("input");
        static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Input::key, ByteBufCodecs.BOOL, Input::on, Input::new);
        public Type<Input> type() { return TYPE; }
    }
    /** arg: quantidade em CRAFT, posicao na fila em CANCEL. */
    public record BenchAction(int action, ResourceLocation id, int arg) implements CustomPacketPayload {
        public static final int CRAFT = 0, RESEARCH = 1, SUIT = 2, CANCEL = 3;
        public static final Type<BenchAction> TYPE = Net.type("bench");
        static final StreamCodec<RegistryFriendlyByteBuf, BenchAction> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, BenchAction::action, ResourceLocation.STREAM_CODEC, BenchAction::id, ByteBufCodecs.VAR_INT, BenchAction::arg, BenchAction::new);
        public Type<BenchAction> type() { return TYPE; }
    }
    public record Scan(int entity, BlockPos pos) implements CustomPacketPayload {
        public static final Type<Scan> TYPE = Net.type("scan");
        static final StreamCodec<RegistryFriendlyByteBuf, Scan> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Scan::entity, BlockPos.STREAM_CODEC, Scan::pos, Scan::new);
        public Type<Scan> type() { return TYPE; }
    }
    public record ScanReply(BlockPos pos, long energy, long energyMax, int used, int slots, FluidStack fluid) implements CustomPacketPayload {
        public static final Type<ScanReply> TYPE = Net.type("scan_reply");
        static final StreamCodec<RegistryFriendlyByteBuf, ScanReply> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, ScanReply::pos, ByteBufCodecs.VAR_LONG, ScanReply::energy, ByteBufCodecs.VAR_LONG, ScanReply::energyMax,
                ByteBufCodecs.VAR_INT, ScanReply::used, ByteBufCodecs.VAR_INT, ScanReply::slots, FluidStack.OPTIONAL_STREAM_CODEC, ScanReply::fluid, ScanReply::new);
        public Type<ScanReply> type() { return TYPE; }
    }
    public record DataSync(PlayerData data) implements CustomPacketPayload {
        public static final Type<DataSync> TYPE = Net.type("data");
        static final StreamCodec<RegistryFriendlyByteBuf, DataSync> CODEC = PlayerData.STREAM.map(DataSync::new, DataSync::data);
        public Type<DataSync> type() { return TYPE; }
    }
    public record StateSync(int entity, int flags) implements CustomPacketPayload {
        public static final Type<StateSync> TYPE = Net.type("state");
        static final StreamCodec<RegistryFriendlyByteBuf, StateSync> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StateSync::entity, ByteBufCodecs.VAR_INT, StateSync::flags, StateSync::new);
        public Type<StateSync> type() { return TYPE; }
    }
    /** Pedido na fila da bancada: resultado e etapas que faltam. */
    public record Step(ItemStack out, int jobs) { static final StreamCodec<RegistryFriendlyByteBuf, Step> CODEC = StreamCodec.composite(ItemStack.STREAM_CODEC, Step::out, ByteBufCodecs.VAR_INT, Step::jobs, Step::new); }
    /** Instala, remove ou liga um modulo. Sem posicao, vale para a armadura vestida e so liga ou desliga. */
    public record ModuleAction(int action, Optional<BlockPos> pos, int slot, dev.exoarmors.data.SuitModule module) implements CustomPacketPayload {
        public static final int INSTALL = 0, REMOVE = 1, TOGGLE = 2, PRIVATE = 3;
        public static final Type<ModuleAction> TYPE = Net.type("module");
        static final StreamCodec<RegistryFriendlyByteBuf, ModuleAction> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ModuleAction::action, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), ModuleAction::pos, ByteBufCodecs.VAR_INT, ModuleAction::slot, dev.exoarmors.data.SuitModule.STREAM, ModuleAction::module, ModuleAction::new);
        public Type<ModuleAction> type() { return TYPE; }
    }
    /** Quem entra na doca. who: nome em ADD, uuid em REMOVE, vazio nos demais. */
    public record Access(BlockPos pos, int action, String who) implements CustomPacketPayload {
        public static final int ADD = 0, REMOVE = 1, TEAM = 2, PRIVATE = 3;
        public static final Type<Access> TYPE = Net.type("access");
        static final StreamCodec<RegistryFriendlyByteBuf, Access> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Access::pos, ByteBufCodecs.VAR_INT, Access::action, ByteBufCodecs.stringUtf8(64), Access::who, Access::new);
        public Type<Access> type() { return TYPE; }
    }
    /** Abre a tela de modulos da Doca MK1. */
    public record OpenModules(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenModules> TYPE = Net.type("open_modules");
        static final StreamCodec<RegistryFriendlyByteBuf, OpenModules> CODEC = BlockPos.STREAM_CODEC.<RegistryFriendlyByteBuf>cast().map(OpenModules::new, OpenModules::pos);
        public Type<OpenModules> type() { return TYPE; }
    }
    /** craftable: o que as redes encostadas sabem fabricar. */
    public record Supply(Map<Item, Integer> items, List<Step> queue, List<Item> craftable) implements CustomPacketPayload {
        public static final Type<Supply> TYPE = Net.type("supply");
        static final StreamCodec<RegistryFriendlyByteBuf, Supply> CODEC = StreamCodec.composite(ByteBufCodecs.<RegistryFriendlyByteBuf, Item, Integer, Map<Item, Integer>>map(HashMap::new, ByteBufCodecs.registry(Registries.ITEM), ByteBufCodecs.VAR_INT), Supply::items, Step.CODEC.apply(ByteBufCodecs.list()), Supply::queue, ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list()), Supply::craftable, Supply::new);
        public Type<Supply> type() { return TYPE; }
    }
    /** Armadura disponivel numa doca vinculada, para a roda de chamada. */
    public record DockEntry(GlobalPos pos, int bay, SuitType suit, Paint paint, int percent, int pieces) {
        static final StreamCodec<RegistryFriendlyByteBuf, DockEntry> CODEC = StreamCodec.composite(GlobalPos.STREAM_CODEC, DockEntry::pos, ByteBufCodecs.VAR_INT, DockEntry::bay, SuitType.STREAM, DockEntry::suit, Paint.STREAM, DockEntry::paint, ByteBufCodecs.VAR_INT, DockEntry::percent, ByteBufCodecs.VAR_INT, DockEntry::pieces, DockEntry::new);
    }
    public record DockList(List<DockEntry> docks) implements CustomPacketPayload {
        public static final Type<DockList> TYPE = Net.type("dock_list");
        static final StreamCodec<RegistryFriendlyByteBuf, DockList> CODEC = DockEntry.CODEC.apply(ByteBufCodecs.list()).map(DockList::new, DockList::docks);
        public Type<DockList> type() { return TYPE; }
    }
    public record CallFrom(GlobalPos pos, int bay) implements CustomPacketPayload {
        public static final Type<CallFrom> TYPE = Net.type("call_from");
        static final StreamCodec<RegistryFriendlyByteBuf, CallFrom> CODEC = StreamCodec.composite(GlobalPos.STREAM_CODEC, CallFrom::pos, ByteBufCodecs.VAR_INT, CallFrom::bay, CallFrom::new);
        public Type<CallFrom> type() { return TYPE; }
    }
    public record PaintApply(Paint paint) implements CustomPacketPayload {
        public static final Type<PaintApply> TYPE = Net.type("paint");
        static final StreamCodec<RegistryFriendlyByteBuf, PaintApply> CODEC = Paint.STREAM.<RegistryFriendlyByteBuf>cast().map(PaintApply::new, PaintApply::paint);
        public Type<PaintApply> type() { return TYPE; }
    }
    public record DockAction(int action, int arg) implements CustomPacketPayload {
        public static final int SELECT = 0, WEAR = 1, PACK = 2, DISPLAY = 3, DEPOSIT = 4, LINK = 5, PRIVATE = 6;
        public static final Type<DockAction> TYPE = Net.type("dock_action");
        static final StreamCodec<RegistryFriendlyByteBuf, DockAction> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, DockAction::action, ByteBufCodecs.VAR_INT, DockAction::arg, DockAction::new);
        public Type<DockAction> type() { return TYPE; }
    }
    /** Cabos de outros mods com acoplador, para o cliente desenhar o anel em volta deles. */
    public record LinkSync(List<BlockPos> ports) implements CustomPacketPayload {
        public static final Type<LinkSync> TYPE = Net.type("links");
        static final StreamCodec<RegistryFriendlyByteBuf, LinkSync> CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).<RegistryFriendlyByteBuf>cast().map(LinkSync::new, LinkSync::ports);
        public Type<LinkSync> type() { return TYPE; }
    }
    public record Gain(int tier, int amount, String reason) implements CustomPacketPayload {
        public static final Type<Gain> TYPE = Net.type("gain");
        static final StreamCodec<RegistryFriendlyByteBuf, Gain> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Gain::tier, ByteBufCodecs.VAR_INT, Gain::amount, ByteBufCodecs.STRING_UTF8, Gain::reason, Gain::new);
        public Type<Gain> type() { return TYPE; }
    }
    /** Efeito visual: 0 = feixe, 1 = golpe do pistao, 2 = coice de disparo, 3 = impacto no escudo (from.x = dano, to = direcao), 4 = escudo quebrado, 5 = pouso pesado (from.x = forca de 0 a 1, to = ponto do chao). */
    public record Fx(int entity, int kind, Vec3 from, Vec3 to) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = Net.type("fx");
        static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
        static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Fx::entity, ByteBufCodecs.VAR_INT, Fx::kind, VEC, Fx::from, VEC, Fx::to, Fx::new);
        public Type<Fx> type() { return TYPE; }
    }

    /** Preenchido pelo cliente; no servidor dedicado fica vazio. */
    public interface ClientHandler { void scan(ScanReply r); void supply(Supply s); void fx(Fx f); void state(StateSync s); void docks(DockList d); void modules(BlockPos p); void gain(Gain g); void links(LinkSync l); }
    public static ClientHandler client;

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(Input.TYPE, Input.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && p.key >= 0 && p.key < Key.values().length) SuitServer.input(sp, Key.values()[p.key], p.on); });
        r.playToServer(BenchAction.TYPE, BenchAction.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof BenchMenu m && m.stillValid(sp) && m.bench() != null) {
                switch (p.action) { case BenchAction.CRAFT -> m.bench().craft(sp, p.id, p.arg); case BenchAction.RESEARCH -> m.bench().research(sp, p.id); case BenchAction.SUIT -> m.bench().suit(sp, p.id); case BenchAction.CANCEL -> m.bench().cancel(sp, p.arg); default -> {} }
            }
        });
        r.playToServer(CallFrom.TYPE, CallFrom.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) SuitServer.callFrom(sp, p.pos, p.bay); });
        r.playToServer(PaintApply.TYPE, PaintApply.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d && d.owner.check(sp)) d.paint(sp, p.paint); });
        r.playToServer(ModuleAction.TYPE, ModuleAction.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) ModuleServer.action(sp, p); });
        r.playToServer(Access.TYPE, Access.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) ModuleServer.access(sp, p); });
        r.playToClient(OpenModules.TYPE, OpenModules.CODEC, (p, c) -> client.modules(p.pos));
        r.playToServer(DockAction.TYPE, DockAction.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d) SuitServer.dock(sp, d, p); });
        r.playToClient(LinkSync.TYPE, LinkSync.CODEC, (p, c) -> client.links(p));
        r.playToClient(DockList.TYPE, DockList.CODEC, (p, c) -> client.docks(p));
        r.playToClient(Gain.TYPE, Gain.CODEC, (p, c) -> client.gain(p));
        r.playToServer(Scan.TYPE, Scan.CODEC, Net::scan);
        r.playToClient(DataSync.TYPE, DataSync.CODEC, (p, c) -> c.player().setData(Reg.PLAYER_DATA, p.data));
        r.playToClient(StateSync.TYPE, StateSync.CODEC, (p, c) -> client.state(p));
        r.playToClient(Supply.TYPE, Supply.CODEC, (p, c) -> client.supply(p));
        r.playToClient(ScanReply.TYPE, ScanReply.CODEC, (p, c) -> client.scan(p));
        r.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> client.fx(p));
    }

    private static void scan(Scan s, IPayloadContext c) {
        if (!(c.player() instanceof ServerPlayer p)) return;
        SuitType t = Suit.at(p, EquipmentSlot.HEAD);
        double range = ExoConfig.get(ExoConfig.SCAN_RANGE) + 6;
        if (t == null || !Research.feature(p, Research.SCANNER)) return;
        if (s.entity >= 0) {
            Entity e = p.level().getEntity(s.entity);
            if (e instanceof LivingEntity && e.distanceTo(p) < range) Research.discover(p, BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).withPrefix("entity/"), t.tier, ExoConfig.get(ExoConfig.DATA_PER_SCAN), "scan");
            return;
        }
        ServerLevel l = p.serverLevel();
        if (!l.isLoaded(s.pos) || s.pos.getCenter().distanceTo(p.position()) > range) return;
        var state = l.getBlockState(s.pos);
        if (state.isAir()) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        // Maquinas de outros mods rendem mais telemetria.
        Research.discover(p, id.withPrefix("block/"), t.tier, ExoConfig.get(ExoConfig.DATA_PER_SCAN) * (id.getNamespace().equals("minecraft") ? 1 : 2), "scan");
        long fe = -1, max = 0; int used = 0, slots = 0; FluidStack fluid = FluidStack.EMPTY;
        for (int i = -1; i < 6; i++) {
            Direction d = i < 0 ? null : Direction.values()[i];
            if (fe < 0) { var h = l.getCapability(Capabilities.EnergyStorage.BLOCK, s.pos, d); if (h != null) { fe = h.getEnergyStored(); max = h.getMaxEnergyStored(); } }
            if (slots == 0) { var h = l.getCapability(Capabilities.ItemHandler.BLOCK, s.pos, d); if (h != null) { slots = h.getSlots(); for (int k = 0; k < Math.min(slots, 512); k++) if (!h.getStackInSlot(k).isEmpty()) used++; } }
            if (fluid.isEmpty()) { var h = l.getCapability(Capabilities.FluidHandler.BLOCK, s.pos, d); if (h != null) for (int k = 0; k < h.getTanks() && fluid.isEmpty(); k++) fluid = h.getFluidInTank(k).copy(); }
        }
        PacketDistributor.sendToPlayer(p, new ScanReply(s.pos, fe, max, used, slots, fluid));
    }

    public static void gain(ServerPlayer p, int tier, int amount, String reason) { PacketDistributor.sendToPlayer(p, new Gain(tier, amount, reason)); }
    public static void sendLinks(ServerPlayer p) { PacketDistributor.sendToPlayer(p, new LinkSync(LinkData.get(p.serverLevel()).all())); }
    public static void syncData(ServerPlayer p) { PacketDistributor.sendToPlayer(p, new DataSync(Research.of(p))); }
    public static void syncState(ServerPlayer p) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new StateSync(p.getId(), Suit.state(p).flags)); }
    public static void fx(Entity e, int kind, Vec3 a, Vec3 b) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new Fx(e.getId(), kind, a, b)); }

    /** Envia so os itens que alguma montagem ou pesquisa usa, para o pacote ficar pequeno mesmo com redes enormes. */
    public static void sendSupply(ServerPlayer p, BenchBlockEntity be) {
        Set<Item> used = new HashSet<>();
        p.level().getRecipeManager().getAllRecipesFor(Reg.ASSEMBLY.get()).forEach(h -> h.value().ingredients().forEach(i -> add(used, i.ingredient())));
        p.registryAccess().registryOrThrow(ResearchNode.KEY).forEach(n -> n.items().forEach(i -> add(used, i.ingredient())));
        Map<Item, Integer> all = be.supply(p), out = new HashMap<>();
        for (Item i : used) { int n = all.getOrDefault(i, 0); if (n > 0) out.put(i, n); }
        PacketDistributor.sendToPlayer(p, new Supply(out, be.queue(), List.copyOf(be.craftable(p, used))));
    }
    private static void add(Set<Item> s, Ingredient i) { for (var st : i.getItems()) s.add(st.getItem()); }
    private Net() {}
}

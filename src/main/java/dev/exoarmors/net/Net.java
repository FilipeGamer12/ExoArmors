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
    public enum Key { FLIGHT, BOOST, PRIMARY, SECONDARY, NIGHT_VISION, MINING, SHIELD, CALL, STEAM_JUMP, BEAM, TOOLS, CLOAK, SHIFT, DOME, REACTOR, CALL_MENU, THERMAL, SUIT_UP, SUIT_OFF, MARK, ZIPLINE, LAMP, HARPOON, SONAR }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String n) { return new CustomPacketPayload.Type<>(ExoArmors.id(n)); }

    public record Input(int key, boolean on) implements CustomPacketPayload {
        public static final Type<Input> TYPE = Net.type("input");
        static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Input::key, ByteBufCodecs.BOOL, Input::on, Input::new);
        public Type<Input> type() { return TYPE; }
    }
    /** arg: quantidade em CRAFT, posicao na fila em CANCEL. */
    public record BenchAction(int action, ResourceLocation id, int arg) implements CustomPacketPayload {
        public static final int CRAFT = 0, RESEARCH = 1, SUIT = 2, CANCEL = 3, TO_DOCK = 4, PICK = 5;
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
    /** Uma armadura guardada numa doca ligada a bancada. bay: a vaga, a partir de 1, ou 0 na Doca MK1. */
    public record Stored(net.minecraft.network.chat.Component dock, int bay, List<net.minecraft.world.item.ItemStack> pieces) {
        static final StreamCodec<RegistryFriendlyByteBuf, Stored> CODEC = StreamCodec.composite(net.minecraft.network.chat.ComponentSerialization.STREAM_CODEC, Stored::dock, ByteBufCodecs.VAR_INT, Stored::bay, net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Stored::pieces, Stored::new);
        boolean same(Stored o) { if (bay != o.bay || !dock.equals(o.dock)) return false; for (int i = 0; i < 4; i++) if (!net.minecraft.world.item.ItemStack.matches(pieces.get(i), o.pieces.get(i))) return false; return true; }
    }
    public record Suits(List<Stored> list, int docks) implements CustomPacketPayload {
        public static final Type<Suits> TYPE = Net.type("suits");
        static final StreamCodec<RegistryFriendlyByteBuf, Suits> CODEC = StreamCodec.composite(Stored.CODEC.apply(ByteBufCodecs.list()), Suits::list, ByteBufCodecs.VAR_INT, Suits::docks, Suits::new);
        public Type<Suits> type() { return TYPE; }
        public boolean same(Suits o) { if (o == null || docks != o.docks || list.size() != o.list.size()) return false; for (int i = 0; i < list.size(); i++) if (!list.get(i).same(o.list.get(i))) return false; return true; }
    }
    public record Supply(Map<Item, Integer> items, List<Step> queue, List<Item> craftable) implements CustomPacketPayload {
        public static final Type<Supply> TYPE = Net.type("supply");
        static final StreamCodec<RegistryFriendlyByteBuf, Supply> CODEC = StreamCodec.composite(ByteBufCodecs.<RegistryFriendlyByteBuf, Item, Integer, Map<Item, Integer>>map(HashMap::new, ByteBufCodecs.registry(Registries.ITEM), ByteBufCodecs.VAR_INT), Supply::items, Step.CODEC.apply(ByteBufCodecs.list()), Supply::queue, ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list()), Supply::craftable, Supply::new);
        public Type<Supply> type() { return TYPE; }
    }
    /** Armadura disponivel numa doca vinculada, para a roda de chamada. */
    public record DockEntry(GlobalPos pos, int bay, SuitType suit, Paint paint, int percent, int pieces, String name, boolean favorite) {
        static final StreamCodec<RegistryFriendlyByteBuf, DockEntry> CODEC = StreamCodec.of((b, e) -> { GlobalPos.STREAM_CODEC.encode(b, e.pos); b.writeVarInt(e.bay); SuitType.STREAM.encode(b, e.suit); Paint.STREAM.encode(b, e.paint); b.writeVarInt(e.percent); b.writeVarInt(e.pieces); b.writeUtf(e.name, 64); b.writeBoolean(e.favorite); },
                b -> new DockEntry(GlobalPos.STREAM_CODEC.decode(b), b.readVarInt(), SuitType.STREAM.decode(b), Paint.STREAM.decode(b), b.readVarInt(), b.readVarInt(), b.readUtf(64), b.readBoolean()));
    }
    /** Novo nome da doca aberta; vazio volta ao do bloco. */
    public record DockName(String name) implements CustomPacketPayload {
        public static final Type<DockName> TYPE = Net.type("dock_name");
        static final StreamCodec<RegistryFriendlyByteBuf, DockName> CODEC = ByteBufCodecs.stringUtf8(64).<RegistryFriendlyByteBuf>cast().map(DockName::new, DockName::name);
        public Type<DockName> type() { return TYPE; }
    }
    /** Ajustes do Carregador sem Fio nas calcas vestidas. */
    public record ChargerSet(int value) implements CustomPacketPayload {
        public static final Type<ChargerSet> TYPE = Net.type("charger");
        static final StreamCodec<RegistryFriendlyByteBuf, ChargerSet> CODEC = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(ChargerSet::new, ChargerSet::value);
        public Type<ChargerSet> type() { return TYPE; }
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
        public static final int SELECT = 0, WEAR = 1, PACK = 2, DISPLAY = 3, DEPOSIT = 4, LINK = 5, PRIVATE = 6, CORE = 7, FAVORITE = 8, CASE = 9;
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

    /** Ferramenta nano escolhida na roda. */
    public record ToolPick(int tool, int precision) implements CustomPacketPayload {
        public static final Type<ToolPick> TYPE = Net.type("tool");
        static final StreamCodec<RegistryFriendlyByteBuf, ToolPick> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ToolPick::tool, ByteBufCodecs.VAR_INT, ToolPick::precision, ToolPick::new);
        public Type<ToolPick> type() { return TYPE; }
    }
    /** O cliente encontrou um desenho da MK4 que nao conhece. */
    public record DesignAsk(String id) implements CustomPacketPayload {
        public static final Type<DesignAsk> TYPE = Net.type("design_ask");
        static final StreamCodec<RegistryFriendlyByteBuf, DesignAsk> CODEC = ByteBufCodecs.stringUtf8(64).<RegistryFriendlyByteBuf>cast().map(DesignAsk::new, DesignAsk::id);
        public Type<DesignAsk> type() { return TYPE; }
    }
    public record DesignData(String id, NanoDesign design) implements CustomPacketPayload {
        public static final Type<DesignData> TYPE = Net.type("design");
        static final StreamCodec<RegistryFriendlyByteBuf, DesignData> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), DesignData::id, NanoDesign.STREAM, DesignData::design, DesignData::new);
        public Type<DesignData> type() { return TYPE; }
    }
    /** Editor de nanotecnologia: aplica o desenho na MK4 da vaga selecionada. Sem blocos = o de fabrica. */
    public record Sculpt(Paint paint, NanoDesign design) implements CustomPacketPayload {
        public static final Type<Sculpt> TYPE = Net.type("sculpt");
        static final StreamCodec<RegistryFriendlyByteBuf, Sculpt> CODEC = StreamCodec.composite(Paint.STREAM, Sculpt::paint, NanoDesign.STREAM, Sculpt::design, Sculpt::new);
        public Type<Sculpt> type() { return TYPE; }
    }
    /** Editor de cores: a pintura comum e as cores de blocos (BlockPaint) da armadura na vaga selecionada. */
    public record BlockColors(Paint paint, String blocks) implements CustomPacketPayload {
        public static final Type<BlockColors> TYPE = Net.type("block_colors");
        static final StreamCodec<RegistryFriendlyByteBuf, BlockColors> CODEC = StreamCodec.composite(Paint.STREAM, BlockColors::paint, ByteBufCodecs.stringUtf8(BlockPaint.CHARS), BlockColors::blocks, BlockColors::new);
        public Type<BlockColors> type() { return TYPE; }
    }
    /** Pedido ao Jervis; arg e n dependem da acao (JervisServer). */
    public record JervisDo(int action, String arg, int n) implements CustomPacketPayload {
        public static final Type<JervisDo> TYPE = Net.type("jervis");
        static final StreamCodec<RegistryFriendlyByteBuf, JervisDo> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, JervisDo::action, ByteBufCodecs.stringUtf8(256), JervisDo::arg, ByteBufCodecs.VAR_INT, JervisDo::n, JervisDo::new);
        public Type<JervisDo> type() { return TYPE; }
    }
    /** Fala do Jervis. tone: 0 normal, 1 bom, 2 alerta. */
    public record JervisSay(List<net.minecraft.network.chat.Component> lines, int tone) implements CustomPacketPayload {
        public static final Type<JervisSay> TYPE = Net.type("jervis_say");
        static final StreamCodec<RegistryFriendlyByteBuf, JervisSay> CODEC = StreamCodec.composite(net.minecraft.network.chat.ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), JervisSay::lines, ByteBufCodecs.VAR_INT, JervisSay::tone, JervisSay::new);
        public Type<JervisSay> type() { return TYPE; }
    }
    /** Um ponto marcado no mundo, visto atraves das paredes. */
    public record Blip(BlockPos pos, ItemStack icon, int color) { static final StreamCodec<RegistryFriendlyByteBuf, Blip> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Blip::pos, ItemStack.OPTIONAL_STREAM_CODEC, Blip::icon, ByteBufCodecs.INT, Blip::color, Blip::new); }
    /** kind: 0 minerio, 1 encantamento. Troca os marcadores daquele tipo; ticks: quanto duram. */
    public record Blips(int kind, int ticks, List<Blip> all) implements CustomPacketPayload {
        public static final Type<Blips> TYPE = Net.type("blips");
        static final StreamCodec<RegistryFriendlyByteBuf, Blips> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Blips::kind, ByteBufCodecs.VAR_INT, Blips::ticks, Blip.CODEC.apply(ByteBufCodecs.list()), Blips::all, Blips::new);
        public Type<Blips> type() { return TYPE; }
    }
    /** Destinos da navegacao. kind: 0 doca, 1 cama, 2 ultima morte, 3 salto espacial, 4 ponto marcado. */
    /** at: o lugar no mundo quando a lista foi feita; so difere de pos nas maquinas de um navio. */
    public record Place(int kind, String name, GlobalPos pos, int icon, int color, BlockPos at) {
        public Place(int kind, String name, GlobalPos pos, int icon, int color) { this(kind, name, pos, icon, color, pos.pos()); }
        public Place(int kind, String name, GlobalPos pos) { this(kind, name, pos, 0, 0xFFD27A); }
        /** Para onde ir agora: acompanha o navio enquanto ele estiver a vista. */
        public net.minecraft.world.phys.Vec3 spot(net.minecraft.world.level.Level l) { return !dev.exoarmors.compat.Ships.aboard(l, pos.pos()) || dev.exoarmors.compat.Ships.away(l, pos.pos()) ? at.getBottomCenter() : dev.exoarmors.compat.Ships.real(l, pos.pos().getBottomCenter()); }
        static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Place::kind, ByteBufCodecs.stringUtf8(64), Place::name, GlobalPos.STREAM_CODEC, Place::pos, ByteBufCodecs.VAR_INT, Place::icon, ByteBufCodecs.INT, Place::color, BlockPos.STREAM_CODEC, Place::at, Place::new);
    }
    /** O Jervis manda o piloto automatico tirar o jogador dali; vazio = para cima. */
    public record Flee(Optional<GlobalPos> to) implements CustomPacketPayload {
        public static final Type<Flee> TYPE = Net.type("flee");
        static final StreamCodec<RegistryFriendlyByteBuf, Flee> CODEC = ByteBufCodecs.optional(GlobalPos.STREAM_CODEC).<RegistryFriendlyByteBuf>cast().map(Flee::new, Flee::to);
        public Type<Flee> type() { return TYPE; }
    }
    public record Places(boolean fly, List<Place> all) implements CustomPacketPayload {
        public static final Type<Places> TYPE = Net.type("places");
        static final StreamCodec<RegistryFriendlyByteBuf, Places> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Places::fly, Place.CODEC.apply(ByteBufCodecs.list()), Places::all, Places::new);
        public Type<Places> type() { return TYPE; }
    }

    /** Uma maquina da rede no painel do servidor. kind: 0 bancada, 1 estacao, 2 doca MK2, 3 doca MK3, 4 doca MK1. state: 0 parada, 1 trabalhando, 2 atencao, 3 privada. */
    public record Node(int kind, BlockPos pos, String name, int fe, int max, List<ItemStack> items, int state, float done) {
        static final StreamCodec<RegistryFriendlyByteBuf, Node> CODEC = StreamCodec.of((b, n) -> { b.writeVarInt(n.kind); b.writeBlockPos(n.pos); b.writeUtf(n.name, 64); b.writeVarInt(n.fe); b.writeVarInt(n.max); ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(b, n.items); b.writeVarInt(n.state); b.writeFloat(n.done); },
                b -> new Node(b.readVarInt(), b.readBlockPos(), b.readUtf(64), b.readVarInt(), b.readVarInt(), ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(b), b.readVarInt(), b.readFloat()));
    }
    public record ServerView(BlockPos pos, List<Node> nodes, Map<Item, Integer> have) implements CustomPacketPayload {
        public static final Type<ServerView> TYPE = Net.type("server_view");
        static final StreamCodec<RegistryFriendlyByteBuf, ServerView> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, ServerView::pos, Node.CODEC.apply(ByteBufCodecs.list()), ServerView::nodes, ByteBufCodecs.<RegistryFriendlyByteBuf, Item, Integer, Map<Item, Integer>>map(HashMap::new, ByteBufCodecs.registry(Registries.ITEM), ByteBufCodecs.VAR_INT), ServerView::have, ServerView::new);
        public Type<ServerView> type() { return TYPE; }
    }
    /** Tela do servidor: compra a funcao fn, ou so pede o painel (fn = -1). */
    public record ServerDo(BlockPos pos, int fn) implements CustomPacketPayload {
        public static final int BOOST = 100, UNBOOST = 101;
        public static final Type<ServerDo> TYPE = Net.type("server_do");
        static final StreamCodec<RegistryFriendlyByteBuf, ServerDo> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, ServerDo::pos, ByteBufCodecs.INT, ServerDo::fn, ServerDo::new);
        public Type<ServerDo> type() { return TYPE; }
    }
    /** Ar ja gasto e o limite, em ticks; limite -1 nunca acaba. */
    public record Air(int used, int max) implements CustomPacketPayload {
        public static final Type<Air> TYPE = Net.type("air");
        static final StreamCodec<RegistryFriendlyByteBuf, Air> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Air::used, ByteBufCodecs.INT, Air::max, Air::new);
        public Type<Air> type() { return TYPE; }
    }
    /** Segurou o cabo da tirolesa, ou o soltou. */
    public record Zip(int entity, boolean on) implements CustomPacketPayload {
        public static final Type<Zip> TYPE = Net.type("zip");
        static final StreamCodec<RegistryFriendlyByteBuf, Zip> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Zip::entity, ByteBufCodecs.BOOL, Zip::on, Zip::new);
        public Type<Zip> type() { return TYPE; }
    }
    /** Pedido de obra da Operaria: modo, os dois cantos, ao colar quantos quartos de volta, e se quebra o que estiver no caminho. */
    public record Build(int mode, BlockPos a, BlockPos b, int turns, boolean clear) implements CustomPacketPayload {
        public static final Type<Build> TYPE = Net.type("build");
        static final StreamCodec<RegistryFriendlyByteBuf, Build> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Build::mode, BlockPos.STREAM_CODEC, Build::a, BlockPos.STREAM_CODEC, Build::b, ByteBufCodecs.VAR_INT, Build::turns, ByteBufCodecs.BOOL, Build::clear, Build::new);
        public Type<Build> type() { return TYPE; }
    }
    /** Energia enchendo os Cabos Exo do caminho (power, 0 a 1), ou um item passando por eles. */
    /** Quanto a reserva de uma rede de cabos esta cheia, de 0 a 24. Os cabos so vao junto na primeira vez. */
    public record Charge(int net, byte level, long[] cables) implements CustomPacketPayload {
        public static final Type<Charge> TYPE = Net.type("charge");
        static final StreamCodec<RegistryFriendlyByteBuf, Charge> CODEC = StreamCodec.of((b, c) -> { b.writeVarInt(c.net); b.writeByte(c.level); b.writeLongArray(c.cables); }, b -> new Charge(b.readVarInt(), b.readByte(), b.readLongArray(null, 2048)));
        public Type<Charge> type() { return TYPE; }
    }
    public record Pulse(List<BlockPos> path, float power, ItemStack item) implements CustomPacketPayload {
        public static final Type<Pulse> TYPE = Net.type("pulse");
        static final StreamCodec<RegistryFriendlyByteBuf, Pulse> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(256)), Pulse::path, ByteBufCodecs.FLOAT, Pulse::power, ItemStack.OPTIONAL_STREAM_CODEC, Pulse::item, Pulse::new);
        public Type<Pulse> type() { return TYPE; }
    }

    /** Preenchido pelo cliente; no servidor dedicado fica vazio. */
    public interface ClientHandler { void charge(Charge c); void scan(ScanReply r); void supply(Supply s); void suits(Suits s); void fx(Fx f); void state(StateSync s); void docks(DockList d); void modules(BlockPos p); void gain(Gain g); void links(LinkSync l); void design(DesignData d); void say(JervisSay s); void blips(Blips b); void places(Places p); void flee(Flee f); void server(ServerView v); void pulse(Pulse p); }
    public static ClientHandler client;

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(Input.TYPE, Input.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && p.key >= 0 && p.key < Key.values().length) SuitServer.input(sp, Key.values()[p.key], p.on); });
        r.playToServer(BenchAction.TYPE, BenchAction.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof BenchMenu m && m.stillValid(sp) && m.bench() != null) {
                switch (p.action) { case BenchAction.CRAFT -> m.bench().craft(sp, p.id, p.arg); case BenchAction.RESEARCH -> m.bench().research(sp, p.id); case BenchAction.SUIT -> m.bench().suit(sp, p.id); case BenchAction.CANCEL -> m.bench().cancel(sp, p.arg); case BenchAction.TO_DOCK -> { m.bench().toDock = !m.bench().toDock; m.bench().setChanged(); } case BenchAction.PICK -> { dev.exoarmors.data.Variants.pick(sp.level(), Research.of(sp), p.id); syncData(sp); } default -> {} }
            }
        });
        r.playToServer(CallFrom.TYPE, CallFrom.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) SuitServer.callFrom(sp, p.pos, p.bay); });
        r.playToServer(PaintApply.TYPE, PaintApply.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d && d.owner.check(sp)) d.paint(sp, p.paint); });
        r.playToServer(ModuleAction.TYPE, ModuleAction.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) ModuleServer.action(sp, p); });
        r.playToServer(Access.TYPE, Access.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) ModuleServer.access(sp, p); });
        r.playToClient(OpenModules.TYPE, OpenModules.CODEC, (p, c) -> client.modules(p.pos));
        r.playToServer(ToolPick.TYPE, ToolPick.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) NanoServer.pick(sp, p.tool, p.precision); });
        r.playToServer(DesignAsk.TYPE, DesignAsk.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) { NanoDesign d = NanoDesigns.get(sp.server).of(p.id); PacketDistributor.sendToPlayer(sp, new DesignData(p.id, d == null ? new NanoDesign(List.of()) : d)); } });
        r.playToServer(Sculpt.TYPE, Sculpt.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d && d.owner.check(sp)) d.sculpt(sp, p.paint, p.design); });
        r.playToServer(BlockColors.TYPE, BlockColors.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d && d.owner.check(sp)) d.skin(sp, p.paint, p.blocks); });
        r.playToServer(JervisDo.TYPE, JervisDo.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) JervisServer.act(sp, p.action, p.arg, p.n); });
        r.playToClient(DesignData.TYPE, DesignData.CODEC, (p, c) -> client.design(p));
        r.playToClient(JervisSay.TYPE, JervisSay.CODEC, (p, c) -> client.say(p));
        r.playToClient(Blips.TYPE, Blips.CODEC, (p, c) -> client.blips(p));
        r.playToClient(Flee.TYPE, Flee.CODEC, (p, c) -> client.flee(p));
        r.playToClient(Places.TYPE, Places.CODEC, (p, c) -> client.places(p));
        r.playToServer(DockAction.TYPE, DockAction.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d) SuitServer.dock(sp, d, p); });
        r.playToServer(DockName.TYPE, DockName.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof DockMenu m && m.stillValid(sp) && sp.level().getBlockEntity(m.pos) instanceof DockBlockEntity d && d.owner.check(sp)) { String n = net.minecraft.util.StringUtil.filterText(p.name).strip(); d.name = n.length() > 24 ? n.substring(0, 24).strip() : n; d.sync(); } });
        r.playToServer(ChargerSet.TYPE, ChargerSet.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) Charger.set(sp, p.value); });
        r.playToClient(LinkSync.TYPE, LinkSync.CODEC, (p, c) -> client.links(p));
        r.playToClient(DockList.TYPE, DockList.CODEC, (p, c) -> client.docks(p));
        r.playToClient(Gain.TYPE, Gain.CODEC, (p, c) -> client.gain(p));
        r.playToServer(ServerDo.TYPE, ServerDo.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp && sp.distanceToSqr(p.pos.getCenter()) < 100 && sp.level().isLoaded(p.pos) && sp.level().getBlockEntity(p.pos) instanceof ServerBlockEntity k && k.owner.allows(sp)) { if (p.fn == ServerDo.BOOST || p.fn == ServerDo.UNBOOST) k.boost(sp, p.fn == ServerDo.BOOST); else if (p.fn >= 0) k.unlock(sp, p.fn); PacketDistributor.sendToPlayer(sp, k.panel(sp)); } });
        r.playToClient(ServerView.TYPE, ServerView.CODEC, (p, c) -> client.server(p)); r.playToClient(Pulse.TYPE, Pulse.CODEC, (p, c) -> client.pulse(p)); r.playToClient(Charge.TYPE, Charge.CODEC, (p, c) -> client.charge(p));
        r.playToServer(Scan.TYPE, Scan.CODEC, Net::scan); r.playToClient(Air.TYPE, Air.CODEC, (p, c) -> { SuitState s = c.player().getData(Reg.SUIT_STATE); s.air = p.used; s.airMax = p.max; }); r.playToServer(Zip.TYPE, Zip.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) dev.exoarmors.entity.ZiplineEntity.hold(sp, p.entity, p.on); }); r.playToServer(Build.TYPE, Build.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) Hive.ask(sp, p.mode, p.a, p.b, p.turns, p.clear); });
        r.playToClient(DataSync.TYPE, DataSync.CODEC, (p, c) -> c.player().setData(Reg.PLAYER_DATA, p.data));
        r.playToClient(StateSync.TYPE, StateSync.CODEC, (p, c) -> client.state(p));
        r.playToClient(Supply.TYPE, Supply.CODEC, (p, c) -> client.supply(p));
        r.playToClient(Suits.TYPE, Suits.CODEC, (p, c) -> client.suits(p));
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
        if (!l.isLoaded(s.pos) || dev.exoarmors.compat.Ships.distanceSqr(l, s.pos, p.position()) > range * range) return;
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
        dev.exoarmors.data.AssemblyRecipe.all(p.level()).forEach(h -> h.value().ingredients().forEach(i -> add(used, i.ingredient()))); dev.exoarmors.data.Variants.ingredients(p.level(), i -> add(used, i));
        dev.exoarmors.data.Research.tree(p.registryAccess()).values().forEach(n -> n.items().forEach(i -> add(used, i.ingredient())));
        Map<Item, Integer> all = be.supply(p), out = new HashMap<>();
        for (Item i : used) { int n = all.getOrDefault(i, 0); if (n > 0) out.put(i, n); }
        PacketDistributor.sendToPlayer(p, new Supply(out, be.queue(), List.copyOf(be.craftable(p, used))));
    }
    private static void add(Set<Item> s, Ingredient i) { for (var st : i.getItems()) s.add(st.getItem()); }
    private Net() {}
}

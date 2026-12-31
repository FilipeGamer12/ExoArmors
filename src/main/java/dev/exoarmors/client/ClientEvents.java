package dev.exoarmors.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.*;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.*;
import org.lwjgl.glfw.GLFW;
import java.lang.Math;

@Mod(value = ExoArmors.ID, dist = Dist.CLIENT)
public final class ClientEvents {
    /** V abre o menu de habilidades, R usa a escolhida, C abre os ajustes. */
    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_V), USE = key("use", GLFW.GLFW_KEY_R), CALL = key("call", GLFW.GLFW_KEY_H), JERVIS = key("jervis", GLFW.GLFW_KEY_K), CONFIG = key("config", GLFW.GLFW_KEY_C);
    /** Uma tecla propria para cada habilidade; nascem sem tecla e o jogador escolhe nas opcoes. */
    public static final Map<Net.Key, KeyMapping> BINDS = new LinkedHashMap<>();
    private static final EnumSet<Net.Key> DOWN = EnumSet.noneOf(Net.Key.class);
    private static List<net.minecraft.core.BlockPos> ports = List.of();
    private static final Map<Player, dev.exoarmors.block.RackBlockEntity> RACKS = new WeakHashMap<>();
    static final Net.Key[] ORDER = {Net.Key.PRIMARY, Net.Key.SECONDARY, Net.Key.FLIGHT, Net.Key.MINING, Net.Key.NIGHT_VISION, Net.Key.SHIELD, Net.Key.BEAM, Net.Key.TOOLS, Net.Key.CLOAK, Net.Key.SHIFT, Net.Key.DOME, Net.Key.REACTOR, Net.Key.THERMAL, Net.Key.ZIPLINE, Net.Key.LAMP, Net.Key.HARPOON, Net.Key.SONAR};
    static { for (Net.Key k : ORDER) BINDS.put(k, new KeyMapping("key.exoarmors.ability." + k.name().toLowerCase(Locale.ROOT), InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.exoarmors.abilities")); }
    /** Desenho da habilidade em icons.png; as posicoes 6 e 7 sao dos modulos e do HUD, e dali em diante segue a ordem. */
    static int icon(Net.Key k) { if (k == Net.Key.ZIPLINE) return 100 + NanoIcons.ZIP; if (k == Net.Key.LAMP) return 100 + NanoIcons.LAMP; if (k == Net.Key.HARPOON) return 100 + NanoIcons.HARPOON; if (k == Net.Key.SONAR) return 100 + NanoIcons.SONAR_LOOP; SuitType t = Suit.core(Minecraft.getInstance().player); if (t != null && t.specialist() && t != SuitType.MK25 && (k == Net.Key.PRIMARY && t.primary != null || k == Net.Key.SECONDARY)) return 100 + (t == SuitType.MK15 ? NanoIcons.DRILL : t == SuitType.MK26 ? NanoIcons.HARPOON : NanoIcons.PLAN) + (k == Net.Key.SECONDARY ? 1 : 0); int i = Arrays.asList(ORDER).indexOf(k); return i >= 6 ? i + 2 : i; }
    /** Ordem na roda e no HUD, por parentesco: ataque, defesa, visao, movimento, maos. A roda da a volta, entao as maos encostam no ataque. */
    private static final List<Net.Key> KIN = List.of(Net.Key.PRIMARY, Net.Key.HARPOON, Net.Key.BEAM, Net.Key.SECONDARY, Net.Key.SONAR, Net.Key.SHIELD, Net.Key.DOME, Net.Key.CLOAK, Net.Key.NIGHT_VISION, Net.Key.THERMAL, Net.Key.LAMP, Net.Key.FLIGHT, Net.Key.SHIFT, Net.Key.ZIPLINE, Net.Key.TOOLS, Net.Key.MINING);
    private static boolean held(Net.Key k) { return k == Net.Key.PRIMARY || k == Net.Key.SECONDARY || k == Net.Key.BEAM; }
    static Net.Key selected = Net.Key.PRIMARY;
    private static Net.Key using; private static SuitType worn; private static final Map<SuitType, Net.Key> CHOSEN = new HashMap<>();
    private static int calling, marking; private static final int HOLD = 7;
    private static boolean jumped; private static int tap; private static CameraType camera;
    private static KeyMapping key(String n, int k) { return new KeyMapping("key.exoarmors." + n, InputConstants.Type.KEYSYM, k, "key.categories.exoarmors"); }

    private record Beam(int entity, Vec3 from, Vec3 to, int color, long born) {}
    private static final List<Beam> BEAMS = new ArrayList<>();
    /** Rachaduras deixadas no chao pelos pousos. */
    private record Crack(Vec3 at, float size, float turn, long born) {}
    private static final List<Crack> CRACKS = new ArrayList<>(); private static final int CRACK_LIFE = 160;
    private static boolean boosting;
    private static Vec3 vel = Vec3.ZERO;

    public ClientEvents(IEventBus bus, ModContainer c) {
        c.registerExtensionPoint(IConfigScreenFactory.class, (IConfigScreenFactory) ConfigurationScreen::new);
        bus.addListener((RegisterKeyMappingsEvent e) -> { e.register(MENU); e.register(USE); e.register(CALL); e.register(JERVIS); e.register(CONFIG); BINDS.values().forEach(e::register); });
        bus.addListener((ModelEvent.RegisterGeometryLoaders e) -> e.register(ExoArmors.id("mesh"), MeshModel.LOADER)); bus.addListener(Meshes::lots); bus.addListener(ThermalFx::shaders); bus.addListener((ModelEvent.ModifyBakingResult e) -> e.getModels().replaceAll(Covers::wrap));
        bus.addListener((RegisterColorHandlersEvent.Block e) -> Covers.colors(e)); bus.addListener((RegisterColorHandlersEvent.Item e) -> Covers.colors(e));
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() { @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return NanoToolRenderer.get(); } }, Reg.NANO_TOOL.get()));
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() { @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return CaseFx.Item.get(); } }, Reg.SUITCASE.get()));
        bus.addListener((RegisterMenuScreensEvent e) -> { e.register(Reg.BENCH_MENU.get(), BenchScreen::new); e.register(Reg.GENERATOR_MENU.get(), GeneratorScreen::new); e.register(Reg.REACTOR_MENU.get(), ReactorScreen::new); e.register(Reg.DOCK_MENU.get(), DockScreen::new); e.register(Reg.CRATE_MENU.get(), CrateScreen::new); });
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerBelow(VanillaGuiLayers.CHAT, ExoArmors.id("hud"), Hud::render));
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> { for (SuitType t : SuitType.values()) e.registerLayerDefinition(ExoSuitModel.layer(t), () -> ExoSuitModel.build(t)); e.registerLayerDefinition(DockModel.LAYER, () -> ExoSuitModel.build("dock", new ArrayList<>())); e.registerLayerDefinition(DockModel.NANO, () -> ExoSuitModel.build("nano_dock", new ArrayList<>())); e.registerLayerDefinition(CaseFx.LAYER, () -> ExoSuitModel.build("case", new ArrayList<>())); e.registerLayerDefinition(ServerModel.LAYER, () -> ExoSuitModel.build("server", new ArrayList<>())); e.registerLayerDefinition(FabModel.ONE, () -> ExoSuitModel.build("fab1", new ArrayList<>())); e.registerLayerDefinition(FabModel.TWO, () -> ExoSuitModel.build("fab2", new ArrayList<>())); e.registerLayerDefinition(RackModel.FRAME, () -> ExoSuitModel.build("rack", new ArrayList<>())); e.registerLayerDefinition(RackModel.OPEN, () -> ExoSuitModel.build("mk1_open", new ArrayList<>())); for (String n : new String[]{"mk15_open", "bee", "harpoon", "zipline"}) e.registerLayerDefinition(new net.minecraft.client.model.geom.ModelLayerLocation(ExoArmors.id(n), "main"), () -> ExoSuitModel.build(n, new ArrayList<>())); });
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(Reg.BOLT.get(), Renderers.Bolt::new);
            e.registerEntityRenderer(Reg.PIECE.get(), Renderers.Piece::new); e.registerEntityRenderer(Reg.OPEN_SUIT.get(), Renderers.OpenSuit::new); e.registerEntityRenderer(Reg.HARPOON.get(), SpecialFx.Harpoon::new); e.registerEntityRenderer(Reg.BEE.get(), SpecialFx.Bee::new); e.registerEntityRenderer(Reg.ZIPLINE.get(), ZipClient.Render::new);
            e.registerBlockEntityRenderer(Reg.SERVER_BE.get(), x -> new ServerModel(x.bakeLayer(ServerModel.LAYER))); e.registerBlockEntityRenderer(Reg.FAB_BE.get(), x -> new FabModel(x.bakeLayer(FabModel.ONE), x.bakeLayer(FabModel.TWO)));
            e.registerBlockEntityRenderer(Reg.GENERATOR_BE.get(), GeneratorModel::new);
            e.registerBlockEntityRenderer(Reg.BENCH_BE.get(), x -> new BenchModel());
            e.registerBlockEntityRenderer(Reg.DOCK_BE.get(), x -> new DockModel(x.bakeLayer(DockModel.LAYER), x.bakeLayer(DockModel.NANO))); e.registerBlockEntityRenderer(Reg.RACK_BE.get(), x -> new RackModel(x.bakeLayer(RackModel.FRAME), x.bakeLayer(RackModel.OPEN), x.bakeLayer(RackModel.OPEN_MOLE)));
        });
        bus.addListener(ClientEvents::layers); SpecialFx.setup();
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(ClientCompat::setup));
        Net.client = new Net.ClientHandler() {
            public void scan(Net.ScanReply r) { Hud.scan = r; }
            public void supply(Net.Supply s) { if (Minecraft.getInstance().player.containerMenu instanceof dev.exoarmors.block.BenchMenu m) { m.supply.clear(); m.supply.putAll(s.items()); m.queue = s.queue(); m.craftable.clear(); m.craftable.addAll(s.craftable()); } }
            public void suits(Net.Suits s) { if (Minecraft.getInstance().player.containerMenu instanceof dev.exoarmors.block.BenchMenu m) m.suits = s; }
            public void state(Net.StateSync s) { if (Minecraft.getInstance().level.getEntity(s.entity()) instanceof Player p) Suit.state(p).flags = s.flags(); }
            public void modules(net.minecraft.core.BlockPos p) { var mc = Minecraft.getInstance(); mc.setScreen(mc.level.getBlockEntity(p) instanceof dev.exoarmors.block.ServerBlockEntity ? new ServerScreen(p) : new ModuleScreen(p)); }
            public void server(Net.ServerView v) { if (Minecraft.getInstance().screen instanceof ServerScreen s) s.view(v); }
            public void pulse(Net.Pulse p) { Pulses.add(p); }
            public void charge(Net.Charge p) { Pulses.charge(p); }
            public void docks(Net.DockList d) { ClientEvents.wheel(d); }
            public void gain(Net.Gain x) { Hud.gain(x); }
            public void links(Net.LinkSync l) { ports = l.ports(); }
            public void fx(Net.Fx f) { ClientEvents.fx(f); }
            public void design(Net.DesignData d) { NanoModel.learn(d); }
            public void say(Net.JervisSay s) { JervisClient.say(s.lines(), s.tone()); }
            public void blips(Net.Blips b) { JervisClient.blips(b); }
            public void places(Net.Places p) { JervisClient.places(p); }
            public void flee(Net.Flee f) { JervisClient.flee(f); }
        };
        var g = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        g.addListener(ClientEvents::tick); g.addListener(ClientEvents::arm); g.addListener(FirstPerson::hand); g.addListener(ClientEvents::fov); g.addListener(ClientEvents::stage); g.addListener(ClientEvents::move); g.addListener(FabModel::outline); g.addListener(EnergyTips::show); g.addListener(ClientEvents::shake); g.addListener(SpecialFx::fog); g.addListener(ZipClient::click); g.addListener(HiveClient::click); g.addListener(DeepClient::bubblesOff);
        g.addListener((RenderGuiLayerEvent.Pre e) -> { // a cena da doca fica limpa
            var p = Minecraft.getInstance().player; var n = e.getName();
            if (p != null && Suit.state(p).has(SuitState.DOCKED) && n.getNamespace().equals("minecraft") && !n.equals(VanillaGuiLayers.CHAT) && !n.equals(VanillaGuiLayers.TITLE) && !n.equals(VanillaGuiLayers.DEBUG_OVERLAY)) e.setCanceled(true);
        });
        g.addListener(EventPriority.LOWEST, ClientEvents::tiltPre); g.addListener(EventPriority.HIGHEST, ClientEvents::tiltPost);
        g.addListener((RenderNameTagEvent e) -> { if (e.getEntity() instanceof Player p && Suit.state(p).has(SuitState.CLOAK)) e.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE); });
        g.addListener(EventPriority.LOWEST, ClientEvents::hidePre); g.addListener(ClientEvents::hidePost);
        g.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> { BEAMS.clear(); FlightFx.clear(); Pulses.clear(); CRACKS.clear(); staged = false; ports = List.of(); Hud.scan = null; NanoModel.clear(); JervisClient.clear(); SpecialFx.clear(); ZipClient.clear(); HeadLamp.clear(); HiveClient.clear(); DOWN.clear(); boosting = false; using = null; camera = null; });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void layers(EntityRenderersEvent.AddLayers e) {
        Meshes.reset(); ExoSuitModel.bake(e.getEntityModels()); CaseFx.bake(e.getEntityModels());
        for (PlayerSkin.Model s : e.getSkins()) if (e.getSkin(s) instanceof LivingEntityRenderer r) { r.addLayer(new ExoSuitLayer(r)); if (net.neoforged.fml.ModList.get().isLoaded("playeranimator")) r.addLayer(new AnimatorArms(r)); }
        for (EntityType<?> t : e.getEntityTypes())
            if (t != EntityType.PLAYER && e.getRenderer(t) instanceof LivingEntityRenderer r && r.getModel() instanceof HumanoidModel) r.addLayer(new ExoSuitLayer(r));
    }

    private static void fx(Net.Fx f) {
        var level = Minecraft.getInstance().level;
        Entity e = level == null ? null : level.getEntity(f.entity());
        if (e == null) return;
        SuitAnim a = SuitAnim.of(e);
        if (f.kind() == 0) { BEAMS.add(new Beam(f.entity(), f.from(), f.to(), dev.exoarmors.data.Paint.light((LivingEntity) e), System.nanoTime())); a.kickR = a.kickL = 1; a.fire = 1; a.shake = 1; a.beam = a.beamO = 1; }
        else if (f.kind() == 3) { a.hit(f.to()); if (e == Minecraft.getInstance().player) Hud.blow((float) f.from().x); }
        else if (f.kind() == 4) { a.shatter = a.shatterO = 1; a.shield = a.shieldO = 0; if (e == Minecraft.getInstance().player) a.shake = .7f; }
        else if (f.kind() == 5) { float k = (float) f.from().x; a.land(k); a.shake = Math.max(a.shake, .5f + k * 1.6f); var on = dev.exoarmors.compat.Ships.block(e); CRACKS.add(new Crack(dev.exoarmors.compat.Ships.inside(level, on, f.to()).add(0, dev.exoarmors.compat.Ships.aboard(level, on) ? -.2 : 0, 0), /* num conves inclinado o pe fica um pouco acima do chao */ .9f + k * 1.5f, e.getRandom().nextFloat() * 6.28f, level.getGameTime())); if (CRACKS.size() > 24) CRACKS.remove(0); }
        else if (f.kind() == 6 || f.kind() == 7) CaseFx.begin((LivingEntity) e, a, f.from(), (int) f.to().x, (float) f.to().y, f.kind() == 7);
        else if (f.kind() == 8) SpecialFx.sonar((LivingEntity) e, (float) f.from().x, f.to());
        else if (f.kind() == 1) a.slam = 1;
        else if (f.to().x > 0) a.kickR = 1; else a.kickL = 1;
    }

    /** Os padroes do TaCZ e os nossos coincidem (R, V, H, C): com a arma na mao, a tecla dividida e dela. Quem trocar uma das duas usa tudo junto. */
    public static boolean busy(KeyMapping m) { Minecraft mc = Minecraft.getInstance(); return taken(mc, mc.player, m); }
    private static boolean taken(Minecraft mc, LocalPlayer p, KeyMapping m) {
        if (Ballistics.armed == null || m.isUnbound() || !Ballistics.armed.test(p) || !ExoConfig.get(ExoConfig.GUN_KEYS)) return false;
        for (KeyMapping k : mc.options.keyMappings) if (k.getCategory().equals("key.category.tacz") && !k.isUnbound() && k.getKey().equals(m.getKey()) && k.getKeyModifier() == net.neoforged.neoforge.client.settings.KeyModifier.NONE) return true; return false;
    }

    // ------------------------------------------------------------------ tick e voo
    private static void tick(ClientTickEvent.Post e) {
        CaseFx.dress(); Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) return;
        for (Entity x : mc.level.entitiesForRendering()) if (x instanceof LivingEntity l && (Suit.wearing(l) || x instanceof Player || CaseFx.active(x))) { SuitAnim.of(x).tick(l); trail(l); }
        Covers.tick(mc, p); Hud.tick(mc, p); SuitSounds.tick(mc); ThermalFx.tick(mc, p);
        SuitState s = Suit.state(p);
        docked(mc, p, s);
        List<Net.Key> can = available(p);
        SuitType now = Suit.core(p); if (now != worn) { worn = now; selected = CHOSEN.getOrDefault(now, Net.Key.PRIMARY); } // cada armadura lembra a propria escolha
        if (!can.contains(selected)) selected = can.isEmpty() ? Net.Key.PRIMARY : can.get(0);
        while (MENU.consumeClick()) if (mc.screen == null && !taken(mc, p, MENU) && !can.isEmpty()) openMenu(mc, p, can);
        while (CONFIG.consumeClick()) if (mc.screen == null && !taken(mc, p, CONFIG) && !s.has(SuitState.DOCKED)) configMenu(mc, p);
        while (CALL.consumeClick()) if (mc.screen == null && !taken(mc, p, CALL) && !s.has(SuitState.DOCKED) && calling == 0) calling = 1;
        if (calling > 0) { // toque: chama ou devolve; segurar: abre a roda com tudo que da para vestir
            if (!CALL.isDown()) { if (calling < HOLD) send(Net.Key.CALL, true); calling = 0; } else if (calling < HOLD && ++calling == HOLD) send(Net.Key.CALL_MENU, true);
        }
        JervisClient.maps(mc, p);
        while (JERVIS.consumeClick()) if (mc.screen == null && !taken(mc, p, JERVIS) && !s.has(SuitState.DOCKED)) { if (JervisClient.on()) JervisClient.menu(mc, p); else p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.exoarmors.fail." + (JervisServer.unlinked(p) ? "need_link" : JervisServer.carried(p) ? "need_server" : "need_jervis")).withColor(0xFF6B5A), true); }
        boolean down = mc.screen == null && USE.isDown() && !s.has(SuitState.DOCKED) && !taken(mc, p, USE);
        if (down && using == null && can.contains(selected)) { using = selected; if (selected == Net.Key.TOOLS) toolMenu(mc, p); else if (!plan(mc, p, using, USE)) send(using, true); }
        if (!down && using != null) { if (held(using)) send(using, false); using = null; }
        if (mc.screen == null && mc.options.keyAttack.isDown()) { if (marking++ % 5 == 0 && SuitType.like(Suit.core(p), SuitType.MK3)) for (Entity x : mc.level.entitiesForRendering()) if (x instanceof dev.exoarmors.entity.ExoBolt q && q.kind() == dev.exoarmors.entity.ExoBolt.DRONE && q.getOwner() == p) { send(Net.Key.MARK, true); break; } } else marking = 0; // aponta o alvo dos zangoes
        while (USE.consumeClick()) {} // o pressionar ja foi tratado acima
        for (var e2 : BINDS.entrySet()) { // atalhos diretos: mesma acao, sem passar pela roda
            Net.Key k = e2.getKey(); KeyMapping m = e2.getValue(); boolean on = !m.isUnbound() && mc.screen == null && m.isDown() && !s.has(SuitState.DOCKED) && !taken(mc, p, m); while (m.consumeClick()) {}
            if (on && DOWN.add(k)) { if (!can.contains(k) && !(k == Net.Key.REACTOR && dev.exoarmors.block.ReactorMenu.has(p))) { if (Suit.wearing(p)) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.exoarmors.fail.not_here").withColor(0xFF6B5A), true); } else if (k == Net.Key.TOOLS) toolMenu(mc, p, m); else if (!plan(mc, p, k, m)) send(k, true); }
            if (!on && DOWN.remove(k) && held(k)) send(k, false);
        }
        // MK1: agachar + pular solta o vapor. MK2 e MK3: pular duas vezes levanta voo, como no criativo.
        boolean jump = p.input.jumping;
        if (jump && !jumped && mc.screen == null) {
            if (SuitType.like(Suit.core(p), SuitType.MK1) && !Mole.worn(p) && p.input.shiftKeyDown) send(Net.Key.STEAM_JUMP, true);
            else if (!ZipClient.riding() && Suit.canFly(p) && !s.has(SuitState.FLIGHT) && !p.isCreative() && !p.isInWater()) { if (tap > 0) { send(Net.Key.FLIGHT, true); tap = 0; } else tap = 8; }
        }
        jumped = jump; if (tap > 0) tap--;
        if (SuitType.like(Suit.core(p), SuitType.MK3) && Suit.core(p).secondary == null && p.getCooldowns().getCooldownPercent(p.getItemBySlot(EquipmentSlot.CHEST).getItem(), 0) > .96f) SuitAnim.of(p).drones = 0;
        boolean fly = s.has(SuitState.FLIGHT) && p.getAbilities().flying && Suit.canFly(p);
        Vec3 auto = JervisClient.pilot(mc, p); SuitAnim.of(p).steer(p, auto == null ? Float.NaN : JervisClient.headingYaw, JervisClient.headingPitch); boolean b = auto != null && auto.lengthSqr() > .3 || fly && mc.options.keySprint.isDown() && p.input.forwardImpulse > 0;
        if (b != boosting) { send(Net.Key.BOOST, boosting = b); vel = p.getDeltaMovement(); }
        if (auto != null) { p.setDeltaMovement(auto); p.resetFallDistance(); vel = auto; }
        else if (SuitAnim.of(p).planted()) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0); // crava no lugar
        else if (b && s.has(SuitState.BOOST) && !Deep.worn(p)) {
            double sp = ExoConfig.get(ExoConfig.of(Suit.core(p)).flightSpeed);
            if (p.horizontalCollision) vel = vel.scale(.4);
            vel = vel.lerp(p.getLookAngle().scale(sp), .11);
            p.setDeltaMovement(vel); p.resetFallDistance();
        }
        else if (fly && Deep.worn(p)) { DeepClient.fly(p, b && s.has(SuitState.BOOST)); if (p.input.jumping && p.tickCount % 20 == 0 && Deep.height(p, Deep.ceiling() + 2) > Deep.ceiling() - 1) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.exoarmors.ceiling", Deep.ceiling()).withColor(0xFFC23C), true); }
        if (!fly || !Deep.worn(p)) DeepClient.rest(p); DeepClient.settle(p); ZipClient.tick(mc, p); HeadLamp.tick(mc); SpecialFx.alarm(p); if (!Hive.worn(p)) HiveClient.reset();
    }
    /** A Operaria escolhe a obra aqui mesmo, sem passar pelo servidor. */
    private static boolean plan(Minecraft mc, LocalPlayer p, Net.Key k, KeyMapping key) { if (!Hive.worn(p) || k != Net.Key.PRIMARY && k != Net.Key.SECONDARY) return false; if (k == Net.Key.PRIMARY) HiveClient.press(p); else HiveClient.menu(mc, p, key); return true; }
    // ------------------------------------------------------------------ menu radial
    static List<Net.Key> available(LocalPlayer p) {
        SuitType t = Suit.core(p); List<Net.Key> l = new ArrayList<>();
        SuitType h = Suit.at(p, EquipmentSlot.HEAD);
        if (t != null) {
            l.add(Net.Key.PRIMARY);
            if (t != SuitType.MK25 && (t.secondary != null || !SuitType.like(t, SuitType.MK3) || dev.exoarmors.data.Research.feature(p, dev.exoarmors.data.Research.DRONES))) l.add(Net.Key.SECONDARY);
            if (t == SuitType.MK15) l.add(Net.Key.ZIPLINE); if (t == SuitType.MK26) { l.add(Net.Key.HARPOON); l.add(Net.Key.SONAR); } if (SuitType.fights(t)) l.add(Net.Key.BEAM);
            if (Suit.canFly(p)) l.add(Net.Key.FLIGHT);
            if (t == SuitType.MK15 || dev.exoarmors.data.Research.feature(p, dev.exoarmors.data.Research.MINING)) l.add(Net.Key.MINING);
            if (h != null && !SuitType.like(h, SuitType.MK1) && dev.exoarmors.data.Research.feature(p, dev.exoarmors.data.Research.NIGHT_VISION)) l.add(Net.Key.NIGHT_VISION);
            if (SuitServer.canShield(p)) l.add(Net.Key.SHIELD);
            if (t == SuitType.MK4) { if (ExoConfig.get(ExoConfig.NANO_TOOLS)) l.add(Net.Key.TOOLS); l.add(Net.Key.CLOAK); if (dev.exoarmors.data.Modules.active(p, dev.exoarmors.data.SuitModule.SPACE_SHIFT) > 0) l.add(Net.Key.SHIFT); if (dev.exoarmors.data.Research.feature(p, dev.exoarmors.data.Research.SHIELD)) l.add(Net.Key.DOME); }
            if (SuitServer.canThermal(p)) l.add(Net.Key.THERMAL); if (SuitType.lamp(h)) l.add(Net.Key.LAMP);
        }
        l.sort(Comparator.comparingInt(KIN::indexOf));
        return l;
    }
    static boolean active(Player p, Net.Key k) {
        SuitState s = Suit.state(p);
        return switch (k) { case FLIGHT -> s.has(SuitState.FLIGHT); case MINING -> Mole.worn(p) ? Mole.mode(s) < 2 : s.has(SuitState.MINING); case NIGHT_VISION -> s.has(SuitState.NIGHT_VISION); case SHIELD -> s.has(SuitState.SHIELD); case CLOAK -> s.has(SuitState.CLOAK); case SHIFT -> s.has(SuitState.SHIFTING); case TOOLS -> s.tool() != 1; case DOME -> s.has(SuitState.DOME); case LAMP -> s.has(SuitState.LAMP); case SONAR -> s.has(SuitState.SONAR); case THERMAL -> s.has(SuitState.THERMAL); case REACTOR -> dev.exoarmors.data.Reactor.of(p.getItemBySlot(EquipmentSlot.CHEST)).out() > 0; default -> false; };
    }
    static String keyId(Net.Key k, SuitType t) {
        if (t != null && (k == Net.Key.PRIMARY && t.primary != null || k == Net.Key.SECONDARY && t.secondary != null)) return "ability." + t.key.getNamespace() + "." + k.name().toLowerCase(Locale.ROOT) + "." + t.id;
        return "ability.exoarmors." + k.name().toLowerCase(Locale.ROOT) + (k == Net.Key.PRIMARY || k == Net.Key.SECONDARY ? "." + (t == null ? "mk2" : t.base.id) : ""); }
    public static void openMenu(Minecraft mc, LocalPlayer p, List<Net.Key> can) {
        int c = Hud.accent(p); SuitType t = Suit.core(p); List<RadialScreen.Entry> l = new ArrayList<>();
        for (Net.Key k : can) l.add(new RadialScreen.Entry(named(k, t), net.minecraft.network.chat.Component.translatable(keyId(k, t) + ".info"), c, active(p, k), (g, x, y, hot) -> Hud.icon(g, icon(k), x - 12, y - 12, 24, hot ? 0xFFFFFF : c, 1)));
        mc.setScreen(new RadialScreen(net.minecraft.network.chat.Component.translatable("screen.exoarmors.radial"), l, MENU, can.size() > 9, i -> { selected = can.get(i); CHOSEN.put(t, selected); Hud.flash = 30; }).steam(SuitType.like(t, SuitType.MK1)).neon(SuitType.like(t, SuitType.MK3)));
    }
    /** Nome da habilidade e, se houver, a tecla propria dela. */
    private static net.minecraft.network.chat.Component named(Net.Key k, SuitType t) { var n = net.minecraft.network.chat.Component.translatable(keyId(k, t)); KeyMapping m = BINDS.get(k); return m == null || m.isUnbound() ? n : n.append("  [").append(m.getTranslatedKeyMessage()).append("]"); }
    /** Ajustes: HUD, modulos, reator, carregador e atalhos. Os que nao servem para esta armadura nao aparecem. */
    public static void configMenu(Minecraft mc, LocalPlayer p) {
        SuitType t = Suit.core(p); int c = t == null ? 0x46D6C4 : Hud.accent(p); List<RadialScreen.Entry> l = new ArrayList<>(); List<Runnable> go = new ArrayList<>();
        entry(l, go, "hud", 7, 0x9AA8B6, false, () -> mc.setScreen(new HudScreen()));
        if (Arrays.stream(Suit.SLOTS).anyMatch(q -> !dev.exoarmors.data.Modules.of(p.getItemBySlot(q)).levels().isEmpty())) entry(l, go, "modules", 6, 0x46D6C4, false, () -> mc.setScreen(new ModuleScreen(null)));
        if (dev.exoarmors.block.ReactorMenu.has(p)) entry(l, go, "reactor", icon(Net.Key.REACTOR), 0x9BE84A, active(p, Net.Key.REACTOR), () -> send(Net.Key.REACTOR, true));
        if (dev.exoarmors.data.Modules.of(p.getItemBySlot(EquipmentSlot.LEGS)).levels().containsKey(dev.exoarmors.data.SuitModule.WIRELESS)) entry(l, go, "charger", 15, 0xFFC23C, dev.exoarmors.data.Modules.active(p, dev.exoarmors.data.SuitModule.WIRELESS) > 0, () -> mc.setScreen(new ChargerScreen()));
        entry(l, go, "keys", 16, c, false, () -> mc.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(null, mc.options)));
        mc.setScreen(new RadialScreen(net.minecraft.network.chat.Component.translatable("screen.exoarmors.config"), l, CONFIG, false, i -> go.get(i).run()).steam(SuitType.like(t, SuitType.MK1)).neon(SuitType.like(t, SuitType.MK3)));
    }
    private static void entry(List<RadialScreen.Entry> l, List<Runnable> go, String k, int icon, int c, boolean on, Runnable r) { l.add(new RadialScreen.Entry(net.minecraft.network.chat.Component.translatable("config.exoarmors." + k), net.minecraft.network.chat.Component.translatable("config.exoarmors." + k + ".info"), c, on, (g, x, y, hot) -> Hud.icon(g, icon, x - 12, y - 12, 24, hot ? 0xFFFFFF : c, 1))); go.add(r); }
    /** Em que a mao da MK4 se molda. */
    static void toolMenu(Minecraft mc, LocalPlayer p) { toolMenu(mc, p, USE); }
    private static void toolMenu(Minecraft mc, LocalPlayer p, KeyMapping key) {
        SuitState s = Suit.state(p); int c = Hud.accent(p); List<RadialScreen.Entry> l = new ArrayList<>();
        for (int i = 0; i < 2; i++) { int k = i; l.add(new RadialScreen.Entry(net.minecraft.network.chat.Component.translatable("nano.exoarmors.tool." + (i == 0 ? "auto" : "off")), net.minecraft.network.chat.Component.translatable("nano.exoarmors.tool." + (i == 0 ? "auto" : "off") + ".info"), i == 0 ? c : 0x9AA8B6, s.tool() == i, NanoIcons.radial(k, k == 0 ? c : 0x8A98A6))); }
        for (int i = 0; i < dev.exoarmors.item.NanoToolItem.KINDS; i++) { l.add(new RadialScreen.Entry(net.minecraft.network.chat.Component.translatable("item.exoarmors.nano_tool." + dev.exoarmors.item.NanoToolItem.NAMES[i]), net.minecraft.network.chat.Component.translatable("nano.exoarmors.tool.fixed"), c, s.tool() == i + 2, NanoIcons.radial(NanoIcons.TOOL + i, c))); }
        int now = s.precision(); l.add(new RadialScreen.Entry(net.minecraft.network.chat.Component.translatable("nano.exoarmors.precision." + now), net.minecraft.network.chat.Component.translatable("nano.exoarmors.precision.info"), 0xFFD27A, now > 0, NanoIcons.radial(NanoIcons.PRECISION + now, 0xFFD27A)));
        mc.setScreen(new RadialScreen(net.minecraft.network.chat.Component.translatable("ability.exoarmors.tools"), l, key, true, i -> PacketDistributor.sendToServer(i < 10 ? new Net.ToolPick(i, now) : new Net.ToolPick(s.tool(), (now + 1) % 3))).neon(true));
    }
    /** Mais de uma armadura chamavel: escolhe enquanto segura a tecla de uso. */
    private static void wheel(Net.DockList d) {
        Minecraft mc = Minecraft.getInstance(); if (mc.player == null || mc.screen != null) return;
        List<RadialScreen.Entry> l = new ArrayList<>();
        for (Net.DockEntry e : d.docks()) {
            SuitType t = e.suit(); if (t == null) continue; boolean core = e.bay() == SuitServer.CORE, bag = e.bay() == SuitServer.CASE, worn = e.bay() == SuitServer.WORN;
            boolean here = e.pos().dimension() == mc.level.dimension();
            String where = here ? dev.exoarmors.compat.Ships.away(mc.level, e.pos().pos()) ? net.minecraft.network.chat.Component.translatable("screen.exoarmors.wheel.ship").getString() : (int) Math.sqrt(dev.exoarmors.compat.Ships.distanceSqr(mc.level, e.pos().pos(), mc.player.position())) + " m" : e.pos().dimension().location().getPath();
            if (!e.name().isEmpty()) where = e.name() + ", " + where; String at = where;
            l.add(new RadialScreen.Entry(worn ? net.minecraft.network.chat.Component.translatable("screen.exoarmors.wheel.worn", t.title()) : e.favorite() ? net.minecraft.network.chat.Component.literal("\u2605 ").append(t.title()) : t.title(), net.minecraft.network.chat.Component.translatable("screen.exoarmors.wheel.info", e.percent(), e.pieces(), core || worn || bag ? net.minecraft.network.chat.Component.translatable("screen.exoarmors.wheel." + (bag ? "case" : core ? "core" : "on")) : at), e.paint().light(), false,
                    (g, x, y, hot) -> SuitPreview.draw(g, t, e.paint(), x, y, hot ? 23 : 19, hot ? (System.currentTimeMillis() % 4000) / 4000f * 360 : 20)));
        }
        mc.setScreen(new RadialScreen(net.minecraft.network.chat.Component.translatable("screen.exoarmors.wheel"), l, CALL, true, i -> PacketDistributor.sendToServer(new Net.CallFrom(d.docks().get(i).pos(), d.docks().get(i).bay()))));
    }

    // ------------------------------------------------------------------ doca e movimento
    /** Num navio: o centro da doca, ou a MK1 aberta em que o jogador esta. */
    private static Vec3 berth(LocalPlayer p, SuitState s) {
        if (s.has(SuitState.RACK)) { for (var o : p.level().getEntitiesOfClass(dev.exoarmors.entity.OpenSuitEntity.class, p.getBoundingBox().inflate(1.5))) if (p.getUUID().equals(o.wearer())) return o.position(); return null; }
        var at = dev.exoarmors.compat.Ships.block(p); var root = dev.exoarmors.block.Moved.root(p.level().getBlockState(at), at); return root != null && p.level().getBlockEntity(root) instanceof dev.exoarmors.block.DockBlockEntity d ? dev.exoarmors.compat.Ships.real(p.level(), d.stand()) : null;
    }
    private static void docked(Minecraft mc, LocalPlayer p, SuitState s) {
        if (s.has(SuitState.DOCKED) && !s.has(SuitState.FOLDING)) { // a cena da maleta fica na camera que o jogador estiver usando
            Float front = SuitAnim.facing(p, s);
            if (!staged && front != null) { // enquadra uma vez; dali em diante o mouse gira a camera em volta do jogador
                staged = true; stageYaw = front;
                if (ExoConfig.get(ExoConfig.DOCK_CAMERA)) { camera = mc.options.getCameraType(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); look(p, front + 180 + (s.has(SuitState.RACK) ? 32 : 0), 12); }
            }
            var rack = s.has(SuitState.RACK) ? rackOf(p) : null;
            Vec3 spot = rack != null ? rack.real(rack.spot(dev.exoarmors.block.RackBlockEntity.HANG)) : dev.exoarmors.compat.Ships.riding(p) ? berth(p, s) : null;
            if (spot != null) { // desliza ate o ponto exato em que a armadura fecha
                Vec3 go = spot.subtract(p.position());
                double k = Math.min(1, .3 / Math.max(.001, Math.sqrt(go.x * go.x + go.z * go.z)));
                p.setDeltaMovement(go.x * k, p.getDeltaMovement().y, go.z * k);
            }
        } else if (staged) { staged = false; if (camera != null) { mc.options.setCameraType(camera); camera = null; look(p, stageYaw, 0); } } // sai olhando para a frente da doca
    }
    private static boolean staged; private static float stageYaw;
    private static void look(LocalPlayer p, float yaw, float pitch) { p.setYRot(yaw); p.setXRot(pitch); p.yRotO = yaw; p.xRotO = pitch; }
    /** Quanto os olhos descem no pouso, em blocos. */
    public static float dip(Entity e, boolean detached, float pt) { return e instanceof Player p && ExoConfig.get(ExoConfig.CAMERA_SHAKE) ? SuitAnim.of(p).landing(pt) * (detached ? .3f : .62f) : 0; }
    static dev.exoarmors.block.RackBlockEntity rackOf(Player p) {
        var r = RACKS.get(p); if (r != null && !r.isRemoved() && p.getUUID().equals(r.wearer)) return r;
        var on = dev.exoarmors.compat.Ships.block(p); for (var q : net.minecraft.core.BlockPos.betweenClosed(on.offset(-4, -2, -4), on.offset(4, 2, 4))) if (p.level().getBlockEntity(q) instanceof dev.exoarmors.block.RackBlockEntity k && p.getUUID().equals(k.wearer)) { RACKS.put(p, k); return k; }
        return null;
    }
    private static void move(MovementInputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance(); var in = e.getInput();
        if (Suit.state(e.getEntity()).has(SuitState.DOCKED)) { in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false; in.forwardImpulse = in.leftImpulse = 0; }
        else if (SuitAnim.of(e.getEntity()).planted()) { in.up = in.down = in.left = in.right = in.jumping = false; in.forwardImpulse = in.leftImpulse = 0; } // o peso prende no chao por um instante
        else if (Walker.on()) Walker.input(e.getEntity(), in);
        else if (mc.screen instanceof RadialScreen) { // continua andando com o menu aberto
            in.up = held(mc.options.keyUp); in.down = held(mc.options.keyDown); in.left = held(mc.options.keyLeft); in.right = held(mc.options.keyRight); in.jumping = held(mc.options.keyJump); in.shiftKeyDown = held(mc.options.keyShift);
            float k = in.shiftKeyDown && !e.getEntity().getAbilities().flying ? .3f : 1; in.forwardImpulse = (in.up == in.down ? 0 : in.up ? 1 : -1) * k; in.leftImpulse = (in.left == in.right ? 0 : in.left ? 1 : -1) * k;
        }
    }
    private static boolean held(KeyMapping k) { return k.getKey().getType() == InputConstants.Type.KEYSYM && k.getKey().getValue() > 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), k.getKey().getValue()); }
    private static void shake(ViewportEvent.ComputeCameraAngles e) {
        CaseFx.gaze(e); var p = Minecraft.getInstance().player; if (p == null || !ExoConfig.get(ExoConfig.CAMERA_SHAKE)) return;
        SuitAnim a = SuitAnim.of(p); float t = p.tickCount + (float) e.getPartialTick(), k = a.shake * 2.6f + a.charge * a.charge * .45f;
        float land = a.landing((float) e.getPartialTick()); if (land > 0) e.setPitch(Math.min(90, e.getPitch() + land * (6 + 9 * a.landForce) * a.bow((float) e.getPartialTick())));
        float roll = SuitAnim.l((float) e.getPartialTick(), a.bankO, a.bank) * a.wings; if (Minecraft.getInstance().options.getCameraType().isFirstPerson() && Math.abs(roll) > .05f) e.setRoll(e.getRoll() + roll * .2f);
        if (k < .01f) return;
        e.setPitch(e.getPitch() + Mth.sin(t * 2.9f) * k); e.setYaw(e.getYaw() + Mth.sin(t * 2.3f + 1) * k * .7f); e.setRoll(e.getRoll() + Mth.sin(t * 1.9f) * k * .8f);
    }
    static void send(Net.Key k, boolean on) { if (k == Net.Key.ZIPLINE && on) ZipClient.fired(); PacketDistributor.sendToServer(new Net.Input(k.ordinal(), on)); }

    private static void trail(LivingEntity e) {
        if (!(e instanceof Player p) || Suit.core(e) == null) return;
        SuitState s = Suit.state(p);
        var r = e.getRandom();
        SuitType t = Suit.core(e);
        if (SuitType.like(t, SuitType.MK1) && !s.has(SuitState.FIRING) && e.tickCount % 9 == 0) { // fumaca das chamines
            Vec3 b = Vec3.directionFromRotation(0, p.yBodyRot).scale(-.38);
            e.level().addParticle(ParticleTypes.SMOKE, e.getX() + b.x, e.getY() + 2.05, e.getZ() + b.z, 0, .05, 0);
        }
        if (!s.has(SuitState.FLIGHT) || e.onGround()) return;
        SuitAnim a = SuitAnim.of(e);
        Vec3 up = new Vec3(0, 1, 0), dir = up.lerp(e.getLookAngle(), a.boost).normalize(), side = Vec3.directionFromRotation(0, p.yBodyRot + 90).scale(.13);
        Vec3 feet = e.position().add(0, .9, 0).subtract(dir.scale(.95));
        int light = dev.exoarmors.data.Paint.light(e);
        var dust = new DustParticleOptions(new Vector3f((light >> 16 & 255) / 255f, (light >> 8 & 255) / 255f, (light & 255) / 255f), 1);
        if (a.boost < .4f && e.tickCount % 4 == 0) for (int i = -1; i <= 1; i += 2) { // os jatos sao desenhados; aqui, so um pouco de vapor
            Vec3 q = feet.add(side.scale(i)), v = dir.scale(-.18 - a.boost * .25);
            e.level().addParticle(ParticleTypes.CLOUD, q.x, q.y, q.z, v.x + r.nextGaussian() * .01, v.y, v.z + r.nextGaussian() * .01);
            e.level().addParticle(dust, q.x, q.y, q.z, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ poses
    public static void pose(Player p, HumanoidModel<?> m, float age, float pitch) {
        if (LEANED.remove(m)) m.body.z = m.head.z = 0; // o jogo nao zera estes dois
        float at = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); SuitAnim now = SuitAnim.of(p); if (now.foldAge >= 0 && (now.foldMode == dev.exoarmors.CaseServer.GROUND || now.foldMode == dev.exoarmors.CaseServer.DOCK) && CaseFx.pose(now, m, at)) return;
        if (Suit.state(p).has(SuitState.DOCKED)) { // parado e reto enquanto os bracos trabalham
            boolean walk = Suit.state(p).has(SuitState.RACK); // na doca MK1 as pernas continuam andando
            for (ModelPart q : walk ? new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm} : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) q.xRot = q.yRot = q.zRot = 0;
            m.hat.copyFrom(m.head); return;
        }
        if (dev.exoarmors.entity.ZiplineEntity.riding(p)) { ZipClient.pose(p, m, age); return; }
        if (Suit.core(p) == null) { if (now.foldAge >= 0) { CaseFx.pose(now, m, at); m.hat.copyFrom(m.head); } return; }
        SuitAnim a = SuitAnim.of(p); if (!Float.isNaN(a.steerYaw)) m.head.yRot = Mth.clamp(m.head.yRot, -1.25f, 1.25f); // olhando para tras no piloto automatico o pescoco tem limite
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float w = SuitAnim.l(pt, a.wingsO, a.wings), b = SuitAnim.l(pt, a.boostO, a.boost), f = SuitAnim.l(pt, a.fireO, a.fire), s = SuitAnim.l(pt, a.slamO, a.slam);
        DeepClient.pose(p, m, pt, age);
        if (w > .01f) {
            float sway = Mth.sin(age * .1f) * .05f, h = 1 - b, go = Mth.clamp(SuitAnim.l(pt, a.fwdO, a.fwd), -.35f, .6f), roll = SuitAnim.l(pt, a.bankO, a.bank) / 50, br = SuitAnim.l(pt, a.brakeO, a.brake), up = SuitAnim.l(pt, a.launchO, a.launch), arms = .1f * Mth.sin(age * .13f);
            m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, .12f + sway + go * .5f * h + b * .12f - br * .95f + up * .25f); m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, .12f - sway + go * .5f * h + b * .12f - br * .95f + up * .25f);
            m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, Mth.lerp(b, .46f + arms - up * .3f + br * .25f, .14f) + Math.max(0, roll) * (.35f + .5f * b)); m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, -Mth.lerp(b, .46f - arms - up * .3f + br * .25f, .14f) - Math.max(0, -roll) * (.35f + .5f * b));
            m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, 0); m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, 0);
            m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, (.02f + sway + go * .35f) * h - br * .5f); m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, (-.16f - sway + go * .35f) * h - br * .5f);
            m.rightLeg.zRot = Mth.lerp(w, m.rightLeg.zRot, .05f * h + roll * .12f); m.leftLeg.zRot = Mth.lerp(w, m.leftLeg.zRot, -.05f * h + roll * .12f);
            m.head.xRot -= b * tilt(p, pt) * Mth.DEG_TO_RAD * .85f;
        }
        if (f > .01f) {
            float x = -Mth.HALF_PI + m.head.xRot, y = m.head.yRot;
            boolean left = SuitType.like(Suit.core(p), SuitType.MK1), both = !SuitType.like(Suit.core(p), SuitType.MK1);
            if (both && Suit.core(p) != SuitType.MK26) { m.rightArm.xRot = Mth.lerp(f, m.rightArm.xRot, x); m.rightArm.yRot = Mth.lerp(f, m.rightArm.yRot, y); m.rightArm.zRot = Mth.lerp(f, m.rightArm.zRot, 0); }
            if (left || both) { m.leftArm.xRot = Mth.lerp(f, m.leftArm.xRot, x); m.leftArm.yRot = Mth.lerp(f, m.leftArm.yRot, y); m.leftArm.zRot = Mth.lerp(f, m.leftArm.zRot, 0); }
        }
        SpecialFx.pose(p, m, a, pt); if (s > .01f) { float k = Mth.sin(s * Mth.PI); m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -.7f - s * 1.9f); m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, 0); m.body.xRot += k * .1f; }
        float d = a.landing(pt);
        if (d > 0) { // um joelho e um punho no chao, o outro braco aberto para tras
            float lean = 1.02f * d, up = 12 * (1 - Mth.cos(lean)), fw = -12 * Mth.sin(lean), sx = 2 * Mth.cos(lean), sz = 2 * Mth.sin(lean), bow = a.bow(pt); LEANED.add(m);
            m.body.xRot = Mth.lerp(d, m.body.xRot, 1.02f); m.body.yRot = Mth.lerp(d, m.body.yRot, 0); m.body.y = up; m.body.z = fw; m.head.y = up; m.head.z = fw;
            m.head.xRot = Mth.lerp(d, m.head.xRot, Mth.lerp(bow, -.12f, .95f)); m.head.yRot *= 1 - d * bow;
            for (ModelPart q : new ModelPart[]{m.rightArm, m.leftArm}) { q.y = Mth.lerp(d, q.y, up + sx); q.z = Mth.lerp(d, q.z, fw + sz); }
            m.rightArm.y += 1.6f * d; turn(m.rightArm, d, -.16f, 0, .1f); turn(m.leftArm, d, 1.25f, 0, -.72f);
            turn(m.rightLeg, d, .86f, .06f, .07f); turn(m.leftLeg, d, -1.42f, -.12f, -.05f);
        }
        CaseFx.pose(a, m, pt); m.hat.copyFrom(m.head);
    }
    static void leaned(HumanoidModel<?> m) { LEANED.add(m); }
    private static final Set<HumanoidModel<?>> LEANED = Collections.newSetFromMap(new WeakHashMap<>());
    private static void turn(ModelPart q, float k, float x, float y, float z) { q.xRot = Mth.lerp(k, q.xRot, x); q.yRot = Mth.lerp(k, q.yRot, y); q.zRot = Mth.lerp(k, q.zRot, z); }
    /** Inclinacao do corpo em impulso: 90 graus deitado ao voar na horizontal. */
    private static float tilt(Player p, float pt) { SuitAnim a = SuitAnim.of(p); return Mth.clamp(90 + SuitAnim.l(pt, a.noseO, a.nose), 5, 175) * .88f; }

    private static float bodyTilt(Player p, float pt) {
        SuitAnim a = SuitAnim.of(p);
        float b = SuitAnim.l(pt, a.boostO, a.boost), w = SuitAnim.l(pt, a.wingsO, a.wings);
        if (w < .01f) return 0;
        return Mth.lerp(b * b * (3 - 2 * b), Mth.clamp(SuitAnim.l(pt, a.fwdO, a.fwd) * 52, -18, 28) * w - 16 * SuitAnim.l(pt, a.brakeO, a.brake), tilt(p, pt)); // sai do pairar para o impulso numa curva so
    }
    private static final Set<Player> TILTED = Collections.newSetFromMap(new WeakHashMap<>());
    private static void tiltPre(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity(); if (dev.exoarmors.entity.ZiplineEntity.riding(p)) { e.getPoseStack().pushPose(); TILTED.add(p); ZipClient.hang(p, e.getPoseStack(), e.getPartialTick()); return; }
        if (Suit.core(p) == null) return;
        float t = bodyTilt(p, e.getPartialTick()), down = SuitAnim.of(p).landing(e.getPartialTick()) * 5.7f / 16 * .9375f;
        SuitAnim a = SuitAnim.of(p); float w = SuitAnim.l(e.getPartialTick(), a.wingsO, a.wings), b = SuitAnim.l(e.getPartialTick(), a.boostO, a.boost), roll = SuitAnim.l(e.getPartialTick(), a.bankO, a.bank), bob = Mth.sin((p.tickCount + e.getPartialTick()) * .085f) * .045f * w * (1 - b);
        if (Math.abs(t) < .1f && down <= 0 && w < .01f && Math.abs(roll) < .1f) return;
        float yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
        PoseStack ps = e.getPoseStack();
        ps.pushPose(); TILTED.add(p);
        ps.translate(0, .95 - down + bob, 0); ps.mulPose(Axis.YP.rotationDegrees(-yaw)); ps.mulPose(Axis.ZP.rotationDegrees(roll * (1 - b))); ps.mulPose(Axis.XP.rotationDegrees(t)); ps.mulPose(Axis.YP.rotationDegrees(roll * b)); ps.mulPose(Axis.YP.rotationDegrees(yaw)); ps.translate(0, -.95, 0); // pairando, tomba de lado; deitado, gira no proprio eixo
    }
    private static void tiltPost(RenderPlayerEvent.Post e) { if (TILTED.remove(e.getEntity())) e.getPoseStack().popPose(); }

    // A armadura substitui o corpo: as partes cobertas somem para permitir juntas finas.
    private static void hidePre(RenderLivingEvent.Pre<?, ?> e) { NanoToolRenderer.holder = e.getEntity(); CaseFx.strip(e.getEntity(), e.getPartialTick()); hide(e.getEntity(), e.getRenderer().getModel(), false); }
    private static void hidePost(RenderLivingEvent.Post<?, ?> e) { NanoToolRenderer.holder = null; CaseFx.dress(); if (!(e.getEntity() instanceof Player)) hide(e.getEntity(), e.getRenderer().getModel(), true); }
    private static void hide(LivingEntity e, EntityModel<?> model, boolean v) {
        if (!(model instanceof HumanoidModel<?> m)) return;
        PlayerModel<?> q = model instanceof PlayerModel<?> x ? x : null; if (!v && CaseFx.inside) { set(false, m.head, m.hat, m.body); if (q != null) set(false, q.jacket); } // o tronco taparia a vista
        if (Suit.at(e, EquipmentSlot.HEAD) != null && (v || SuitAnim.sealed(e, 0))) set(v, m.head, m.hat);
        if (Suit.core(e) != null && (v || SuitAnim.sealed(e, 1))) { set(v, m.body, m.rightArm, m.leftArm); if (q != null) set(v, q.jacket, q.rightSleeve, q.leftSleeve); }
        if (v && CaseFx.active(e)) set(true, m.head, m.hat, m.body, m.rightLeg, m.leftLeg); // o modelo do suporte e um so para todos
        SuitAnim a = SuitAnim.of(e); if (!v && a.foldAge >= 0 && (a.foldOff || Suit.core(e) == SuitType.MK25)) { // cada membro some quando a casca dele fecha, sem esperar a peca inteira
            float t = CaseFx.progress(a, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)); if (CaseFx.shut(a, t, "head")) set(false, m.head, m.hat); if (CaseFx.shut(a, t, "chest")) { set(false, m.body); if (q != null) set(false, q.jacket); } if (CaseFx.shut(a, t, "right_gauntlet")) { set(false, m.rightArm); if (q != null) set(false, q.rightSleeve); } if (CaseFx.shut(a, t, "left_gauntlet")) { set(false, m.leftArm); if (q != null) set(false, q.leftSleeve); }
            if (CaseFx.shut(a, t, "right_thigh", "right_boot")) { set(false, m.rightLeg); if (q != null) set(false, q.rightPants); } if (CaseFx.shut(a, t, "left_thigh", "left_boot")) { set(false, m.leftLeg); if (q != null) set(false, q.leftPants); } if (a.foldOff) return;
        }
        if (Suit.at(e, EquipmentSlot.LEGS) != null && Suit.at(e, EquipmentSlot.FEET) != null && (v || SuitAnim.sealed(e, 2) && SuitAnim.sealed(e, 3))) { set(v, m.rightLeg, m.leftLeg); if (q != null) set(v, q.rightPants, q.leftPants); }
    }
    private static void set(boolean v, ModelPart... p) { for (ModelPart m : p) m.visible = v; }

    // ------------------------------------------------------------------ primeira pessoa e cena
    private static void arm(RenderArmEvent e) {
        SuitType t = Suit.core(e.getPlayer());
        if (t == null || !ExoConfig.get(ExoConfig.FIRST_PERSON_ARM)) return;
        ExoSuitModel m = ExoSuitModel.get(t);
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        m.rightArm.resetPose(); m.leftArm.resetPose();
        m.animate(SuitAnim.of(e.getPlayer()), pt, e.getPlayer().tickCount + pt);
        m.drawArm(e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), e.getArm() == HumanoidArm.RIGHT, ExoSuitLayer.glow(e.getPlayer().getItemBySlot(EquipmentSlot.CHEST), e.getPlayer().tickCount + pt), dev.exoarmors.data.Paint.of(e.getPlayer().getItemBySlot(EquipmentSlot.CHEST)));
        e.setCanceled(true);
    }
    private static void fov(ComputeFovModifierEvent e) {
        if (ExoConfig.get(ExoConfig.FLIGHT_FOV) && Suit.core(e.getPlayer()) != null) e.setNewFovModifier(e.getNewFovModifier() * (1 + SuitAnim.of(e.getPlayer()).boost * .22f));
    }
    private static final RenderType CRACK = RenderType.entityTranslucent(ExoArmors.id("textures/fx/crack.png")), CUT = RenderType.entityCutoutNoCull(ExoArmors.id("textures/fx/crack_lines.png")); // com shaders, so as linhas da rachadura, opacas
    /** Desenha so sobre blocos cheios com ar em cima, celula por celula, para nao flutuar em beiradas. */
    private static void cracks(MultiBufferSource.BufferSource buf, Vec3 cam, float pt) {
        var level = Minecraft.getInstance().level; long now = level.getGameTime(); CRACKS.removeIf(c -> now - c.born > CRACK_LIFE || now < c.born);
        for (Crack c : CRACKS) {
            var o = net.minecraft.core.BlockPos.containing(c.at); if (dev.exoarmors.compat.Ships.distanceSqr(level, o, cam) > 64 * 64) continue;
            float age = now - c.born + pt, r = c.size * Mth.clamp(.55f + age / 4, 0, 1), al = Mth.clamp((CRACK_LIFE - age) / 50, 0, 1) * .85f, co = Mth.cos(c.turn), si = Mth.sin(c.turn); int y = net.minecraft.core.BlockPos.containing(c.at.x, c.at.y - .01, c.at.z).getY();
            if (Meshes.packs) { if (al < .2f) continue; al = 1; } var v = buf.getBuffer(Meshes.packs ? CUT : CRACK); var ps = new PoseStack(); Pulses.put(ps, level, o, cam, pt); var m = ps.last(); // num navio, a rachadura vai com ele
            for (int bx = Mth.floor(c.at.x - r); bx <= Mth.floor(c.at.x + r); bx++) for (int bz = Mth.floor(c.at.z - r); bz <= Mth.floor(c.at.z + r); bz++) {
                var q = new net.minecraft.core.BlockPos(bx, y, bz); if (!level.getBlockState(q).isFaceSturdy(level, q, net.minecraft.core.Direction.UP) || level.getBlockState(q.above()).isSolidRender(level, q.above())) continue;
                double x0 = Math.max(bx, c.at.x - r), x1 = Math.min(bx + 1, c.at.x + r), z0 = Math.max(bz, c.at.z - r), z1 = Math.min(bz + 1, c.at.z + r); int light = LevelRenderer.getLightColor(level, q.above());
                for (double[] k : new double[][]{{x0, z0}, {x0, z1}, {x1, z1}, {x1, z0}}) {
                    float dx = (float) (k[0] - c.at.x) / r, dz = (float) (k[1] - c.at.z) / r; // gira a textura, nao o quadrado
                    v.addVertex(m, (float) (k[0] - o.getX()), (float) (y + 1.006 - o.getY()), (float) (k[1] - o.getZ())).setColor(1, 1, 1, al).setUv(.5f + (dx * co - dz * si) * .354f, .5f + (dx * si + dz * co) * .354f).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, 0, 1, 0);
                }
            }
        }
        buf.endBatch(Meshes.packs ? CUT : CRACK);
    }
    /** O feixe na visao termica: enquanto dura, e o que ha de mais quente em cena. */
    static void heat(VertexConsumer v, Vec3 cam) { long now = System.nanoTime(); for (Beam b : BEAMS) { float k = 1 - (now - b.born) / 700_000_000f; if (k <= 0) continue; ShieldFx.ribbon(v, b.from.subtract(cam), b.to.subtract(cam), .3f + .8f * k, .3f + .8f * k, 0, k, k); ShieldFx.disc(v, b.to.subtract(cam), .6f + 1.4f * k, 0, k); } }
    private static void stage(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) Meshes.frame(true); else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) Meshes.frame(false);
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) { Hud.capture(e); Energy.flush(e); ThermalFx.render(e); return; }
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES && Minecraft.getInstance().level != null) {
            Vec3 eye = e.getCamera().getPosition(); var out = Minecraft.getInstance().renderBuffers().bufferSource(); out.endLastBatch(); Meshes.flush(out); Energy.solid();
            if (!ports.isEmpty()) CouplerModel.render(new PoseStack(), out, Minecraft.getInstance().level, ports, eye, e.getPartialTick().getGameTimeDeltaPartialTick(false));
            Pulses.render(new PoseStack(), out, Minecraft.getInstance().level, eye, e.getPartialTick().getGameTimeDeltaPartialTick(false));
            CaseFx.render(out, Minecraft.getInstance(), eye, e.getPartialTick().getGameTimeDeltaPartialTick(false));
            FlightFx.render(out, Minecraft.getInstance(), eye, e.getPartialTick().getGameTimeDeltaPartialTick(false));
            if (!CRACKS.isEmpty()) cracks(out, eye, e.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition(); float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buf = mc.renderBuffers().bufferSource();
        PoseStack ps = new PoseStack(); // a rotacao da camera ja esta na matriz global neste estagio
        for (Player p : mc.level.players()) {
            SuitAnim a = SuitAnim.of(p); int rgb = dev.exoarmors.data.Paint.light(p); boolean self = p == mc.player && mc.options.getCameraType().isFirstPerson();
            float sh = SuitAnim.l(pt, a.shieldO, a.shield), ch = SuitAnim.l(pt, a.chargeO, a.charge), age = p.tickCount + pt;
            float go = 1, ret = 0; int gc = rgb; for (int i = 0; i < 4; i++) { if (Suit.at(p, Suit.SLOTS[i]) == SuitType.MK4) go = Math.min(go, SuitAnim.l(pt, a.assembleO[i], a.assemble[i])); if (a.ghost[i] > 0) { ret = Math.max(ret, SuitAnim.l(pt, a.ghostO[i], a.ghost[i])); gc = a.ghostPaint[i].light(); } }
            if ((go < 1 || ret > 0) && !self) { Vec3 c = p.getPosition(pt); ps.pushPose(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z); NanoFx.shroud(ps, buf, ret > 0 ? ret : go, age, gc, .95f, 1.85f); ps.popPose(); }
            if (sh > .01f) {
                Vec3 c = p.getPosition(pt).add(0, p.getBbHeight() * .5, 0), eye = cam.subtract(c).normalize(); List<ShieldFx.Hit> hits = new ArrayList<>();
                for (double[] h : a.hits) hits.add(new ShieldFx.Hit(new Vec3(h[0], h[1], h[2]), (float) h[3] + pt));
                ps.pushPose(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
                ShieldFx.render(ps, buf, self ? p.getViewVector(pt) : eye, sh, age, rgb, hits, self ? .3f : 1, 0); ps.popPose();
            }
            float br = SuitAnim.l(pt, a.shatterO, a.shatter);
            float dome = SuitAnim.l(pt, a.domeO, a.dome); if (dome > .01f) { // mesma malha do escudo, esticada numa cupula
                double r = Dome.radius(); Vec3 c = p.getPosition(pt).add(0, .4, 0), eye = cam.subtract(c).normalize(); List<ShieldFx.Hit> hits = new ArrayList<>(); for (double[] h : a.hits) hits.add(new ShieldFx.Hit(new Vec3(h[0], h[1], h[2]), (float) h[3] + pt)); boolean within = cam.distanceTo(c) < r;
                ps.pushPose(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z); ps.scale((float) (r / 1.02), (float) (r / 1.32), (float) (r / 1.02)); ShieldFx.render(ps, buf, eye, dome, age, rgb, hits, within ? .28f : .8f, 0); ps.popPose();
            }
            if (br > .01f) {
                Vec3 c = p.getPosition(pt).add(0, p.getBbHeight() * .5, 0); ps.pushPose(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
                ShieldFx.render(ps, buf, self ? p.getViewVector(pt) : cam.subtract(c).normalize(), 1, age, rgb, List.of(), 1, 1 - br * br); ps.popPose();
            }
            if (ch > .01f) { // esfera de carga entre as maos
                Vec3 look = p.getViewVector(pt), c = p.getEyePosition(pt).add(look.scale(self ? 1.5 : 1.05)).add(0, self ? -.42 : -.3, 0);
                float r = (.05f + .17f * ch) * (1 + .12f * Mth.sin(age * (1 + ch * 2)));
                ps.pushPose(); ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
                for (int i = 0; i < 9; i++) { // fagulhas sugadas para o centro
                    float k = 1 - (age * .06f + i * .37f) % 1, an = i * 2.4f + age * .12f, d = r + k * .7f; Vec3 o = new Vec3(Mth.cos(an), Mth.sin(an * 1.7f) * .8, Mth.sin(an));
                    ps.pushPose(); ps.translate(o.x * d, o.y * d, o.z * d); ShieldFx.trail(ps, buf, o.scale(.22 * k), .012f, rgb, (1 - k) * ch); ps.popPose();
                }
                ShieldFx.orb(ps, buf, r, rgb, .6f + .4f * ch); ps.popPose();
            }
        }
        SpecialFx.render(ps, buf, mc, cam, pt); long now = System.nanoTime();
        BEAMS.removeIf(b -> now - b.born > 700_000_000L);
        for (Beam b : BEAMS) {
            float k = 1 - (now - b.born) / 700_000_000f, w = k * k; Vec3 d = b.to.subtract(b.from); float len = (float) d.length();
            var v = Energy.to(buf); Vec3 f0 = b.from.subtract(cam), f1 = b.to.subtract(cam);
            ShieldFx.ribbon(v, f0, f1, .5f + 1.1f * w, .5f + 1.1f * w, b.color, .5f * k, .5f * k); ShieldFx.ribbon(v, f0, f1, .16f + .42f * w, .16f + .42f * w, ShieldFx.mixWhite(b.color, .3f), k, k);
            for (int i = 0; i < 2; i++) ShieldFx.ribbon(v, f0, f1, .06f + .2f * w, .06f + .2f * w, 0xFFFFFF, k, k);
            for (Vec3 q : new Vec3[]{b.from, b.to}) { ps.pushPose(); ps.translate(q.x - cam.x, q.y - cam.y, q.z - cam.z); ShieldFx.orb(ps, buf, q == b.to ? .3f + 1.1f * (1 - k) : .15f + .2f * w, b.color, k); ps.popPose(); }
            ps.pushPose(); ps.translate(b.from.x - cam.x, b.from.y - cam.y, b.from.z - cam.z);
            ps.mulPose(new Quaternionf().rotationTo(0, 0, 1, (float) (d.x / len), (float) (d.y / len), (float) (d.z / len)));
            for (float z = 1; z < len; z += 3.5f) { // aneis de choque correndo pelo feixe
                float r = .3f + (1 - k) * 1.1f, th = .035f, q = z + (1 - k) * 3; if (q > len) break;
                for (int i = 0; i < 8; i++) { ps.pushPose(); ps.translate(0, 0, q); ps.mulPose(Axis.ZP.rotationDegrees(i * 45)); float s2 = r * .414f; Renderers.box(ps, v, -s2, r, -th, s2, r + th, th, b.color, .55f * k); ps.popPose(); }
            }
            ps.popPose();
        }
        buf.endBatch(ShieldFx.ENERGY);
    }
}

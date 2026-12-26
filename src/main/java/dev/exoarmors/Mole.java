package dev.exoarmors;

import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** MK1.5 Toupeira: broca 3x3 que leva o veio inteiro, garra que sobe paredes, alguns segundos dentro da lava e um pulso que mostra minerios. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class Mole {
    public static boolean worn(LivingEntity p) { return Suit.core(p) == SuitType.MK15; }
    private static boolean live(Player p) { return worn(p) && (p.isCreative() || Suit.energy(p) > 0); }

    // ------------------------------------------------------------------ garra
    /** Ha parede ao alcance da garra, na altura do tronco. */
    public static boolean wall(Player p) {
        AABB b = p.getBoundingBox(); b = new AABB(b.minX, b.minY + .15, b.minZ, b.maxX, b.minY + Math.min(1.5, b.getYsize() - .1), b.maxZ);
        for (Direction d : Direction.Plane.HORIZONTAL) if (!p.level().noBlockCollision(p, b.move(d.getStepX() * .1, 0, d.getStepZ() * .1))) return true; return false;
    }
    /** Agarrado agora. A fisica do jogo trata isto como uma escada: Shift e andar contra a parede sobe, so Shift segura no lugar, soltar o Shift larga. */
    public static boolean clings(LivingEntity e) { return e instanceof Player p && worn(p) && !p.isSpectator() && Suit.state(p).cling > 0; }
    private static void cling(Player p, SuitState s) {
        boolean can = p.isShiftKeyDown() && !p.getAbilities().flying && !p.isPassenger() && !s.has(SuitState.RIDING) && !p.isInWater() && !p.isInLava() && !s.has(SuitState.DOCKED) && live(p), wall = can && wall(p), was = s.cling > 0; s.cling = wall && (p.horizontalCollision || !p.onGround()) ? 3 : 0;
        if (was && can && !wall && !p.onGround() && p.isLocalPlayer() && p.zza > 0) { Vec3 f = Vec3.directionFromRotation(0, p.getYRot()).scale(.22); p.setDeltaMovement(f.x, .26, f.z); } // chegou a beirada: um impulso para passar por cima dela
        if (s.cling == 0) return; double up = Math.abs(p.getY() - s.clungAt); if (up > 4) s.clungAt = p.getY(); else if (up > .85) { s.clungAt = p.getY(); SuitSteps.step(p); } // o som de andar, a cada passada
        if (p instanceof ServerPlayer q) { q.resetFallDistance(); if (q.tickCount % 10 == 0) Suit.use(q, 40); }
    }

    // ------------------------------------------------------------------ lanterna
    static void lamp(ServerPlayer p, SuitState s) { SuitType h = Suit.at(p, EquipmentSlot.HEAD); if (!SuitType.lamp(h)) return; if (!s.has(SuitState.LAMP) && !p.isCreative() && Suit.energy(p) <= 0) { SuitServer.tell(p, "energy"); return; } boolean on = !s.has(SuitState.LAMP); s.set(SuitState.LAMP, on); Net.syncState(p); SuitServer.sound(p, Reg.LAMP.get(), .6f, on ? 1.15f : .85f); p.displayClientMessage(Component.translatable("message.exoarmors.lamp." + (on ? "on" : "off")).withColor(h.color), true); }

    // ------------------------------------------------------------------ calor
    public static int limit() { return 20 * ExoConfig.get(ExoConfig.MOLE_HEAT); }
    /** Quanto do limite a lava ja levou, de 0 a 1. Conta igual nos dois lados, para o aviso na tela nao depender da rede. */
    public static float heat(Player p) { int m = limit(); return m <= 0 ? 0 : Mth.clamp(Suit.state(p).heat / (float) m, 0, 1); }
    private static void heat(Player p, SuitState s) {
        int max = limit(); boolean safe = p.isCreative() || Modules.active(p, SuitModule.THERMAL) > 0; // o Regulador Termico ja segura a lava sozinho
        if (p.isInLava() && Suit.full(p) && worn(p) && !safe) s.heat = Math.min(max, s.heat + 1); else if (s.heat > 0) s.heat = Math.max(0, s.heat - (p.isInWaterRainOrBubble() ? 8 : 2));
        if (!(p instanceof ServerPlayer q) || max <= 0) return;
        if (s.heat > 0 && s.heat < max && p.isOnFire() && !p.isInLava()) p.clearFire();
        if (s.heat >= max && !s.burnt) { s.burnt = true; SuitServer.sound(q, Reg.VENT.get(), 1, 1); SuitServer.tell(q, "overheat"); } else if (s.heat < max / 2) s.burnt = false;
    }
    /** O isolamento ainda aguenta este fogo. */
    static boolean cool(ServerPlayer p, DamageSource d) { return d.is(DamageTypeTags.IS_FIRE) && worn(p) && Suit.full(p) && limit() > 0 && Suit.state(p).heat < limit() && Suit.use(p, 20); }

    // ------------------------------------------------------------------ broca
    /** 0: 3x3 com veio; 1: so 3x3; 2: um bloco. */
    public static int mode(SuitState s) { return !s.has(SuitState.MINING) ? 0 : s.has(SuitState.AREA) ? 2 : 1; }
    static void next(ServerPlayer p, SuitState s) {
        int m = (mode(s) + 1) % 3; s.set(SuitState.MINING, m > 0); s.set(SuitState.AREA, m == 2); Net.syncState(p);
        p.displayClientMessage(Component.translatable("message.exoarmors.drill." + m).withColor(SuitType.MK15.color), true);
    }
    /** Um bloco acabou de ceder a broca: leva junto os vizinhos da face e os veios que eles tocarem. */
    static void dig(ServerPlayer p, SuitState s, BlockPos at, BlockState hit) {
        int mode = mode(s); if (s.breaking || p.isSecondaryUseActive() || mode == 2 || !ExoConfig.get(ExoConfig.ABILITIES_BREAK_BLOCKS)) return; Level3 l = new Level3(p, at, hit); List<BlockPos> area = l.area(), vein = mode == 0 ? vein(p, at, hit, area) : List.of();
        s.breaking = true;
        try {
            for (BlockPos q : area) p.gameMode.destroyBlock(q);
            if (ExoConfig.get(ExoConfig.VEIN_TO_PLAYER)) s.gather = Vec3.atCenterOf(at); for (BlockPos q : vein) { if (!p.isCreative() && Suit.energy(p) < Suit.cost(p, ExoConfig.get(ExoConfig.MINE_COST))) break; p.gameMode.destroyBlock(q); }
        } finally { s.breaking = false; s.gather = null; }
    }
    private record Level3(ServerPlayer p, BlockPos at, BlockState hit) {
        List<BlockPos> area() {
            Direction.Axis ax = p.pick(p.blockInteractionRange() + 1, 1, false) instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getDirection().getAxis() : p.getNearestViewDirection().getAxis(); float hard = hit.getDestroySpeed(p.level(), at); List<BlockPos> out = new ArrayList<>();
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (q.equals(at) || ax.choose(q.getX() - at.getX(), q.getY() - at.getY(), q.getZ() - at.getZ()) != 0) continue; BlockState b = p.level().getBlockState(q); float d = b.getDestroySpeed(p.level(), q);
                if (!b.isAir() && d >= 0 && (d <= hard + 3 || b.is(Tags.Blocks.ORES)) && !b.hasBlockEntity() && SuitServer.canMine(p, b)) out.add(q.immutable());
            }
            return out;
        }
    }
    /** Os blocos do mesmo minerio ligados aos que a broca alcancou, inclusive na diagonal. */
    private static List<BlockPos> vein(ServerPlayer p, BlockPos at, BlockState hit, List<BlockPos> area) {
        int max = ExoConfig.get(ExoConfig.VEIN_MAX); List<BlockPos> out = new ArrayList<>(); Set<BlockPos> seen = new HashSet<>(area); seen.add(at); ServerLevel l = p.serverLevel(); Map<BlockPos, BlockState> seeds = new LinkedHashMap<>(); seeds.put(at, hit); for (BlockPos q : area) seeds.put(q, l.getBlockState(q));
        for (var e : seeds.entrySet()) {
            if (!e.getValue().is(Tags.Blocks.ORES)) continue; var same = JervisServer.same(e.getValue().getBlock()); ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(e.getKey()));
            while (!open.isEmpty() && out.size() < max) for (BlockPos q0 : BlockPos.betweenClosed(open.peek().offset(-1, -1, -1), open.poll().offset(1, 1, 1))) {
                if (out.size() >= max) break; BlockPos q = q0.immutable(); if (!q.closerThan(at, 24) || !l.isLoaded(q) || !seen.add(q)) continue; BlockState b = l.getBlockState(q);
                if (same.test(b) && !b.hasBlockEntity() && SuitServer.canMine(p, b)) { out.add(q); open.add(q); }
            }
        }
        return out;
    }
    /** O que cai do veio aparece onde a broca bateu, e nao dentro da pedra. */
    @SubscribeEvent static void drops(BlockDropsEvent e) { if (e.getBreaker() instanceof ServerPlayer p && Suit.state(p).gather instanceof Vec3 v) for (var i : e.getDrops()) { i.setPos(v.x, v.y, v.z); i.setDeltaMovement(0, .1, 0); } }

    /** Tecla de uso apertada: fura o que estiver na frente, bicho ou pedra. */
    static void drill(ServerPlayer p) {
        ExoConfig.Suit c = ExoConfig.of(SuitType.MK15); SuitState s = Suit.state(p); ServerLevel l = p.serverLevel(); if (!Suit.use(p, c.primaryCost.get())) { SuitServer.stop(p, s); return; }
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(); SuitServer.sound(p, Reg.DRILL.get(), .55f, .95f + p.getRandom().nextFloat() * .1f); int hits = 0;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.4), e -> e != p && e.isAlive() && !(e instanceof Player q && !p.canHarmPlayer(q)))) { Vec3 d = e.getBoundingBox().getCenter().subtract(eye); if (d.length() - e.getBbWidth() / 2 > 3.2 || d.normalize().dot(look) < .72 || !p.hasLineOfSight(e)) continue; SuitServer.hurt(e, l.damageSources().playerAttack(p), ModuleServer.amplify(p, ExoConfig.get(c.primaryDamage).floatValue())); hits++; }
        if (hits > 0) { let(l, p, s); return; } BlockHitResult h = l.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(p.blockInteractionRange() + .5)), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        if (h.getType() == HitResult.Type.MISS) { let(l, p, s); return; } BlockPos at = h.getBlockPos(); BlockState b = l.getBlockState(at); if (!at.equals(s.drillAt)) { let(l, p, s); s.drillAt = at.immutable(); }
        float step = SuitServer.canMine(p, b) ? b.getDestroyProgress(p, l, at) : 0; if (step <= 0 || !l.mayInteract(p, at) || p.blockActionRestricted(l, at, p.gameMode.getGameModeForPlayer())) { let(l, p, s); return; }
        s.drill += step * 1.4f * c.primaryCooldown.get(); if (l.random.nextInt(2) == 0) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, b), h.getLocation().x, h.getLocation().y, h.getLocation().z, 8, .2, .2, .2, .1);
        if (s.drill < 1 && !p.isCreative()) { l.destroyBlockProgress(id(p), at, (int) (s.drill * 10)); return; } BlockPos done = at.immutable(); let(l, p, s); p.gameMode.destroyBlock(done);
    }
    /** O proprio jogador so ve rachaduras de outro numero. */
    private static int id(Player p) { return -7_000_000 - p.getId(); }
    static void let(ServerLevel l, ServerPlayer p, SuitState s) { if (s.drillAt != null) l.destroyBlockProgress(id(p), s.drillAt, -1); s.drillAt = null; s.drill = 0; }

    // ------------------------------------------------------------------ pulso sismico
    /** Para testes: veios do ultimo pulso. */
    public static int heard;
    /** Bate no chao e escuta, so bem de perto: minerios em volta aparecem marcados por alguns segundos. */
    static void pulse(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); int r = ExoConfig.get(ExoConfig.SEISMIC_RANGE); BlockPos c = p.blockPosition(); List<Net.Blip> out = new ArrayList<>(); record Find(BlockPos at, BlockState b) {} List<Find> found = new ArrayList<>();
        Net.fx(p, 1, p.position(), p.position()); SuitServer.sound(p, Reg.SEISMIC.get(), 1, 1);
        BlockState g = l.getBlockState(p.getOnPos()); if (!g.isAir()) for (int i = 0; i < 40; i++) { double a = i * Math.PI / 20; l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, g), p.getX() + Math.cos(a) * 1.8, p.getY() + .1, p.getZ() + Math.sin(a) * 1.8, 2, .1, .05, .1, .15); }
        for (int cx = c.getX() - r >> 4; cx <= c.getX() + r >> 4; cx++) for (int cz = c.getZ() - r >> 4; cz <= c.getZ() + r >> 4; cz++) {
            LevelChunk k = l.getChunkSource().getChunkNow(cx, cz); if (k == null) continue; LevelChunkSection[] ss = k.getSections();
            for (int q = 0; q < ss.length; q++) { int y0 = SectionPos.sectionToBlockCoord(k.getSectionYFromSectionIndex(q)); if (y0 > c.getY() + r || y0 + 15 < c.getY() - r || ss[q].hasOnlyAir() || !ss[q].maybeHas(b -> b.is(Tags.Blocks.ORES))) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) { BlockState b = ss[q].getBlockState(x, y, z); if (!b.is(Tags.Blocks.ORES)) continue; BlockPos at = new BlockPos((cx << 4) + x, y0 + y, (cz << 4) + z); if (at.distSqr(c) <= r * r) found.add(new Find(at, b)); } }
        }
        found.sort(Comparator.comparingDouble(f -> f.at.distSqr(c))); for (Find f : found) { if (out.size() >= 48) break; if (out.stream().anyMatch(b -> b.pos().distManhattan(f.at) <= 2 && b.icon().is(f.b.getBlock().asItem()))) continue; out.add(new Net.Blip(f.at, new ItemStack(f.b.getBlock()), JervisServer.tint(f.b.getBlock()))); } // um marcador por veio
        heard = out.size(); PacketDistributor.sendToPlayer(p, new Net.Blips(5, 240, out)); p.displayClientMessage(Component.translatable("message.exoarmors.seismic" + (out.isEmpty() ? ".none" : ""), out.size(), r).withColor(SuitType.MK15.color), true);
    }

    // ------------------------------------------------------------------ defesa debaixo da terra
    private static final net.minecraft.resources.ResourceLocation DEPTH = ExoArmors.id("mole_depth");
    /** Sem ceu a vista: em mundos com luz do sol vale a luz do ceu; no Nether e no End, haver algo por cima. */
    public static boolean buried(Player p) { BlockPos q = BlockPos.containing(p.getEyePosition()); return p.level().dimensionType().hasSkyLight() ? !p.level().canSeeSkyFromBelowWater(q) : p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, q.getX(), q.getZ()) > q.getY(); }
    /** Debaixo da terra os pontos de armadura das pecas valem em dobro. */
    private static void depth(ServerPlayer p) {
        double more = 0; if (worn(p) && buried(p)) { for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(p, s) == SuitType.MK15 && p.getItemBySlot(s).getItem() instanceof net.minecraft.world.item.ArmorItem a) more += a.getDefense(); more *= ExoConfig.get(ExoConfig.MOLE_DEPTH) - 1; }
        SuitServer.modifier(p, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, DEPTH, more, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    }

    @SubscribeEvent static void tick(PlayerTickEvent.Post e) {
        Player p = e.getEntity(); SuitState s = Suit.state(p); if (p instanceof ServerPlayer q && p.tickCount % 10 == 0) depth(q); if (p instanceof ServerPlayer q && s.has(SuitState.LAMP) && SuitType.lamp(Suit.at(p, EquipmentSlot.HEAD)) && !Suit.use(q, ExoConfig.get(ExoConfig.NIGHT_VISION_COST))) { s.set(SuitState.LAMP, false); Net.syncState(q); } if (!worn(p)) { s.cling = 0; if (s.heat > 0) s.heat = Math.max(0, s.heat - 4); if (s.drillAt != null && p instanceof ServerPlayer q) let(q.serverLevel(), q, s); return; }
        cling(p, s); heat(p, s); if (p instanceof ServerPlayer q && !s.has(SuitState.FIRING) && s.drillAt != null) let(q.serverLevel(), q, s);
    }
    private Mole() {}
}

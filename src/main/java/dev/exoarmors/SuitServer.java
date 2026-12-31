package dev.exoarmors;

import dev.exoarmors.block.DockBlockEntity;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.tags.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Toda a logica das armaduras roda aqui, no servidor; o cliente so envia teclas. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class SuitServer {
    private static final ResourceLocation MOD_FLY = ExoArmors.id("flight"), MOD_SPEED = ExoArmors.id("speed"), MOD_STEP = ExoArmors.id("step"), MOD_PUNCH = ExoArmors.id("punch");

    /** Agachado com algo na mao, o jogo ignoraria a porta do servidor. */
    @SubscribeEvent static void door(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) { if (e.getEntity().isSecondaryUseActive() && e.getLevel().getBlockState(e.getPos()).getBlock() instanceof dev.exoarmors.block.ServerBlock) { e.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE); e.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE); } }
    // ------------------------------------------------------------------ teclas
    public static void input(ServerPlayer p, Net.Key k, boolean on) {
        SuitState s = Suit.state(p);
        if (p.isSpectator() || !p.isAlive() || s.has(SuitState.DOCKED)) return;
        if (k == Net.Key.CALL) { if (on) call(p); return; } if (k == Net.Key.CALL_MENU) { if (on) callMenu(p); return; }
        if (k == Net.Key.SUIT_UP) { if (on && !Suit.wearing(p) && !(NanoServer.ready(p) && NanoServer.deploy(p, false))) CaseServer.deploy(p, CaseServer.AIR); return; } if (k == Net.Key.SUIT_OFF) { if (on && p.onGround() && !NanoServer.retract(p, false)) CaseServer.fold(p, false); return; } // o Jervis veste para voar e tira na chegada
        if (k == Net.Key.MARK) { if (on) mark(p); return; }
        if (k == Net.Key.THERMAL) { if (on) thermal(p, s); return; } if (k == Net.Key.LAMP) { if (on) Mole.lamp(p, s); return; }
        SuitType t = Suit.core(p);
        if (t == null) return;
        ExoConfig.Suit c = ExoConfig.of(t);
        switch (k) {
            case FLIGHT -> {
                if (!on) return;
                if (!Suit.canFly(p)) { tell(p, "boots"); return; }
                boolean fly = !s.has(SuitState.FLIGHT);
                if (fly && Suit.energy(p) < ExoConfig.get(c.hoverCost) * 20L && !p.isCreative()) { tell(p, "energy"); return; }
                setFlight(p, s, fly); if (fly) Awards.give(p, "flight");
            }
            case BOOST -> { if (s.set(SuitState.BOOST, on && s.has(SuitState.FLIGHT) && (t == SuitType.MK26 || Research.feature(p, Research.BOOST)))) Net.syncState(p); }
            case PRIMARY -> { if (t == SuitType.MK36) return; /* o cliente escolhe o lugar e manda Net.Build */ if (s.set(SuitState.FIRING, on)) { if (on) { s.fireTicks = 0; s.queued = true; } Net.syncState(p); } }
            case STEAM_JUMP -> { if (on && SuitType.like(t, SuitType.MK1) && t != SuitType.MK15) steamJump(p); }
            case SECONDARY -> {
                if (t == SuitType.MK36) return; if (t == SuitType.MK25) { if (on) tell(p, "case_beam"); return; }
                if (SuitType.like(t, SuitType.MK2) && t.secondary == null) charge(p, s, t, on); else if (on) secondary(p, t, c);
            }
            case BEAM -> { if (SuitType.fights(t)) charge(p, s, t, on); }
            case NIGHT_VISION -> { if (on) { SuitType h = Suit.at(p, EquipmentSlot.HEAD); if (h == null || SuitType.like(h, SuitType.MK1)) tell(p, "optics"); else toggle(p, s, SuitState.NIGHT_VISION, Research.NIGHT_VISION, "night_vision"); } }
            case SHIELD -> { if (on) { if (!SuitType.shields(t)) tell(p, "need_mk3"); else if (s.has(SuitState.BROKEN)) p.displayClientMessage(Component.translatable("message.exoarmors.fail.shield_broken", (s.shieldDown + 19) / 20).withColor(0xFF6B5A), true); else toggle(p, s, SuitState.SHIELD, t == SuitType.MK36 ? null : Research.SHIELD, "shield"); } }
            case MINING -> {
                if (!on) return; if (t == SuitType.MK15) { Mole.next(p, s); return; }
                if (!Research.feature(p, Research.MINING)) { tell(p, "locked"); return; }
                boolean area = Research.feature(p, Research.AREA) && ExoConfig.get(ExoConfig.ABILITIES_BREAK_BLOCKS);
                int mode = !s.has(SuitState.MINING) ? 1 : area && !s.has(SuitState.AREA) ? 2 : 0;
                s.set(SuitState.MINING, mode > 0); s.set(SuitState.AREA, mode == 2); Net.syncState(p);
                p.displayClientMessage(Component.translatable("message.exoarmors.mining." + mode).withColor(t.color), true);
            }
            case HARPOON -> { if (on && t == SuitType.MK26) { Item key = piece(t, ArmorItem.Type.LEGGINGS); if (p.getCooldowns().isOnCooldown(key)) return; p.getCooldowns().addCooldown(key, 8); Deep.harpoon(p); } }
            case SONAR -> { if (on && t == SuitType.MK26) Deep.loop(p, s); }
            case ZIPLINE -> { if (!on || t != SuitType.MK15) return; Item key = piece(t, ArmorItem.Type.LEGGINGS); if (p.getCooldowns().isOnCooldown(key)) return; p.getCooldowns().addCooldown(key, 30); ZiplineEntity.fire(p); }
            case TOOLS, CLOAK, SHIFT, DOME, REACTOR -> { if (on) NanoServer.key(p, s, k); }
            default -> {}
        }
    }
    /** Visao termica: de fabrica a partir da MK3; na MK2, pelo modulo. */
    public static boolean canThermal(Player p) { SuitType h = Suit.at(p, EquipmentSlot.HEAD); return h != null && (h.tier >= 3 || Modules.active(p, SuitModule.HEAT_VISION) > 0); }
    private static boolean payThermal(ServerPlayer p) { return Suit.at(p, EquipmentSlot.HEAD).tier >= 3 ? Suit.use(p, ExoConfig.get(ExoConfig.THERMAL_COST)) : Suit.drain(p, ExoConfig.get(SuitModule.HEAT_VISION.config().cost)); }
    private static void thermal(ServerPlayer p, SuitState s) {
        if (!s.has(SuitState.THERMAL)) { if (!canThermal(p)) { tell(p, "need_thermal"); return; } if (!payThermal(p)) { tell(p, "energy"); return; } }
        boolean on = !s.has(SuitState.THERMAL); s.set(SuitState.THERMAL, on); Net.syncState(p); p.playNotifySound(on ? Reg.THERMAL_ON.get() : Reg.THERMAL_OFF.get(), SoundSource.PLAYERS, .55f, 1); p.displayClientMessage(Component.translatable("message.exoarmors.thermal." + (on ? "on" : "off")).withColor(Paint.light(p)), true);
    }
    /** A Operaria ja nasce com escudo; as outras dependem da pesquisa. */
    public static boolean canShield(Player p) { SuitType t = Suit.core(p); return t == SuitType.MK36 || SuitType.shields(t) && Research.feature(p, Research.SHIELD); }
    /** Quanto o escudo desta armadura e melhor que o comum. */
    public static double shieldBonus(Player p) { return Suit.core(p) == SuitType.MK36 ? 1 + ExoConfig.get(ExoConfig.WORKER_SHIELD) : 1; }
    static void toggle(ServerPlayer p, SuitState s, int flag, String feature, String name) {
        if (feature != null && !Research.feature(p, feature)) { tell(p, "locked"); return; }
        boolean on = !s.has(flag); s.set(flag, on); if (flag == SuitState.SHIELD) s.set(SuitState.DOME, false); Net.syncState(p);
        if (flag == SuitState.SHIELD) sound(p, on ? Reg.SHIELD_UP.get() : Reg.SHIELD_DOWN.get(), .8f, 1);
        else p.playNotifySound(on ? Reg.THERMAL_ON.get() : Reg.THERMAL_OFF.get(), SoundSource.PLAYERS, .45f, 1.25f); // a mesma lente, um tom acima
        p.displayClientMessage(Component.translatable("message.exoarmors." + name + (on ? ".on" : ".off")).withColor(Paint.light(p)), true);
    }
    /** Sem energia para continuar o ataque. */
    static void stop(ServerPlayer p, SuitState s) { s.set(SuitState.FIRING, false); Net.syncState(p); tell(p, "energy"); }
    static void tell(ServerPlayer p, String why) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + why).withColor(0xFF6B5A), true); }

    public static void setFlight(ServerPlayer p, SuitState s, boolean on) {
        s.set(SuitState.FLIGHT, on); if (!on) s.set(SuitState.BOOST, false);
        modifier(p, NeoForgeMod.CREATIVE_FLIGHT, MOD_FLY, on ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (on && p.onGround()) { p.setDeltaMovement(p.getDeltaMovement().x, .55, p.getDeltaMovement().z); p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p)); } // antes do aviso de voo: no chao, o cliente o cancelaria
        p.getAbilities().flying = on;
        p.onUpdateAbilities();
        s.grace = 20;
        sound(p, on ? Reg.FLIGHT_START.get() : Reg.FLIGHT_STOP.get(), .7f, 1.1f - .06f * (Suit.core(p) == null ? 1 : Suit.core(p).tier - 1));
        Net.syncState(p);
    }
    /** Desliga voo e disparos antes de a doca assumir o jogador. */
    public static void ground(ServerPlayer p) {
        SuitState s = Suit.state(p);
        if (s.has(SuitState.FLIGHT)) setFlight(p, s, false);
        s.set(SuitState.FIRING | SuitState.CHARGING | SuitState.BOOST, false); Net.syncState(p);
    }
    public static void modifier(LivingEntity e, Holder<Attribute> a, ResourceLocation id, double v, AttributeModifier.Operation op) {
        AttributeInstance i = e.getAttribute(a);
        if (i == null) return;
        AttributeModifier m = i.getModifier(id);
        if (v == 0) { if (m != null) i.removeModifier(id); }
        else if (m == null || m.amount() != v) i.addOrUpdateTransientModifier(new AttributeModifier(id, v, op));
    }
    /** Poe o jogador num ponto sem mexer para onde ele olha. */
    public static void place(ServerPlayer p, Vec3 v) { p.teleportTo(p.serverLevel(), v.x, v.y, v.z, java.util.EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT), p.getYRot(), p.getXRot()); }

    // ------------------------------------------------------------------ pouso
    /** O servidor nao conhece a velocidade real do jogador: mede pela altura entre ticks. */
    private static void dive(ServerPlayer p, SuitState s) {
        double v = Double.isNaN(s.lastY) ? 0 : s.lastY - p.getY(), go = Double.isNaN(s.lastY) ? 0 : Math.sqrt(p.distanceToSqr(s.lastX, s.lastY, s.lastZ)); s.lastX = p.getX(); s.lastY = p.getY(); s.lastZ = p.getZ();
        boolean air = s.has(SuitState.FLIGHT) || p.getAbilities().flying && Suit.canFly(p); // no criativo o voo pode ser o do proprio jogo
        if (!air && s.aloft && !p.onGround() && go <= 8 && ++s.off < 4) return; // o aviso de que o voo acabou pode chegar antes do de que tocou o chao
        s.off = 0; if (go > 8 || !air) { if (!air && s.aloft && p.onGround()) slam(p, s, Suit.core(p)); s.aloft = false; s.dive = s.drop = s.rush = 0; s.dash = 0; return; } // teleporte ou no chao
        s.aloft = true; s.rush = Math.max(go, s.rush * .8); if (s.has(SuitState.BOOST) || go > .8) s.dash = 8; else if (s.dash > 0) s.dash--;
        s.dive = Math.max(v, s.dive * .8); if (v > .02) { s.drop += v; s.still = 0; } else if (!p.onGround() && (v < -.02 || ++s.still > 4)) s.drop = 0; // um tick sem pacote do cliente nao conta como parada
    }
    /** Chegou ao chao mergulhando: impacto proporcional a velocidade. */
    private static void slam(ServerPlayer p, SuitState s, SuitType t) {
        double v = s.dive, h = s.drop; boolean crash = s.dash > 0 && s.rush > .45 && v > .05 && h > .5; // de cara no chao, em qualquer angulo
        if (crash) v = Math.max(v, s.rush * .75); s.dive = s.drop = s.rush = 0; s.aloft = false; s.dash = 0;
        if (t == null || !ExoConfig.get(ExoConfig.HERO_LANDING) || !(crash || v >= .28 && h >= 2.5 || v >= .2 && h >= 6) || p.isInWater()) return;
        float k = (float) Mth.clamp((v - .28) / .95, 0, 1); ServerLevel l = p.serverLevel();
        BlockPos feet = dev.exoarmors.compat.Ships.block(p), under = feet.equals(p.blockPosition()) ? p.getOnPos() : feet.below(); BlockState g = l.getBlockState(under);
        push(p, Vec3.ZERO);
        Net.fx(p, 5, new Vec3(k, 0, 0), p.position());
        if (!g.isAir()) for (int i = 0; i < 28; i++) { // anel de terra arrancada
            double a = i * Math.PI / 14, r = .7 + k * 1.1;
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, g), p.getX() + Math.cos(a) * r, p.getY() + .1, p.getZ() + Math.sin(a) * r, 2 + (int) (k * 5), .15, .05, .15, .12 + k * .25);
        }
        for (int i = 0; i < 16 + k * 20; i++) { double a = i * 2.4, sp = .1 + k * .2; l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX() + Math.cos(a) * .6, p.getY() + .1, p.getZ() + Math.sin(a) * .6, 0, Math.cos(a), .06, Math.sin(a), sp); }
        if (k > .5) l.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + .2, p.getZ(), 1, 0, 0, 0, 0);
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(2 + k * 2, .5, 2 + k * 2), e -> e instanceof Enemy && e.isAlive())) { // so empurra, nao fere
            Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.4 + k * .8); e.push(d.x, .2 + k * .3, d.z); e.hurtMarked = true;
        }
        sound(p, k > .35 ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, .7f + k * .7f, .75f - k * .15f); sound(p, SoundEvents.ANVIL_LAND, .18f + k * .3f, .5f); sound(p, Reg.SERVO_SOUND.get(), .5f, .6f);
        Awards.give(p, "landing");
    }
    static void push(ServerPlayer p, Vec3 v) { p.setDeltaMovement(v); p.hurtMarked = true; }
    static void sound(Entity e, SoundEvent s, float vol, float pitch) { e.level().playSound(null, e.getX(), e.getY(), e.getZ(), s, SoundSource.PLAYERS, vol, pitch); }
    private static Item piece(SuitType t, ArmorItem.Type y) { return Reg.SUITS.get(t).get(y).get(); }

    private static void steamJump(ServerPlayer p) {
        if (!SuitType.like(Suit.at(p, EquipmentSlot.FEET), SuitType.MK1)) return;
        Item boots = p.getItemBySlot(EquipmentSlot.FEET).getItem();
        if (p.getCooldowns().isOnCooldown(boots)) return;
        if (!Suit.use(p, ExoConfig.get(ExoConfig.STEAM_JUMP_COST))) { tell(p, "energy"); return; }
        Vec3 l = Vec3.directionFromRotation(0, p.getYRot()).scale(ExoConfig.get(ExoConfig.STEAM_JUMP_REACH) * Mth.clamp(Math.cos(Math.toRadians(p.getXRot())) * 1.5, 0, 1)); // so olhando bem para cima ele sobe reto
        push(p, new Vec3(l.x, ExoConfig.get(ExoConfig.STEAM_JUMP_POWER), l.z));
        p.getCooldowns().addCooldown(boots, 50);
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 40, .4, .1, .4, .12);
        sound(p, SoundEvents.FIRE_EXTINGUISH, 1, .6f);
    }

    // ------------------------------------------------------------------ ataques
    static Vec3 hand(Player p, boolean right) {
        Vec3 look = p.getLookAngle(), side = Vec3.directionFromRotation(0, p.getYRot() + 90).scale(right ? .42 : -.42);
        return p.getEyePosition().add(side).add(0, -.35, 0).add(look.scale(.7));
    }
    static Vec3 aimFrom(Player p, Vec3 from) {
        Vec3 end = p.getEyePosition().add(p.getLookAngle().scale(48));
        HitResult h = p.level().clip(new ClipContext(p.getEyePosition(), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 d = dev.exoarmors.compat.Ships.hit(p.level(), h).subtract(from);
        return d.dot(p.getLookAngle()) < 1 ? p.getLookAngle() : d.normalize();
    }

    /** Um tiro por intervalo, contado desde o ultimo: clicar depressa nao atira mais rapido que segurar. */
    private static void trigger(ServerPlayer p, SuitType t, SuitState s) {
        boolean held = s.has(SuitState.FIRING), tap = s.queued && !s.has(SuitState.DOCKED | SuitState.RACK | SuitState.FOLDING | SuitState.SHIFTING) && t != null && t.primary == null && !SuitType.like(t, SuitType.MK1); if (held) s.fireTicks++; if (t == null || !held && !tap) { s.queued = false; return; }
        long since = (long) p.server.getTickCount() - s.shotAt; if (since >= 0 && since < ExoConfig.of(t).primaryCooldown.get()) return;
        s.shotAt = p.server.getTickCount(); s.queued = false; primary(p, t, ExoConfig.of(t), s);
    }
    private static void primary(ServerPlayer p, SuitType t, ExoConfig.Suit c, SuitState s) {
        if (t.specialist() && t.primary != null) { t.primary.use(p, t); return; } // estas cobram so quando agem
        if (!Suit.use(p, c.primaryCost.get())) { stop(p, s); return; }
        ServerLevel l = p.serverLevel();
        float dmg = ModuleServer.amplify(p, c.primaryDamage.get().floatValue()) * (t == SuitType.MK26 && !p.isUnderWater() ? .3f : 1); // os canhoes da DeepSea sao feitos para a agua
        Vec3 look = p.getLookAngle();
        if (t.primary != null) { s.alternate = !s.alternate; t.primary.use(p, t); Net.fx(p, 2, p.position(), new Vec3(s.alternate ? 1 : 0, 0, 0)); return; }
        if (SuitType.like(t, SuitType.MK1)) {
            boolean over = Research.feature(p, Research.OVERPRESSURE);
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6.5), e -> e != p && e.isAlive())) {
                Vec3 d = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
                if (d.length() > 6.5 || d.normalize().dot(look) < .84 || !p.hasLineOfSight(e)) continue;
                hurt(e, l.damageSources().playerAttack(p), over ? dmg * 1.6f : dmg);
                if (over) e.igniteForSeconds(3);
            }
            if (s.fireTicks % 8 == 0) sound(p, SoundEvents.FIRE_EXTINGUISH, .35f, 1.5f);
            return;
        }
        s.alternate = t != SuitType.MK26 && !s.alternate; // o canhao da DeepSea fica so no braco esquerdo
        Vec3 from = hand(p, s.alternate); if (t == SuitType.MK26) from = from.add(look.scale(.25)); Vec3 dir = aimFrom(p, from);
        ExoBolt b = new ExoBolt(p, SuitType.like(t, SuitType.MK2) ? ExoBolt.ION : ExoBolt.PLASMA, dmg, from, dir.scale(SuitType.like(t, SuitType.MK2) ? 2.4 : 1.9));
        if (SuitType.like(t, SuitType.MK3)) b.aim(lookTarget(p, 32, .93));
        l.addFreshEntity(b);
        Net.fx(p, 2, from, new Vec3(s.alternate ? 1 : 0, 0, 0));
        sound(p, SuitType.like(t, SuitType.MK2) ? Reg.LASER_ION.get() : Reg.LASER_PLASMA.get(), .7f, .95f + l.random.nextFloat() * .1f);
    }
    /** A cada tick, um leque de chamas. Com Sobrepressao ele fica mais cheio, e o que alcanca pode pegar fogo. */
    private static void flames(ServerPlayer p, boolean over) {
        ServerLevel l = p.serverLevel(); Vec3 look = p.getLookAngle(), h = hand(p, false); var r = l.random;
        for (int i = 0; i < (over ? 24 : 11); i++) { // a particula do jogo ignora blocos: a velocidade e medida para ela se apagar onde bateria
            Vec3 v = look.add(r.nextGaussian() * .085, r.nextGaussian() * .085, r.nextGaussian() * .085).normalize(); double room = dev.exoarmors.compat.Ships.hit(l, l.clip(new ClipContext(h, h.add(v.scale(9)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))).distanceTo(h); v = v.scale(Math.max(.02, room / 21 * (.7 + .3 * r.nextDouble()))); l.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 0, v.x, v.y, v.z, 1); }
        if (!over || !ExoConfig.get(ExoConfig.FLAMES_IGNITE) || !p.mayBuild() || p.tickCount % 2 != 0) return;
        Vec3 d = look.add(r.nextGaussian() * .11, r.nextGaussian() * .11, r.nextGaussian() * .11).normalize(), end = h.add(d.scale(7)); BlockHitResult q = l.clip(new ClipContext(p.getEyePosition(), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (q.getType() == HitResult.Type.MISS) q = l.clip(new ClipContext(end, end.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)); if (q.getType() == HitResult.Type.MISS) return; // sem parede no caminho, as chamas caem
        BlockPos at = q.getBlockPos().relative(q.getDirection()); if (!l.isLoaded(at) || !l.mayInteract(p, at) || p.getBoundingBox().inflate(.3).intersects(AABB.ofSize(dev.exoarmors.compat.Ships.real(l, at), 1, 1, 1)) || !net.minecraft.world.level.block.BaseFireBlock.canBePlacedAt(l, at, q.getDirection())) return;
        var was = net.neoforged.neoforge.common.util.BlockSnapshot.create(l.dimension(), l, at); l.setBlock(at, net.minecraft.world.level.block.BaseFireBlock.getState(l, at), 11);
        if (net.neoforged.neoforge.event.EventHooks.onBlockPlace(p, was, q.getDirection())) was.restore(); // areas protegidas recusam
    }
    private static LivingEntity lookTarget(Player p, double r, double cone) {
        LivingEntity best = null; double bd = cone;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e instanceof Enemy && e.isAlive())) {
            double d = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (d > bd && p.hasLineOfSight(e)) { bd = d; best = e; }
        }
        return best;
    }
    static void hurt(LivingEntity e, DamageSource s, float d) { e.invulnerableTime = 0; e.hurt(s, d); }

    private static void secondary(ServerPlayer p, SuitType t, ExoConfig.Suit c) {
        Item key = piece(t, ArmorItem.Type.CHESTPLATE);
        if (p.getCooldowns().isOnCooldown(key)) return;
        if (t.secondary == null && SuitType.like(t, SuitType.MK3) && !Research.feature(p, Research.DRONES)) { tell(p, "locked"); return; }
        List<ExoBolt> out = t.secondary == null && t.base == SuitType.MK3 ? ExoBolt.swarm(p) : List.of(); if (out.size() >= ExoBolt.SWARM) { tell(p, "drones_out"); return; }
        if (!Suit.use(p, c.secondaryCost.get())) { tell(p, "energy"); return; }
        p.getCooldowns().addCooldown(key, c.secondaryCooldown.get());
        ServerLevel l = p.serverLevel();
        if (t.secondary != null) { t.secondary.use(p, t); return; }
        float dmg = SuitType.like(t, SuitType.MK2) ? 0 : ModuleServer.amplify(p, c.secondaryDamage.get().floatValue());
        switch (t.base.id) {
            case "mk1" -> { // martelo-pistao: onda de choque
                Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6));
                BlockState g = l.getBlockState(BlockPos.containing(at.x, p.getY() - .5, at.z));
                if (!g.isAir()) for (int i = 0; i < 36; i++) {
                    double a = i * Math.PI / 18;
                    l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, g), at.x + Math.cos(a) * 2.6, p.getY() + .15, at.z + Math.sin(a) * 2.6, 4, .2, .1, .2, .3);
                }
                l.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + .3, at.z, 2, .3, 0, .3, 0);
                for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(5, 2.5, 5), e -> e != p && e.isAlive())) {
                    hurt(e, l.damageSources().playerAttack(p), dmg);
                    Vec3 k = e.position().subtract(at).multiply(1, 0, 1).normalize().scale(.9);
                    e.push(k.x, .55, k.z); e.hurtMarked = true;
                }
                Net.fx(p, 1, at, at); sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, .8f);
            }
            case "mk2" -> {} // o especial dela e o feixe carregado
            case "mk3" -> { // seis zangoes, cada um procura uma ameaca diferente
                List<LivingEntity> foes = ExoBolt.threats(p, 32); Set<Integer> busy = new HashSet<>(); for (ExoBolt b : out) busy.add(b.slot()); // so repoe os que ja se gastaram
                Vec3 back = p.getLookAngle().multiply(-.35, 0, -.35);
                for (int i = 0; i < ExoBolt.SWARM; i++) {
                    if (busy.contains(i)) continue; Vec3 side = Vec3.directionFromRotation(0, p.getYRot() - 75 + i * 30 + 180).scale(.35);
                    l.addFreshEntity(new ExoBolt(p, ExoBolt.DRONE, dmg, p.position().add(back).add(side.scale(2)).add(0, 1.8, 0), side.add(0, .42, 0)).slot(i).aim(foes.isEmpty() ? null : foes.get(i % foes.size())));
                }
                if (foes.isEmpty()) p.displayClientMessage(Component.translatable("message.exoarmors.drones.wait", Component.keybind("key.attack")).withColor(Paint.light(p)), true);
                sound(p, SoundEvents.EVOKER_PREPARE_WOLOLO, .5f, 2);
            }
        }
    }

    /** Quem os zangoes nunca atacam: o time, os bichos com dono e jogadores fora do PvP. */
    static boolean friend(ServerPlayer p, LivingEntity e) { return e == p || e.isAlliedTo(p) || e instanceof OwnableEntity o && o.getOwnerUUID() != null || e instanceof Player q && !p.canHarmPlayer(q); }
    /** Botao esquerdo com os zangoes no ar: todos vao atras do que esta na mira, hostil ou nao. */
    private static void mark(ServerPlayer p) {
        List<ExoBolt> l = ExoBolt.swarm(p); if (l.isEmpty()) return; Vec3 a = p.getEyePosition(), b = a.add(p.getLookAngle().scale(64)); HitResult w = p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); if (w.getType() != HitResult.Type.MISS) b = dev.exoarmors.compat.Ships.hit(p.level(), w);
        LivingEntity best = null; double near = Double.MAX_VALUE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(1), e -> e != p && e.isAlive() && e.isPickable() && !e.isSpectator() && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))) { AABB q = e.getBoundingBox().inflate(.35); double d = q.contains(a) ? 0 : q.clip(a, b).map(a::distanceToSqr).orElse(Double.MAX_VALUE); if (d < near) { near = d; best = e; } }
        if (best == null) return; if (friend(p, best)) { tell(p, "drone_friend"); return; } int id = best.getId(); if (l.stream().allMatch(q -> q.target() == id)) return;
        for (ExoBolt q : l) q.order(best); p.playNotifySound(Reg.DRONE_LOCK.get(), SoundSource.PLAYERS, .5f, 1); p.displayClientMessage(Component.translatable("message.exoarmors.drones.target", best.getDisplayName()).withColor(Paint.light(p)), true);
    }

    // ------------------------------------------------------------------ feixe carregado: MK2 e, mais forte e rapido, MK3
    public static int beamTicks(SuitType t) { return t.addon() && t.config().beamTicks != null ? ExoConfig.get(t.config().beamTicks) : ExoConfig.get(SuitType.like(t, SuitType.MK3) ? ExoConfig.BEAM3_CHARGE : ExoConfig.BEAM_CHARGE_TICKS); }
    private static int beamCost(SuitType t) { return (int) Math.min(Integer.MAX_VALUE, beamBase(t) * ExoConfig.get(ExoConfig.of(t).energyUse)); }
    private static int beamBase(SuitType t) { return t.addon() && t.config().beamCost != null ? t.config().beamCost.get() : SuitType.like(t, SuitType.MK3) ? ExoConfig.get(ExoConfig.BEAM3_COST) : ExoConfig.of(SuitType.MK2).secondaryCost.get(); }
    /** Na MK3 o peitoral ja marca a espera dos zangoes; a do feixe fica no capacete. */
    public static Item beamKey(SuitType t) { return piece(t, SuitType.like(t, SuitType.MK3) ? ArmorItem.Type.HELMET : ArmorItem.Type.CHESTPLATE); }
    private static void charge(ServerPlayer p, SuitState s, SuitType t, boolean on) {
        if (!on) { if (s.has(SuitState.CHARGING)) release(p, s, t); return; }
        if (s.has(SuitState.CHARGING) || p.getCooldowns().isOnCooldown(beamKey(t))) return;
        if (Suit.energy(p) < beamCost(t) && !p.isCreative()) { tell(p, "energy"); return; }
        s.charge = 0; s.set(SuitState.CHARGING, true); Net.syncState(p); sound(p, Reg.BEAM_CHARGE.get(), .9f, 40f / beamTicks(t));
    }
    private static void release(ServerPlayer p, SuitState s, SuitType t) {
        boolean ready = s.charge >= beamTicks(t);
        s.set(SuitState.CHARGING, false); s.charge = 0; Net.syncState(p);
        p.serverLevel().getChunkSource().broadcastAndSend(p, new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(ExoArmors.id("beam_charge"), SoundSource.PLAYERS));
        if (!ready) { sound(p, Reg.SHIELD_DOWN.get(), .4f, 1.5f); return; }
        p.getCooldowns().addCooldown(beamKey(t), t.addon() ? t.config().beamCooldown.get() : SuitType.like(t, SuitType.MK3) ? ExoConfig.get(ExoConfig.BEAM3_COOLDOWN) : ExoConfig.of(t).secondaryCooldown.get());
        ServerLevel l = p.serverLevel();
        Vec3 a = p.getEyePosition(), dir = p.getLookAngle(), end = a.add(dir.scale(ExoConfig.get(ExoConfig.BEAM_RANGE)));
        Vec3 stop = carve(p, l, s, a, dir, end);
        double r = Math.max(.6, ExoConfig.get(ExoConfig.BEAM_RADIUS)); int hit = 0;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, stop).inflate(r + 1), e -> e != p && e.isAlive()))
            if (e.getBoundingBox().inflate(r * .7).clip(a, stop).isPresent()) {
                hurt(e, l.damageSources().playerAttack(p), ModuleServer.amplify(p, ExoConfig.get(t.addon() ? t.config().beamDamage : SuitType.like(t, SuitType.MK3) ? ExoConfig.BEAM3_DAMAGE : ExoConfig.BEAM_DAMAGE).floatValue())); hit++;
                e.push(dir.x * 1.6, dir.y * .8 + .35, dir.z * 1.6); e.hurtMarked = true;
            }
        if (hit >= 3) Awards.give(p, "beam");
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, stop.x, stop.y, stop.z, 1, 0, 0, 0, 0);
        Net.fx(p, 0, a.add(dir.scale(1.2)).add(0, -.3, 0), stop);
        sound(p, Reg.BEAM_FIRE.get(), 1.6f, 1);
        push(p, p.getDeltaMovement().subtract(dir.scale(p.onGround() ? .5 : .9)));
    }
    /** Abre um tunel cilindrico ate acabar a potencia, o alcance, ou bater em algo duro demais. Devolve onde o feixe parou. */
    private static Vec3 carve(ServerPlayer p, ServerLevel l, SuitState s, Vec3 a, Vec3 dir, Vec3 end) {
        int left = ExoConfig.get(ExoConfig.BEAM_BREAKS) && p.mayBuild() ? ExoConfig.get(ExoConfig.BEAM_BLOCKS) : 0;
        double r = ExoConfig.get(ExoConfig.BEAM_RADIUS), max = ExoConfig.get(ExoConfig.BEAM_HARDNESS), range = end.distanceTo(a);
        Set<BlockPos> seen = new HashSet<>();
        int R = (int) Math.ceil(r);
        s.beaming = true;
        try {
            for (double d = 1; d < range; d += .5) {
                Vec3 c = a.add(dir.scale(d)); BlockPos o = BlockPos.containing(c);
                if (!l.isLoaded(o)) return c; BlockPos hull = dev.exoarmors.compat.Ships.at(l, c); if (hull != null && !l.getBlockState(hull).getCollisionShape(l, hull).isEmpty()) return c.subtract(dir.scale(.5)); // o casco de um navio segura o feixe
                for (BlockPos q0 : BlockPos.betweenClosed(o.offset(-R, -R, -R), o.offset(R, R, R))) {
                    Vec3 v = q0.getCenter().subtract(a); double along = v.dot(dir);
                    boolean core = q0.equals(o);
                    if (!core && (along < 1.5 || Math.abs(along - d) > .8 || v.subtract(dir.scale(along)).lengthSqr() > r * r)) continue;
                    BlockPos q = q0.immutable();
                    if (!seen.add(q)) continue;
                    BlockState b = l.getBlockState(q);
                    if (b.isAir() || !b.getFluidState().isEmpty() && b.getCollisionShape(l, q).isEmpty()) continue;
                    float h = b.getDestroySpeed(l, q);
                    boolean ok = left > 0 && h >= 0 && h <= max && !b.hasBlockEntity() && l.mayInteract(p, q) // preserva baus e maquinas
                            && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, q, b, p)).isCanceled();
                    if (ok) {
                        Block.dropResources(b, l, q, null, p, ItemStack.EMPTY); l.setBlock(q, b.getFluidState().createLegacyBlock(), 3); left--;
                        if (left % 4 == 0) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, b), q.getX() + .5, q.getY() + .5, q.getZ() + .5, 6, .3, .3, .3, .1);
                    } else if (core && !b.getCollisionShape(l, q).isEmpty()) return c.subtract(dir.scale(.5));
                }
            }
        } finally { s.beaming = false; }
        return end;
    }

    // ------------------------------------------------------------------ tela da doca MK2
    public static void dock(ServerPlayer p, DockBlockEntity d, Net.DockAction a) {
        if (!d.owner.check(p)) return;
        switch (a.action()) {
            case Net.DockAction.PRIVATE -> { if (d.owner.toggle(p)) d.sync(); }
            case Net.DockAction.SELECT -> d.select(a.arg());
            case Net.DockAction.WEAR -> { p.closeContainer(); d.request(p); }
            case Net.DockAction.PACK -> d.pack(p);
            case Net.DockAction.DISPLAY -> d.toggleDisplay();
            case Net.DockAction.DEPOSIT -> d.deposit(p);
            case Net.DockAction.CORE -> d.carried(p);
            case Net.DockAction.CASE -> d.suitcase(p);
            case Net.DockAction.FAVORITE -> favorite(p, d, a.arg());
            case Net.DockAction.LINK -> dev.exoarmors.block.DockBlock.link(p, d.getBlockPos(), true);
            default -> {}
        }
    }

    // ------------------------------------------------------------------ chamada
    private static boolean callable(SuitType t) { return t != null && ExoConfig.of(t).callable.get(); }
    /** Peca que impede a chamada: outra armadura, do mod ou nao. As do jogo base cedem o lugar e vao para o inventario. */
    public static boolean blocks(ItemStack s) { return !s.isEmpty() && !s.is(Reg.COMMUNICATOR.get()) && !callable(Suit.type(s)) && !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("minecraft"); }
    private static boolean taken(ServerPlayer p) { for (EquipmentSlot s : Suit.SLOTS) if (blocks(p.getItemBySlot(s))) return true; return false; }
    /** Como esta armadura vai da doca ao jogador, ou dele a doca (back): as pecas da MK3 voam pelo ceu; so os nanobos da MK4 passam por qualquer fresta. */
    static Route.Way way(ServerPlayer p, GlobalPos g, SuitType t, ItemStack helmet, boolean back) {
        if (!ExoConfig.get(ExoConfig.CALL_SURFACE) || t == SuitType.MK4) return OPEN; boolean same = g.dimension() == p.level().dimension(); if (same && surface(p)) return OPEN;
        return Route.guided(p, helmet) ? Route.find(p, g, back) : new Route.Way(same ? "call_under" : "call_dimension", !same);
    }
    /** Ceu livre entre os dois: as pecas voam em linha reta, como sempre. */
    private static final Route.Way OPEN = new Route.Way(null, false);
    /** Acima da terra: ha chao a ceu aberto por perto mais ou menos na altura do jogador. Dentro de casa vale; em caverna, mina ou porao, nao. */
    public static boolean surface(Player p) {
        Level l = p.level(); int y = Math.max(Mth.floor(p.getY()) + 3, l.getMinBuildHeight()), r = 12; /* no vazio, sem bloco nenhum por cima, o ceu continua aberto */ if (l.dimensionType().hasCeiling() && p.getY() < l.dimensionType().logicalHeight()) return false;
        for (int x = -r; x <= r; x += 2) for (int z = -r; z <= r; z += 2) { BlockPos q = p.blockPosition().offset(x, 0, z); if (l.hasChunkAt(q) && l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ()) <= y) return true; } return false;
    }
    private static DockBlockEntity dock(ServerPlayer p, GlobalPos g) {
        ServerLevel l = p.server.getLevel(g.dimension());
        if (l == null || l != p.level() && !ExoConfig.get(ExoConfig.CROSS_DIMENSION_CALL)) return null;
        return l.getBlockEntity(g.pos()) instanceof DockBlockEntity d && d.mode == 0 && d.owner.allows(p) ? d : null;
    }
    public static boolean favorite(ItemStack s) { return s.getOrDefault(Reg.FAVORITE.get(), false); }
    /** Estrela da doca: um toque na tecla de chamar passa a trazer esta. So uma por jogador. */
    private static void favorite(ServerPlayer p, DockBlockEntity d, int bay) {
        if (bay < 0 || bay >= d.bays || d.pieces(bay) == 0 || d.mode != 0) return; if (!callable(Suit.type(d.face(bay)))) { tell(p, "favorite_mk3"); return; } boolean on = !favorite(d.face(bay));
        if (on) { for (GlobalPos g : List.copyOf(Research.of(p).docks)) { DockBlockEntity k = dock(p, g); if (k != null) for (int b = 0; b < k.bays; b++) k.favorite(b, false); } for (NanoServer.Held h : NanoServer.cores(p)) { ItemStack c = h.stack().copy(); if (NanoServer.star(c, false)) h.set().accept(c); } for (int b = 0; b < d.bays; b++) d.favorite(b, false); }
        d.favorite(bay, on); p.displayClientMessage(Component.translatable("message.exoarmors.favorite." + (on ? "on" : "off"), Suit.type(d.face(bay)).title()).withColor(0xFFD24A), true);
    }
    /** Docas que nao existem mais saem da lista; carrega o lugar para ter certeza. */
    static void prune(ServerPlayer p) { if (Research.of(p).docks.removeIf(g -> { ServerLevel w = p.server.getLevel(g.dimension()); return w == null || !(w.getBlockState(g.pos()).getBlock() instanceof dev.exoarmors.block.DockBlock) && dev.exoarmors.block.Moved.why(p.server, g) == null; })) Net.syncData(p); }
    /** Toque na tecla. Vestindo: a MK1 abre ali mesmo e as outras voltam. Sem armadura: a favorita, a do nucleo ou a unica disponivel. */
    private static void call(ServerPlayer p) {
        if (OpenSuitEntity.leave(p) || CaseServer.fold(p, false)) return; boolean recall = Research.feature(p, Research.RECALL);
        if (wears(p)) { if (NanoServer.retract(p, false)) return; if (!recall) { tell(p, "locked"); return; } prune(p); if (Research.of(p).docks.isEmpty()) tell(p, "no_dock"); else sendBack(p, false); return; }
        if (Suit.wearing(p)) { tell(p, "dock_out"); return; }
        if (recall) prune(p); String[] why = {null}; List<Net.DockEntry> found = listed(p, why); boolean core = !p.isShiftKeyDown() && NanoServer.ready(p);
        var star = found.stream().filter(Net.DockEntry::favorite).max(Comparator.comparingInt((Net.DockEntry e) -> e.pieces() * 1000 + e.percent()));
        if (core && (star.isEmpty() || taken(p) || NanoServer.favorite(p))) { NanoServer.deploy(p, false); return; } // o Nucleo Nano dispensa doca e pesquisa de chamada
        if (star.isEmpty() && !p.isShiftKeyDown() && CaseServer.ready(p)) { CaseServer.deploy(p, CaseServer.GROUND); return; } // a maleta esta a mao
        if (!recall) { tell(p, "locked"); return; } if (Research.of(p).docks.isEmpty()) { tell(p, "no_dock"); return; } if (taken(p)) { tell(p, "other_armor"); return; }
        if (star.isPresent()) callFrom(p, star.get().pos(), star.get().bay()); else if (found.isEmpty()) tell(p, why[0] != null ? why[0] : "dock_empty"); else if (found.size() == 1) callFrom(p, found.get(0).pos(), found.get(0).bay());
        else p.displayClientMessage(Component.translatable("message.exoarmors.fail.many_suits", Component.keybind("key.exoarmors.call")).withColor(0xFFD24A), true);
    }
    /** Armaduras chamaveis nas docas vinculadas. */
    private static List<Net.DockEntry> listed(ServerPlayer p) { return listed(p, new String[1]); }
    /** why[0]: o que impediu a ultima armadura que ficou de fora. */
    private static List<Net.DockEntry> listed(ServerPlayer p, String[] why) {
        List<Net.DockEntry> found = new ArrayList<>(); if (!Research.feature(p, Research.RECALL)) return found;
        for (GlobalPos g : Research.of(p).docks) {
            DockBlockEntity d = dock(p, g); if (d == null) { String no = dev.exoarmors.block.Moved.why(p.server, g); if (no != null) why[0] = no; continue; }
            for (int k = 0; k < d.bays && found.size() < 12; k++) {
                int b = (d.selected + k) % d.bays, n = 0; if (d.crate && b == d.selected) continue;
                for (int i = 0; i < 4; i++) if (callable(Suit.type(d.get(b, i))) && Suit.type(d.get(b, i)).enabled()) n++;
                if (n > 0) { String no = way(p, g, Suit.type(d.face(b)), d.get(b, 0), false).why(); if (no != null) { why[0] = no; continue; } }
                if (n > 0) found.add(new Net.DockEntry(g, b, Suit.type(d.face(b)), Paint.of(d.face(b)), d.percent(b), n, d.name, favorite(d.face(b))));
            }
        }
        return found;
    }
    /** Tecla segurada: tudo que da para vestir ou recolher agora, com ou sem Nucleo Nano. */
    private static void callMenu(ServerPlayer p) {
        boolean mk1 = !wears(p) && (OpenSuitEntity.worn(p) || CaseServer.worn(p)); if (mk1 && !CaseServer.worn(p) && NanoServer.cores(p).stream().noneMatch(h -> NanoStore.of(h.stack()).count() > 0)) { OpenSuitEntity.leave(p); return; } // sem outra para por no lugar, segurar vale o mesmo que tocar
        prune(p);
        List<Net.DockEntry> l = new ArrayList<>(); GlobalPos here = GlobalPos.of(p.level().dimension(), p.blockPosition()); SuitType now = null; int n = 0; for (EquipmentSlot s : Suit.SLOTS) if (callable(Suit.at(p, s)) || mk1 && (SuitType.like(Suit.at(p, s), SuitType.MK1) || Suit.at(p, s) == SuitType.MK25)) { n++; now = Suit.at(p, s); }
        if (now != null) l.add(new Net.DockEntry(here, WORN, now, Paint.of(p.getItemBySlot(EquipmentSlot.CHEST)), (int) (100 * Suit.energy(p) / Math.max(1, Suit.capacity(p))), n, "", favorite(p.getItemBySlot(EquipmentSlot.CHEST))));
        for (NanoServer.Held h : NanoServer.cores(p)) { NanoStore s = NanoStore.of(h.stack()); if (s.count() == 0) continue; l.add(new Net.DockEntry(here, CORE, SuitType.MK4, Paint.of(s.peek(1)), (int) (100 * dev.exoarmors.item.NanoCoreItem.energy(h.stack(), false) / Math.max(1, dev.exoarmors.item.NanoCoreItem.energy(h.stack(), true))), s.count(), "", favorite(s.peek(1)))); break; }
        var bag = CaseServer.entry(p, here); if (bag != null) l.add(bag); String[] why = {null}; l.addAll(listed(p, why)); if (l.isEmpty()) tell(p, why[0] != null ? why[0] : Research.of(p).docks.isEmpty() ? "no_dock" : "dock_empty"); else PacketDistributor.sendToPlayer(p, new Net.DockList(l));
    }
    /** Entradas da roda que nao sao vagas de doca: a armadura vestida e a do nucleo. */
    public static final int CORE = -1, WORN = -2, CASE = -3;
    private static boolean wears(ServerPlayer p) { for (EquipmentSlot s : Suit.SLOTS) if (callable(Suit.at(p, s))) return true; return false; }
    private static void putAway(ServerPlayer p) { if (!NanoServer.retract(p, false)) sendBack(p, false); }

    public static void callFrom(ServerPlayer p, GlobalPos g, int bay) { callFrom(p, g, bay, false); }
    /** rush: emergencia, direto ao jogador e sem tempo de voo. */
    static boolean callFrom(ServerPlayer p, GlobalPos g, int bay, boolean rush) {
        if (!p.isAlive() || Suit.state(p).has(SuitState.DOCKED)) return false; if (bay == WORN) { if (wears(p)) putAway(p); else if (!CaseServer.fold(p, false)) OpenSuitEntity.leave(p); return true; }
        CaseServer.fold(p, true); if (bay == CASE) { if (wears(p)) putAway(p); return !wears(p) && CaseServer.deploy(p, CaseServer.GROUND); }
        if (bay == CORE) { if (NanoServer.cores(p).stream().noneMatch(h -> NanoStore.of(h.stack()).count() > 0)) return false; if (wears(p)) putAway(p); return !wears(p) && NanoServer.deploy(p, false); }
        return fetch(p, g, bay, rush);
    }
    private static boolean fetch(ServerPlayer p, GlobalPos g, int bay, boolean rush) {
        PlayerData data = Research.of(p);
        if (!p.isAlive() || Suit.state(p).has(SuitState.DOCKED) || !data.docks.contains(g) || !Research.feature(p, Research.RECALL)) return false;
        DockBlockEntity d = dock(p, g);
        if (d == null) { String no = dev.exoarmors.block.Moved.why(p.server, g); tell(p, no == null ? "no_dock" : no); return false; }
        if (bay < 0 || bay >= d.bays || d.crate && bay == d.selected || Arrays.stream(new int[]{0, 1, 2, 3}).noneMatch(i -> callable(Suit.type(d.get(bay, i))))) { tell(p, "dock_empty"); return false; } if (!Suit.type(d.face(bay)).enabled()) { tell(p, "suit_disabled"); return false; }
        Route.Way way = way(p, g, Suit.type(d.face(bay)), d.get(bay, 0), false); if (way.why() != null) { tell(p, way.why()); return false; }
        if (wears(p)) { putAway(p); if (wears(p)) return false; } // trocando de armadura pela roda
        if (taken(p)) { tell(p, "other_armor"); return false; }
        if (!d.pay(p)) return false;
        ServerLevel l = p.serverLevel(); boolean same = d.getLevel() == l, near = same && dev.exoarmors.compat.Ships.real(l, g.pos()).distanceTo(p.position()) < 64;
        int n = 0; List<ItemStack> nano = new ArrayList<>(); Vec3 cloud = null; List<Vec3> trail = Route.inbound(way, rush ? 18 : 44);
        for (int i = 3; i >= 0; i--) {
            ItemStack st = d.get(bay, i).copy();
            if (!callable(Suit.type(st))) continue;
            d.items.setStackInSlot(bay * 4 + i, ItemStack.EMPTY);
            Vec3 at = dev.exoarmors.compat.Ships.real(d.getLevel(), d.stand()).add(0, .1 + (3 - i) * .45, 0);
            if (!near) { // surge a 40 blocos, vindo da direcao da doca
                Vec3 dir = same ? at.subtract(p.position()).multiply(1, 0, 1).normalize() : Vec3.directionFromRotation(0, p.getYRot());
                at = p.position().add(dir.scale(rush ? 14 : 40)).add(0, rush ? 7 : 14 + i * 2, 0);
            }
            if (Suit.type(st) == SuitType.MK4) { nano.add(st); cloud = at; continue; } // nanobos nao voam por peca: vem tudo numa nuvem
            if (!trail.isEmpty()) at = trail.get(0); // entra pela boca da caverna ou pelo portal, e vem pelo corredor
            SuitPieceEntity q = new SuitPieceEntity(l, st, p.getUUID(), null, at, n++ * 6 + (way.worlds() && !rush ? 30 : 0)).follow(trail); l.addFreshEntity(rush ? q.rush() : q);
        }
        if (!nano.isEmpty()) { SuitPieceEntity q = new SuitPieceEntity(l, face(nano), p.getUUID(), null, cloud, 4).carry(nano); l.addFreshEntity(rush ? q.rush() : q); }
        d.flash(); Awards.give(p, "call");
        data.docks.remove(g); data.docks.add(0, g); Net.syncData(p); // a armadura volta para a doca de onde saiu
        sound(p, SoundEvents.BEACON_ACTIVATE, .7f, 1.8f);
        p.displayClientMessage(Component.translatable("message.exoarmors.calling" + (trail.isEmpty() ? "" : way.worlds() ? ".worlds" : ".cave")).withColor(0xB862FF), true); return true;
    }
    /** Peca que da a cor da nuvem. */
    private static ItemStack face(List<ItemStack> l) { for (ItemStack s : l) if (s.getItem() instanceof dev.exoarmors.item.ExoArmorItem a && a.getEquipmentSlot() == EquipmentSlot.CHEST) return s; return l.get(0); }
    /** Ha armadura numa doca, mas ela nao chega ate aqui? */
    public static String blocked(ServerPlayer p) { String[] why = {null}; return listed(p, why).isEmpty() ? why[0] : null; }
    /** Emergencia do Jervis: a melhor armadura que alguma doca possa mandar. */
    public static boolean summon(ServerPlayer p) { if (wears(p) || taken(p)) return false; return listed(p).stream().filter(e -> e.percent() > 0).max(Comparator.comparingInt((Net.DockEntry e) -> e.suit().tier * 1000 + e.pieces() * 100 + e.percent())).map(e -> callFrom(p, e.pos(), e.bay(), true)).orElse(false); }

    /** Morreu vestindo pecas chamaveis: elas voltam sozinhas para a doca. Depois dos outros mods, para nao atropelar tumulos. */
    @SubscribeEvent(priority = EventPriority.LOWEST) static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) || CaseServer.fold(p, true) || !ExoConfig.get(ExoConfig.DEATH_RETURN)) return; // a MK2.5 cai inteira, dentro da maleta
        if (NanoServer.retract(p, true)) return; // a MK4 volta para o proprio nucleo
        for (EquipmentSlot s : Suit.SLOTS) if (callable(Suit.at(p, s))) { sendBack(p, true); return; }
    }
    private static void sendBack(ServerPlayer p, boolean dead) {
        DockBlockEntity d = null; GlobalPos at = null; int bay = -1; Route.Way way = OPEN; ItemStack helmet = p.getItemBySlot(EquipmentSlot.HEAD); SuitType kind = Arrays.stream(Suit.SLOTS).map(s -> Suit.at(p, s)).filter(t -> callable(t) && t != SuitType.MK4).findFirst().orElse(SuitType.MK4); String why = null;
        for (GlobalPos g : Research.of(p).docks) {
            DockBlockEntity k = dock(p, g); if (k != null) { way = way(p, g, kind, helmet, true); if (way.why() != null) { why = way.why(); continue; } } else if (why == null) why = dev.exoarmors.block.Moved.why(p.server, g);
            if (k != null && (bay = k.room(p, SuitServer::callable)) >= 0) { d = k; at = g; break; }
        }
        if (d == null) { if (dead) p.sendSystemMessage(Component.translatable("message.exoarmors.death_drop" + (why == null ? "" : "." + why)).withColor(0xFFC23C)); else tell(p, why == null ? "dock_full" : why.replace("call", "back")); return; }
        ServerLevel l = p.serverLevel(); boolean near = d.getLevel() == l && dev.exoarmors.compat.Ships.real(l, at.pos()).distanceTo(p.position()) < 64;
        boolean air = p.isCreative() && p.getAbilities().flying; setFlight(p, Suit.state(p), false); if (air) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
        int n = 0; List<ItemStack> nano = new ArrayList<>(); List<Vec3> trail = Route.outbound(way, near ? 400 : 48, !near); Vec3 away = d.getLevel() == l ? dev.exoarmors.compat.Ships.real(l, at.pos()).subtract(p.position()).multiply(1, 0, 1).normalize().add(0, .28, 0) : new Vec3(0, 1, 0);
        for (int i = 3; i >= 0; i--) {
            EquipmentSlot s = Suit.SLOTS[i];
            if (!callable(Suit.at(p, s))) continue;
            ItemStack st = p.getItemBySlot(s).copy(); p.setItemSlot(s, ItemStack.EMPTY);
            if (Suit.type(st) == SuitType.MK4) { nano.add(st); if (!near) d.items.setStackInSlot(bay * 4 + i, st); continue; }
            Vec3 from = p.position().add(0, .4 + (3 - i) * .4, 0);
            if (near) l.addFreshEntity(new SuitPieceEntity(l, st, p.getUUID(), at.pos(), from, n++ * 5).bay(bay).follow(trail));
            else if (!trail.isEmpty()) { l.addFreshEntity(new SuitPieceEntity(l, st, p.getUUID(), null, from, n++ * 5).follow(trail).fade()); d.items.setStackInSlot(bay * 4 + i, st); } // some no portal ou na saida: ja esta guardada
            else { // longe demais para acompanhar: guarda ja e mostra as pecas partindo; de outra dimensao, sobem
                Vec3 to = d.getLevel() == l ? dev.exoarmors.compat.Ships.real(l, at.pos()).subtract(from).multiply(1, 0, 1).normalize().add(0, .28, 0) : new Vec3(0, 1, 0);
                l.addFreshEntity(new SuitPieceEntity(l, st, p.getUUID(), null, from.add(to.multiply(1.3, 0, 1.3)), n++ * 5).leaving(to)); d.items.setStackInSlot(bay * 4 + i, st);
            }
        }
        if (!nano.isEmpty()) { SuitPieceEntity q = new SuitPieceEntity(l, face(nano), p.getUUID(), near ? at.pos() : null, p.position().add(0, 1, 0), 3).carry(nano).bay(bay); l.addFreshEntity(near ? q : q.leaving(away)); }
        d.flash();
        sound(p, SoundEvents.BEACON_ACTIVATE, .7f, 1.8f);
        if (dead) { BlockPos q = BlockPos.containing(dev.exoarmors.compat.Ships.real(d.getLevel(), at.pos())); p.sendSystemMessage(Component.translatable("message.exoarmors.death_return", q.getX(), q.getY(), q.getZ()).withColor(0xB862FF)); Awards.give(p, "homecoming"); return; }
        p.displayClientMessage(Component.translatable("message.exoarmors.sending" + (trail.isEmpty() ? "" : way.worlds() ? ".worlds" : ".cave")).withColor(0xB862FF), true);
    }

    /** Armadura desligada na configuracao com o jogador ja dentro dela: as pecas vao para a mochila, sem se perder. */
    private static void forbidden(ServerPlayer p) {
        boolean any = false; for (EquipmentSlot q : Suit.SLOTS) { SuitType t = Suit.at(p, q); any |= t != null && !t.enabled(); } if (!any) return; tell(p, "suit_disabled"); CaseServer.fold(p, true); if (!SuitType.MK4.enabled()) NanoServer.retract(p, false);
        for (EquipmentSlot q : Suit.SLOTS) { SuitType t = Suit.at(p, q); if (t == null || t.enabled()) continue; ItemStack c = p.getItemBySlot(q).copy(); p.setItemSlot(q, ItemStack.EMPTY); p.getInventory().placeItemBackInInventory(c); }
    }

    // ------------------------------------------------------------------ tick
    @SubscribeEvent static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SuitState s = Suit.state(p);
        SuitType t = Suit.core(p), head = Suit.at(p, EquipmentSlot.HEAD);
        long energy = t == null && head == null ? 0 : Suit.energy(p);
        int before = s.flags; if (p.tickCount % 20 == 0 && Suit.wearing(p) && !s.has(SuitState.DOCKED)) forbidden(p);
        if (s.has(SuitState.DOCKED) && --s.dockTicks <= 0) s.set(SuitState.DOCKED | SuitState.RACK | SuitState.FOLDING, false); // a doca renova a cada tick; se ela sumir, solta
        if (s.grace > 0) s.grace--;
        if (s.arrive > 0 && !p.isChangingDimension() && --s.arrive == 0) { sound(p, Reg.SHIFT_END.get(), 1, 1); s.arrived++; } // espera o cliente ja estar no destino
        dive(p, s);
        if (s.has(SuitState.FLIGHT) && s.grace == 0 && p.onGround() && !p.getAbilities().flying) { slam(p, s, t); setFlight(p, s, false); } // pousou
        if (s.has(SuitState.CHARGING)) {
            int full = beamTicks(t), cost = beamCost(t);
            if (!SuitType.like(t, SuitType.MK2) && !SuitType.like(t, SuitType.MK3) || s.charge < full && !Suit.drain(p, Math.max(1, cost / full))) { s.set(SuitState.CHARGING, false); if (t != null) tell(p, "energy"); }
            else if (++s.charge == full || s.charge > full && (s.charge - full) % 20 == 0) sound(p, Reg.BEAM_READY.get(), .5f, 1);
        }

        if (s.has(SuitState.FLIGHT)) {
            boolean ok = Suit.canFly(p);
            if (ok && p.getAbilities().flying) ok = Suit.drain(p, ExoConfig.get(s.has(SuitState.BOOST) ? ExoConfig.of(t).boostCost : ExoConfig.of(t).hoverCost));
            if (!ok) { setFlight(p, s, false); if (Suit.canFly(p)) tell(p, "energy"); }
            else {
                modifier(p, NeoForgeMod.CREATIVE_FLIGHT, MOD_FLY, 1, AttributeModifier.Operation.ADD_VALUE); // reaplica apos relogar
                if (p.getAbilities().flying && ++s.flightTicks % (20 * ExoConfig.get(ExoConfig.DATA_FLIGHT_SECONDS)) == 0) Research.add(p, t.tier, 1, "flight");
            }
        }
        // no criativo o voo do jogo da lugar ao da armadura: mesmo pulo duplo, mas com asas, impulso e pouso dela
        if (p.isCreative() && s.grace == 0 && !s.has(SuitState.DOCKED) && Suit.canFly(p) && p.getAbilities().flying != s.has(SuitState.FLIGHT)) setFlight(p, s, p.getAbilities().flying);
        if (s.has(SuitState.BROKEN)) { // conta mesmo sem a armadura, para tirar e por nao servir de atalho
            if (s.shieldDown <= 0) s.shieldDown = ExoConfig.get(ExoConfig.SHIELD_RESTORE); // relogou
            if (--s.shieldDown <= 0) { s.set(SuitState.BROKEN, false); s.blows.clear(); if (SuitType.shields(t)) { s.set(SuitState.SHIELD, true); sound(p, Reg.SHIELD_UP.get(), .8f, 1); } }
        }
        if (t == null) s.flags &= SuitState.NIGHT_VISION | SuitState.THERMAL | SuitState.DOCKED | SuitState.RACK | SuitState.FOLDING | SuitState.BROKEN | 0xFFFF0000;
        if (s.has(SuitState.SHIELD) && !SuitType.shields(t)) s.set(SuitState.SHIELD, false);
        boolean live = t != null && (energy > 0 || p.isCreative());
        modifier(p, Attributes.MOVEMENT_SPEED, MOD_SPEED, t == null ? 0 : live || ExoConfig.of(t).moveSpeed.get() < 0 ? ExoConfig.of(t).moveSpeed.get() : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(p, Attributes.ATTACK_DAMAGE, MOD_PUNCH, live ? ExoConfig.get(ExoConfig.of(t).punch) * (p.getMainHandItem().isEmpty() || p.getMainHandItem().is(Reg.NANO_TOOL.get()) ? 1 : ExoConfig.get(ExoConfig.PUNCH_ARMED)) : 0, AttributeModifier.Operation.ADD_VALUE);
        modifier(p, Attributes.STEP_HEIGHT, MOD_STEP, live && !SuitType.like(t, SuitType.MK1) ? .5 : 0, AttributeModifier.Operation.ADD_VALUE);

        if (Deep.sees(p) && !s.has(SuitState.NIGHT_VISION)) { if (p.tickCount % 40 == 0 || !p.hasEffect(MobEffects.NIGHT_VISION)) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false)); }
        else if (s.has(SuitState.NIGHT_VISION)) {
            if (head != null && !SuitType.like(head, SuitType.MK1) && Suit.use(p, ExoConfig.get(ExoConfig.NIGHT_VISION_COST))) {
                if (p.tickCount % 40 == 0 || !p.hasEffect(MobEffects.NIGHT_VISION)) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
            } else s.set(SuitState.NIGHT_VISION, false);
        } else if ((before & SuitState.NIGHT_VISION) == 0) {
            MobEffectInstance m = p.getEffect(MobEffects.NIGHT_VISION); // remove apenas o efeito criado por nos
            if (m != null && m.isAmbient() && !m.isVisible() && m.getDuration() <= 300) p.removeEffect(MobEffects.NIGHT_VISION);
        }
        if (s.has(SuitState.THERMAL) && (!canThermal(p) || !payThermal(p))) { s.set(SuitState.THERMAL, false); if (head != null) tell(p, "energy"); }
        Air.tick(p, s);
        if (t != null && t.primary == null && s.has(SuitState.FIRING) && SuitType.like(t, SuitType.MK1) && Suit.energy(p) > 0) flames(p, Research.feature(p, Research.OVERPRESSURE));
        trigger(p, t, s);
        ModuleServer.tick(p, t, live); Charger.tick(p); refresh(p); NanoServer.tick(p, s, t); CaseServer.tick(p, s); Dome.tick(p, s); JervisServer.tick(p, s); Deep.tick(p, s, t, live); Hive.tick(p); ZiplineEntity.tick(p, s);
        if (p.tickCount % 40 == 0 && Suit.full(p)) Awards.give(p, t.key);
        if (s.flags != before) Net.syncState(p);
    }

    /** Com outra tela aberta o jogo nao manda a armadura ao proprio jogador, e a carga dela parece congelar. */
    private static void refresh(ServerPlayer p) {
        if (p.containerMenu != p.inventoryMenu && p.tickCount % 5 == 0) for (EquipmentSlot q : Suit.SLOTS) if (Suit.at(p, q) != null) p.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2, 0, 36 + q.getIndex(), p.getItemBySlot(q)));
        if (p.containerMenu instanceof dev.exoarmors.block.DockMenu && p.tickCount % 5 == 0) for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(Reg.NANO_CORE.get())) p.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2, 0, i, p.getInventory().getItem(i))); // o botao do nucleo depende do que ha dentro dele
    }

    // ------------------------------------------------------------------ defesa
    @SubscribeEvent static void hurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        SuitType t = Suit.core(p);
        if (ModuleServer.shrug(p, e.getSource(), e.getAmount()) || Mole.cool(p, e.getSource())) { e.setCanceled(true); return; }
        if (t == null || !Suit.full(p)) { ModuleServer.react(p, e.getSource()); return; }
        if (Suit.state(p).has(SuitState.SHIELD) || Suit.state(p).has(SuitState.DOME)) {
            float through = shield(p, Suit.state(p), e.getSource(), e.getAmount());
            if (through <= 0) { e.setCanceled(true); return; }
            e.setAmount(through);
        }
        float pass = Ballistics.resist(p, t, e.getSource(), e.getAmount()); if (pass <= 0) { e.setCanceled(true); return; } e.setAmount(e.getAmount() * pass);
        ModuleServer.react(p, e.getSource());
        float cut = e.getAmount() * ExoConfig.get(ExoConfig.of(t).reduction).floatValue();
        if (cut > 0 && Suit.use(p, cut * ExoConfig.of(t).energyPerDamage.get())) e.setAmount(e.getAmount() - cut);
    }
    /** Limite do escudo dentro da janela, ja com o modulo. */
    public static double shieldLimit(Player p) { double v = ExoConfig.get(ExoConfig.SHIELD_LIMIT); return v <= 0 ? 0 : (v + SuitModule.SHIELD_CORE.force(Modules.active(p, SuitModule.SHIELD_CORE))) * (Suit.state(p).has(SuitState.DOME) ? ExoConfig.get(ExoConfig.DOME_LIMIT) : 1) * shieldBonus(p); }
    /** Absorve o golpe e devolve o que passou. Acima do limite dentro da janela o escudo quebra e so o excesso atinge o jogador. */
    static float shield(ServerPlayer p, SuitState s, DamageSource src, float amount) {
        int now = p.tickCount; float count = amount;
        if (now - s.blowAt < 10 && !src.is(DamageTypeTags.BYPASSES_COOLDOWN)) { // mesma tolerancia do jogo: lava e fogo batem todo tick
            if (amount <= s.blow) return 0;
            count = amount - s.blow;
        } else s.blowAt = now;
        s.blow = amount;
        double limit = shieldLimit(p); float sum = count;
        s.blows.removeIf(b -> now - b[0] >= ExoConfig.get(ExoConfig.SHIELD_WINDOW)); for (float[] b : s.blows) sum += b[1];
        float over = limit > 0 && sum > limit ? (float) Math.min(count, sum - limit) : 0;
        if (!Suit.use(p, (double) (count - over) * ExoConfig.get(ExoConfig.SHIELD_COST) / shieldBonus(p))) return amount;
        s.blows.add(new float[]{now, count});
        Vec3 at = src.getSourcePosition(), dir = at == null ? new Vec3(0, 1, 0) : at.subtract(p.position().add(0, .9, 0)).normalize();
        Net.fx(p, 3, new Vec3(count, 0, 0), dir);
        if (over <= 0) { sound(p, Reg.SHIELD_HIT.get(), .9f, .9f + p.getRandom().nextFloat() * .2f); return 0; }
        s.set(SuitState.SHIELD | SuitState.DOME, false); s.set(SuitState.BROKEN, true); s.shieldDown = ExoConfig.get(ExoConfig.SHIELD_RESTORE); Net.syncState(p);
        Net.fx(p, 4, Vec3.ZERO, dir); sound(p, Reg.SHIELD_BREAK.get(), 1.2f, 1); Awards.give(p, "shield_break");
        return over;
    }
    @SubscribeEvent static void flyableFall(net.neoforged.neoforge.event.entity.player.PlayerFlyableFallEvent e) { SuitSteps.fall(e.getEntity(), e.getDistance()); }
    @SubscribeEvent static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player q) SuitSteps.fall(q, e.getDistance());
        if (e.getEntity() instanceof ServerPlayer p && Suit.at(p, EquipmentSlot.FEET) != null && e.getDistance() > 3 && Suit.use(p, e.getDistance() * 30)) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ mineracao
    static boolean canMine(Player p, BlockState b) {
        SuitType t = Suit.core(p);
        if (t == null || t != SuitType.MK15 && (!Suit.state(p).has(SuitState.MINING) || !Research.feature(p, Research.MINING))) return false; // a Toupeira ja nasce com a broca
        if (!p.isCreative() && Suit.energy(p) < Suit.cost(p, ExoConfig.get(ExoConfig.MINE_COST))) return false;
        return reaches(t, b);
    }
    /** A ferramenta desta armadura da conta deste bloco. */
    static boolean reaches(SuitType t, BlockState b) {
        TagKey<Block> no = switch (ExoConfig.get(ExoConfig.of(t).mineTier)) {
            case "wood" -> BlockTags.INCORRECT_FOR_WOODEN_TOOL; case "stone" -> BlockTags.INCORRECT_FOR_STONE_TOOL;
            case "iron" -> BlockTags.INCORRECT_FOR_IRON_TOOL; case "diamond" -> BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
            default -> BlockTags.INCORRECT_FOR_NETHERITE_TOOL; };
        return !b.is(no);
    }
    @SubscribeEvent static void speed(PlayerEvent.BreakSpeed e) {
        if (canMine(e.getEntity(), e.getState())) e.setNewSpeed((float) Math.max(e.getNewSpeed(), 1.5 * ExoConfig.get(ExoConfig.of(Suit.core(e.getEntity())).mineSpeed)));
    }
    @SubscribeEvent static void harvest(PlayerEvent.HarvestCheck e) { if (!e.canHarvest() && canMine(e.getEntity(), e.getTargetBlock())) e.setCanHarvest(true); }

    @SubscribeEvent(priority = EventPriority.LOWEST) static void broke(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.isCanceled()) return;
        SuitState s = Suit.state(p);
        if (s.beaming) return; // blocos do feixe nao rendem dados
        SuitType t = Suit.core(p);
        if (t == null) { if (e.getState().is(Tags.Blocks.ORES) && Research.field(p)) Research.add(p, 0, ExoConfig.get(ExoConfig.DATA_PER_ORE), "ore"); return; }
        if (++s.minedBlocks % ExoConfig.get(ExoConfig.DATA_BLOCKS) == 0) Research.add(p, t.tier, 1, "mine");
        if (p.getMainHandItem().is(Reg.NANO_TOOL.get()) && !canMine(p, e.getState())) { Suit.use(p, ExoConfig.get(ExoConfig.MINE_COST)); return; }
        if (!canMine(p, e.getState())) return;
        Suit.use(p, ExoConfig.get(ExoConfig.MINE_COST)); if (t == SuitType.MK15) { Mole.dig(p, s, e.getPos(), e.getState()); return; }
        if (s.breaking || !s.has(SuitState.AREA) || p.isSecondaryUseActive() || !Research.feature(p, Research.AREA)) return;
        Direction.Axis ax = p.pick(p.blockInteractionRange() + 1, 1, false) instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getDirection().getAxis() : p.getNearestViewDirection().getAxis();
        float hard = e.getState().getDestroySpeed(p.level(), e.getPos());
        s.breaking = true;
        try {
            for (BlockPos q : BlockPos.betweenClosed(e.getPos().offset(-1, -1, -1), e.getPos().offset(1, 1, 1))) {
                if (q.equals(e.getPos()) || ax.choose(q.getX() - e.getPos().getX(), q.getY() - e.getPos().getY(), q.getZ() - e.getPos().getZ()) != 0) continue;
                BlockState b = p.level().getBlockState(q);
                float d = b.getDestroySpeed(p.level(), q);
                // nao quebra maquinas nem blocos muito mais duros que o alvo
                if (b.isAir() || d < 0 || d > hard + 3 || b.hasBlockEntity() || !canMine(p, b)) continue;
                p.gameMode.destroyBlock(q.immutable());
            }
        } finally { s.breaking = false; }
    }

    /** Clicar com outra armadura na mao trocaria a vestida. */
    @SubscribeEvent static void swap(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        ItemStack s = e.getItemStack(); if (Equipable.get(s) == null || s.getItem() instanceof BlockItem || Suit.at(e.getEntity(), e.getEntity().getEquipmentSlotForItem(s)) == null) return;
        e.setCanceled(true); e.setCancellationResult(net.minecraft.world.InteractionResult.FAIL); if (e.getEntity() instanceof ServerPlayer p) tell(p, "locked_on");
    }
    /** Agachado com algo na mao o jogo pularia o bloco: na Doca MK3 o clique guarda a MK4 mesmo assim. */
    @SubscribeEvent static void sneak(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity(); var b = e.getLevel().getBlockState(e.getPos()).getBlock(); if (!p.isSecondaryUseActive() || !(b == Reg.NANO_DOCK.get() || b == Reg.NANO_DOCK_PART.get())) return; boolean[] core = {false};
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) core[0] |= full(p.getInventory().getItem(i)); dev.exoarmors.compat.CuriosBridge.each(p, SuitServer::full, (s, q) -> core[0] = true); if (core[0]) e.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE);
    }
    private static boolean full(ItemStack s) { return s.is(Reg.NANO_CORE.get()) && NanoStore.of(s).count() > 0; }

    // ------------------------------------------------------------------ dados
    @SubscribeEvent static void killed(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            SuitType t = Suit.core(p);
            if (t != null || Research.field(p)) Research.add(p, t == null ? 0 : t.tier, ExoConfig.get(ExoConfig.DATA_PER_KILL) * (e.getEntity().getMaxHealth() >= 100 ? 10 : 1), "kill");
        }
    }
    @SubscribeEvent static void crafted(PlayerEvent.ItemCraftedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Research.field(p)) Research.discover(p, BuiltInRegistries.ITEM.getKey(e.getCrafting().getItem()).withPrefix("craft/"), 0, ExoConfig.get(ExoConfig.DATA_PER_CRAFT), "craft");
    }
    @SubscribeEvent static void logout(PlayerEvent.PlayerLoggedOutEvent e) { if (e.getEntity() instanceof ServerPlayer p) { Hive.forget(p); ZiplineEntity.hold(p, 0, false); } }
    @SubscribeEvent static void login(PlayerEvent.PlayerLoggedInEvent e) { resync(e.getEntity()); }
    @SubscribeEvent static void respawn(PlayerEvent.PlayerRespawnEvent e) { resync(e.getEntity()); }
    @SubscribeEvent static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { resync(e.getEntity()); }
    private static void resync(Player pl) { if (pl instanceof ServerPlayer p) { Net.syncData(p); Suit.state(p).set(SuitState.MOMENTARY, false); Net.syncState(p); } }
    @SubscribeEvent static void track(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer t && e.getEntity() instanceof ServerPlayer w) PacketDistributor.sendToPlayer(w, new Net.StateSync(t.getId(), Suit.state(t).flags));
    }
    private SuitServer() {}
}

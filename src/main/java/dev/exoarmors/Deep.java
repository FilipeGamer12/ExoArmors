package dev.exoarmors;

import dev.exoarmors.data.SuitState;
import dev.exoarmors.entity.HarpoonEntity;
import dev.exoarmors.net.Net;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.*;

/** MK2.6 DeepSea: nada rapido, enxerga no fundo, tem arpao e sonar, e os guardioes a ignoram. Em terra anda normal; no ar, voa perto do chao. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class Deep {
    private static final ResourceLocation SWIM = ExoArmors.id("deep_swim"), DIG = ExoArmors.id("deep_dig"); private static final int PING = 100; /** Para testes. */ public static int pings;
    /** 40 km/h: ate aqui o voo ganha velocidade depressa; dali ate o maximo, aos poucos. */
    public static final double CRUISE = 40 / 72d;
    public static boolean worn(LivingEntity p) { return Suit.core(p) == SuitType.MK26; }
    /** Blocos livres abaixo dos pes, ate max. Agua conta como chao. */
    public static double height(Player p, double max) { Vec3 a = p.position(), b = a.add(0, -max, 0); HitResult h = p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)); return h.getType() == HitResult.Type.MISS ? max : Math.max(0, a.y - dev.exoarmors.compat.Ships.hit(p.level(), h).y); }
    public static int ceiling() { return ExoConfig.get(ExoConfig.DEEP_CEILING); }
    /** O visor clareia o fundo sozinho. */
    static boolean sees(Player p) { return Suit.at(p, EquipmentSlot.HEAD) == SuitType.MK26 && p.isUnderWater() && Suit.energy(p) > 0; }

    static void tick(ServerPlayer p, SuitState s, SuitType t, boolean live) {
        boolean on = t == SuitType.MK26 && live, wet = on && p.isInWater() && !p.getAbilities().flying; Vec3 v = p.getKnownMovement(); if (wet && v.lengthSqr() > .02) wet = Suit.drain(p, ExoConfig.get(ExoConfig.of(t).boostCost));
        SuitServer.modifier(p, NeoForgeMod.SWIM_SPEED, SWIM, wet ? ExoConfig.get(ExoConfig.SWIM_POWER) : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE); SuitServer.modifier(p, Attributes.SUBMERGED_MINING_SPEED, DIG, wet ? .8 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (s.has(SuitState.SONAR)) { if (!on) s.set(SuitState.SONAR, false); else if (p.tickCount % PING == 0) ping(p, true); }
        if (t != SuitType.MK26 || !s.has(SuitState.FLIGHT)) { s.high = 0; return; } if (p.isInWater()) { SuitServer.setFlight(p, s, false); return; } // mergulhou
        if (v.horizontalDistance() > CRUISE + .02 && !Suit.drain(p, ExoConfig.get(ExoConfig.of(t).boostCost))) { SuitServer.setFlight(p, s, false); SuitServer.tell(p, "energy"); return; }
        s.high = height(p, ceiling() + 6) > ceiling() + 4 && v.y > -.02 ? s.high + 1 : 0; if (s.high > 60) { s.high = 0; SuitServer.setFlight(p, s, false); SuitServer.tell(p, "ceiling"); } // o cliente ja o faz descer; isto so pega quem burla
    }

    static void harpoon(ServerPlayer p) {
        HarpoonEntity h = HarpoonEntity.of(p); if (h != null) { if (h.age() > 8) h.release(); return; } if (!Suit.use(p, ExoConfig.get(ExoConfig.HARPOON_COST))) { SuitServer.tell(p, "energy"); return; }
        boolean wet = p.isUnderWater(); float dmg = ModuleServer.amplify(p, ExoConfig.get(ExoConfig.HARPOON_DAMAGE).floatValue()) * (wet ? 1 : .5f); Vec3 from = SuitServer.hand(p, true), dir = SuitServer.aimFrom(p, from); p.serverLevel().addFreshEntity(new HarpoonEntity(p, dmg, from, dir.scale(wet ? 2.6 : 1.8)));
        Net.fx(p, 2, from, new Vec3(1, 0, 0)); SuitServer.sound(p, Reg.HARPOON_FIRE.get(), .9f, 1); if (wet) p.serverLevel().sendParticles(ParticleTypes.BUBBLE, from.x, from.y, from.z, 14, .1, .1, .1, .2);
    }
    static void sonar(ServerPlayer p) { ping(p, false); }
    /** Um estalo de sonar: todo ser vivo ao alcance aparece por alguns segundos, mesmo atras de rochas. Fora d'agua ele alcanca metade. */
    private static void ping(ServerPlayer p, boolean again) {
        double r = ExoConfig.get(ExoConfig.SONAR_RANGE) * (p.isUnderWater() ? 1 : .5); if (again && !Suit.use(p, ExoConfig.of(SuitType.MK26).secondaryCost.get())) { Suit.state(p).set(SuitState.SONAR, false); SuitServer.tell(p, "energy"); return; }
        pings++; Net.fx(p, 8, new Vec3(r, 0, 0), p.position()); SuitServer.sound(p, Reg.SONAR.get(), again ? .55f : 1, 1); if (again) return;
        int n = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e != p && e.isAlive() && !e.isSpectator() && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && e.distanceTo(p) <= r).size(); p.displayClientMessage(Component.translatable("message.exoarmors.sonar", n, (int) r).withColor(dev.exoarmors.data.Paint.light(p)), true);
    }
    /** Intermitente: um estalo a cada cinco segundos, ate desligar. */
    static void loop(ServerPlayer p, SuitState s) { boolean on = !s.has(SuitState.SONAR); s.set(SuitState.SONAR, on); Net.syncState(p); if (on) ping(p, true); p.displayClientMessage(Component.translatable("message.exoarmors.sonar_loop." + (on ? "on" : "off")).withColor(dev.exoarmors.data.Paint.light(p)), true); }

    // ------------------------------------------------------------------ guardioes
    @SubscribeEvent static void target(LivingChangeTargetEvent e) { if (e.getEntity() instanceof Guardian && e.getNewAboutToBeSetTarget() instanceof Player p && worn(p)) e.setCanceled(true); }
    @SubscribeEvent static void struck(LivingIncomingDamageEvent e) { if (e.getEntity() instanceof Player p && worn(p) && e.getSource().getEntity() instanceof Guardian) e.setCanceled(true); }
    /** A fadiga do guardiao anciao tambem nao pega. */
    @SubscribeEvent static void curse(MobEffectEvent.Applicable e) { if (e.getEntity() instanceof Player p && worn(p) && e.getEffectInstance() != null && e.getEffectInstance().is(MobEffects.DIG_SLOWDOWN) && !p.level().getEntitiesOfClass(ElderGuardian.class, p.getBoundingBox().inflate(60)).isEmpty()) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY); }
    private Deep() {}
}

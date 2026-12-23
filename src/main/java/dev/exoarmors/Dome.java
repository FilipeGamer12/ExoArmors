package dev.exoarmors;

import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Escudo em cupula da MK4: cobre quem estiver em volta, barra projeteis e empurra os hostis para fora. Usa o mesmo escudo, com limite maior. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class Dome {
    public static double radius() { return ExoConfig.get(ExoConfig.DOME_RADIUS); }
    static void toggle(ServerPlayer p, SuitState s) {
        if (!Research.feature(p, Research.SHIELD)) { SuitServer.tell(p, "locked"); return; }
        if (s.has(SuitState.BROKEN)) { SuitServer.tell(p, "shield_wait"); return; }
        boolean on = !s.has(SuitState.DOME); s.set(SuitState.DOME, on); if (on) { s.set(SuitState.SHIELD, false); s.set(SuitState.CLOAK, false); } Net.syncState(p);
        SuitServer.sound(p, on ? Reg.SHIELD_UP.get() : Reg.SHIELD_DOWN.get(), 1, .75f); p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.exoarmors.dome." + (on ? "on" : "off")).withColor(Paint.light(p)), true);
    }
    /** Hostis e quem acabou de bater no dono ficam de fora; o resto e protegido. */
    static boolean covers(ServerPlayer p, Entity e) { return e != p && e instanceof LivingEntity l && !(e instanceof Enemy) && l != p.getLastHurtByMob() && inside(p, e); }
    private static boolean inside(Player p, Entity e) { double r = radius(); return e.level() == p.level() && e.distanceToSqr(p) < r * r; }
    static void tick(ServerPlayer p, SuitState s) {
        if (!s.has(SuitState.DOME)) return;
        if (!Suit.full(p) || s.has(SuitState.DOCKED) || !Suit.drain(p, ExoConfig.get(ExoConfig.DOME_COST))) { s.set(SuitState.DOME, false); SuitServer.sound(p, Reg.SHIELD_DOWN.get(), .8f, .75f); return; }
        double r = radius(); ServerLevel l = p.serverLevel(); Vec3 c = p.position().add(0, 1, 0);
        for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(r + 2), e -> e instanceof Projectile || e instanceof Enemy && e instanceof LivingEntity)) {
            Vec3 d = e.position().add(0, e.getBbHeight() / 2, 0).subtract(c); double far = d.length();
            if (e instanceof Projectile q) {
                Entity o = q.getOwner(); if (o == p || o instanceof LivingEntity w && covers(p, w) || far > r + q.getDeltaMovement().length() || q.getDeltaMovement().dot(d) > 0 || q.getDeltaMovement().lengthSqr() < .01) continue;
                Net.fx(p, 3, new Vec3(4, 0, 0), d.normalize()); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, q.getX(), q.getY(), q.getZ(), 12, .1, .1, .1, .2); SuitServer.sound(p, Reg.SHIELD_HIT.get(), .7f, 1.2f); Suit.use(p, ExoConfig.get(ExoConfig.SHIELD_COST) * 4); q.discard();
            } else if (far < r && !e.getType().is(NanoServer.KING_IGNORES)) { Vec3 out = d.multiply(1, 0, 1); out = out.lengthSqr() < .01 ? new Vec3(1, 0, 0) : out.normalize(); e.setDeltaMovement(out.x * .55, Math.max(.1, e.getDeltaMovement().y), out.z * .55); e.hurtMarked = true; }
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGH) static void guard(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !(e.getEntity().level() instanceof ServerLevel l) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return; DamageSource src = e.getSource();
        for (ServerPlayer p : l.players()) {
            SuitState s = Suit.state(p); if (!s.has(SuitState.DOME) || !covers(p, e.getEntity()) || src.getEntity() == p) continue;
            float through = SuitServer.shield(p, s, src, e.getAmount()); if (through <= 0) { e.setCanceled(true); return; } e.setAmount(through); return;
        }
    }
    private Dome() {}
}

package dev.exoarmors.client;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Socos e motores da armadura, baixinhos, ouvidos por quem estiver perto. Os passos ficam em SuitSteps. O modulo Abafador cala tudo. */
public final class SuitSounds {
    private static final class Track { int punch; Motor motor; }
    private static final Map<Player, Track> ALL = new WeakHashMap<>();
    /** Para testes: quantos de cada ja tocaram. */
    public static int punches, motors;
    static void tick(Minecraft mc) {
        for (Player p : mc.level.players()) {
            SuitType t = Suit.core(p); if (t == null) { ALL.remove(p); continue; }
            Track k = ALL.computeIfAbsent(p, q -> new Track()); boolean quiet = SuitSteps.muffled(p) || p.isSpectator() || Suit.state(p).has(SuitState.CLOAK); if (k.punch > 0) k.punch--;
            boolean digging = p == mc.player && mc.gameMode != null && mc.gameMode.isDestroying();
            if (t != null && p.swinging && p.swingTime <= 1 && k.punch == 0 && !digging && !quiet && (p.getMainHandItem().isEmpty() || p.getMainHandItem().is(Reg.NANO_TOOL.get()))) { k.punch = 7; punches++; play(p, SuitType.like(t, SuitType.MK1) ? Reg.PUNCH_PISTON.get() : Reg.PUNCH.get(), SuitType.like(t, SuitType.MK1) ? .34f : .22f, 1.12f - .07f * t.tier + p.getRandom().nextFloat() * .08f); if (SuitType.like(t, SuitType.MK1)) { play(p, SoundEvents.MACE_SMASH_GROUND, .22f, 1.05f); play(p, SoundEvents.ANVIL_LAND, .06f, .7f); } }
            boolean fly = flying(p); if (fly && !quiet && (k.motor == null || k.motor.isStopped())) { motors++; mc.getSoundManager().play(k.motor = new Motor(p)); }
        }
    }
    private static boolean flying(Player p) { return Suit.state(p).has(SuitState.FLIGHT) && !p.onGround() && !p.isRemoved() && Suit.core(p) != null; }
    private static void play(Player p, SoundEvent s, float v, float pitch) { p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, v, pitch, false); }

    /** Motor continuo: sobe de tom no impulso e morre aos poucos quando o voo acaba. */
    private static final class Motor extends AbstractTickableSoundInstance {
        private final Player p; private float power;
        Motor(Player p) { super(Reg.FLIGHT_LOOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom()); this.p = p; looping = true; delay = 0; volume = .001f; x = p.getX(); y = p.getY(); z = p.getZ(); }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            boolean on = flying(p) && !SuitSteps.muffled(p); SuitType t = Suit.core(p); float b = SuitAnim.of(p).boost; power = Mth.approach(power, on ? 1 : 0, on ? .08f : .12f); if (!on && power <= 0) { stop(); return; }
            x = p.getX(); y = p.getY(); z = p.getZ(); volume = power * (.13f + .2f * b); pitch = (t == null ? 1 : 1.12f - .08f * t.tier) * (.86f + .34f * b);
        }
    }
    private SuitSounds() {}
}

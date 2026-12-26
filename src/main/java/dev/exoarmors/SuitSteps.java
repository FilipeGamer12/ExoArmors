package dev.exoarmors;

import dev.exoarmors.data.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** Passos da armadura, no lugar dos do jogo. Roda dos dois lados: quem anda ouve na hora, os outros pelo servidor. */
public final class SuitSteps {
    /** Para testes: quantos passos o cliente ja deu. */
    public static int steps, falls, soaked;
    public static boolean muffled(Player p) { for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(p, s) != null && Modules.of(p.getItemBySlot(s)).on(SuitModule.MUFFLER)) return true; return false; }
    /** Falso deixa o jogo tocar o passo dele: sem as botas, com o Abafador ou camuflado. */
    public static boolean step(Player p) {
        SuitType t = Suit.at(p, EquipmentSlot.FEET); if (t == null || muffled(p) || Suit.state(p).has(SuitState.CLOAK)) return false;
        boolean steam = SuitType.like(t, SuitType.MK1), nano = t == SuitType.MK4, wet = p.isInWater(); if (p.level().isClientSide) { steps++; if (wet) soaked++; } // na agua, o mesmo passo abafado
        p.level().playSound(p, p.getX(), p.getY(), p.getZ(), steam ? (wet ? Reg.STEP_STEAM_WET : Reg.STEP_STEAM).get() : nano ? (wet ? Reg.STEP_NANO_WET : Reg.STEP_NANO).get() : (wet ? Reg.STEP_SERVO_WET : Reg.STEP_SERVO).get(), SoundSource.PLAYERS, steam ? .34f : nano ? .26f : .3f, (t.tier == 3 ? 1.15f : 1) * (.96f + p.getRandom().nextFloat() * .08f));
        return true;
    }
    /** A pancada do pouso de heroi, em ponto menor. */
    private static void heavy(Player p, float v, float pitch) { p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, v, pitch); p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, v * .32f, pitch * .65f); }
    /** Queda de mais de 3 blocos com as botas da MK1, inclusive a do salto a vapor: no servidor, para todos ouvirem. */
    static void fall(Player p, double far) { if (!p.level().isClientSide && far > 3 && SuitType.like(Suit.at(p, EquipmentSlot.FEET), SuitType.MK1) && !muffled(p) && !p.isInWater()) { falls++; heavy(p, Math.min(.9f, .45f + (float) far * .02f), .75f); } }
    /** Dobradicas da MK1: ar e servo juntos. more: a segunda metade do movimento, so o servo. */
    public static void hinge(net.minecraft.world.level.Level l, double x, double y, double z, boolean more) { if (!more) l.playSound(null, x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .5f, .75f); l.playSound(null, x, y, z, Reg.STEP_STEAM.get(), SoundSource.PLAYERS, .6f, more ? .92f : .85f); }
    private SuitSteps() {}
}

package dev.exoarmors;

import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** Quanto tempo cada armadura aguenta debaixo d'agua. O capacete guarda o ar; acabou, restam os pulmoes do jogador. Fora d'agua ele se renova em dez segundos. */
public final class Air {
    public static final int ENDLESS = -1; private static final String KEY = "exoarmors_air";
    /** Ticks de ar deste capacete com o Suporte de Vida que ele tiver; 0 nao veda, ENDLESS nunca acaba. */
    public static int limit(Player p) {
        SuitType h = Suit.at(p, EquipmentSlot.HEAD); if (h == null) return 0; int base = 20 * ExoConfig.get(ExoConfig.of(h).air), n = Modules.active(p, SuitModule.LIFE_SUPPORT);
        if (n <= 0) return base; if (h == SuitType.MK26 && n >= 3) return ENDLESS; return base * (1 + n); // o modulo so existe da MK2 em diante
    }
    private static boolean gills(Player p) { return p.isCreative() || p.hasEffect(MobEffects.WATER_BREATHING) || p.hasEffect(MobEffects.CONDUIT_POWER); }
    static void tick(ServerPlayer p, SuitState s) {
        if (p.tickCount < 3) s.air = p.getPersistentData().getInt(KEY); int max = limit(p), was = s.air; boolean wet = p.isUnderWater(), use = wet && !gills(p) && max != 0 && Suit.energy(p) > 0;
        if (use && (max == ENDLESS || s.air < max)) { p.setAirSupply(p.getMaxAirSupply()); if (max > 0) s.air++; if (Modules.active(p, SuitModule.LIFE_SUPPORT) > 0) Suit.use(p, ExoConfig.get(SuitModule.LIFE_SUPPORT.config().cost)); }
        else if (!wet && s.air > 0) s.air = Math.max(0, s.air - Math.max(1, (Math.max(max, s.air) + 199) / 200));
        if (use && max > 0) for (int k : new int[]{4, 10}) if (max > 600 && was < max - max / k && s.air >= max - max / k) warn(p, max - s.air); if (use && max > 0 && was < max && s.air >= max) { SuitServer.tell(p, "air_out"); p.playNotifySound(Reg.AIR_LOW.get(), SoundSource.PLAYERS, 1, .8f); }
        if (p.tickCount % 10 == 0 && (s.air != s.airSent || max != s.airMax)) { s.airSent = s.air; s.airMax = max; PacketDistributor.sendToPlayer(p, new Net.Air(s.air, max)); p.getPersistentData().putInt(KEY, s.air); }
    }
    private static void warn(ServerPlayer p, int left) { p.playNotifySound(Reg.AIR_LOW.get(), SoundSource.PLAYERS, .8f, 1); p.displayClientMessage(Component.translatable("message.exoarmors.air_low", clock(left)).withColor(0xFFC23C), true); }
    public static String clock(int ticks) { int t = Math.max(0, ticks) / 20; return t >= 3600 ? String.format("%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60) : String.format("%d:%02d", t / 60, t % 60); }
    private Air() {}
}

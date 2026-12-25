package dev.exoarmors.compat;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Ponte com o Ad Astra. Sem o mod, nada aqui toca nas classes dele. */
public final class AdAstra {
    public static final boolean LOADED = ModList.get().isLoaded("ad_astra");
    /** Vedacao: traje completo, MK2 ou melhor. Sucata a vapor e placas de maleta nao seguram vacuo. */
    public static boolean sealed(LivingEntity e) { return Suit.full(e) && Suit.core(e).tier >= 2 && Suit.core(e) != SuitType.MK25; }
    public static boolean guards(LivingEntity e, SuitModule m) { return sealed(e) && Modules.active(e, m) > 0; }
    /** Potencia do sol onde o jogador esta (1 = superficie da Terra), ou -1 se o jogo comum decide. */
    public static double sun(ServerLevel l) { return LOADED ? AdAstraCompat.sun(l) : -1; }
    /** A cada segundo: gasta a energia dos sistemas que o ambiente exige. */
    public static void tick(ServerPlayer p) { if (LOADED) AdAstraCompat.tick(p); }
    private AdAstra() {}
}

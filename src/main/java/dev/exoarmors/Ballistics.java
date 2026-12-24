package dev.exoarmors;

import dev.exoarmors.data.SuitState;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** Blindagem contra armas de fogo de outros mods. Cada calibre tem uma forca, parecida com a energia do disparo em joules; cada armadura para tudo ate o seu limite e so enfraquece o que passa dele. */
public final class Ballistics {
    /** Um disparo: municao, arma, dano por projetil e se ela perfura blindagem. */
    public record Shot(ResourceLocation ammo, float damage, boolean pierce) {}
    /** Ate este limite entram, nesta ordem: 9 mm e .45 ACP; 5,56; .45-70; .50 BMG comum. */
    public static final int LIGHT = 600, RIFLE = 1_750, HEAVY = 4_200, SHELL = 9_000;
    private static final int ANTI = 8_900, ROCKET = 60_000;
    /** Quem sabe ler o disparo a partir do dano; nulo sem um mod de armas. */
    public static Function<DamageSource, Shot> reader;
    /** Esta com uma arma de fogo na mao? Nulo sem um mod de armas. */
    public static java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> armed;

    /** Trechos do nome da municao, sem pontuacao, do mais especifico para o mais geral. Os pacotes de armas repetem estes nomes. */
    private static final Map<String, Integer> KNOWN = new LinkedHashMap<>();
    private static void put(int force, String... names) { for (String n : names) KNOWN.put(n, force); }
    static {
        put(ROCKET, "rocket", "rpg", "missile"); put(8_500, "40mm", "40x46", "40x53", "grenade");
        put(ANTI, "50bmg", "127x99", "127x108", "145x114", "408", "20mm"); put(6_800, "338"); put(5_200, "300winmag", "300wm", "300mag");
        put(HEAVY, "4570"); put(3_900, "3006", "68x51", "277fury", "792x57", "8mmmauser"); put(3_600, "762x54"); put(3_500, "762x51", "308", "500mag", "500sw");
        put(2_600, "12g", "12ga", "buckshot", "slug"); put(2_050, "762x39"); put(2_000, "50ae"); put(1_900, "58x42", "792x33"); put(1_850, "300blk", "300aac"); put(RIFLE, "556", "223"); put(1_500, "44mag"); put(1_400, "545x39");
        put(850, "357", "57x28"); put(700, "9x39"); put(800, "46x30", "10mm"); put(LIGHT, "40sw"); put(560, "45acp", "acp45"); put(550, "762x25"); put(500, "9mm", "9x19", "9x18", "380acp"); put(440, "22wmr", "22lr");
    }
    private static final Object[][] LABELS = {{500, "9 mm"}, {560, ".45 ACP"}, {RIFLE, "5.56"}, {2_050, "7.62×39"}, {3_500, ".308"}, {HEAVY, ".45-70"}, {6_800, ".338"}, {ANTI, ".50 BMG"}};
    /** O maior calibre conhecido que esta armadura para; vazio se nenhum. */
    public static String label(SuitType t) { int max = limit(t); String s = ""; for (Object[] l : LABELS) if ((int) l[0] <= max) s = (String) l[1]; return s; }
    public static int limit(SuitType t) { return ExoConfig.get(ExoConfig.of(t).bulletLimit); }

    /** Municao desconhecida: estima pelo dano que ela causa. */
    public static int force(ResourceLocation ammo, float damage) {
        for (String s : ExoConfig.get(ExoConfig.CALIBERS)) { int i = s.lastIndexOf('='); if (i > 0 && s.substring(0, i).trim().equals(ammo.toString())) try { return Integer.parseInt(s.substring(i + 1).trim()); } catch (NumberFormatException e) { /* linha invalida */ } }
        String n = ammo.getPath().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""); for (var e : KNOWN.entrySet()) if (n.contains(e.getKey())) return e.getValue();
        return (int) Math.clamp(damage * 230, 500, 8_500);
    }
    /** Quanto do dano passa pela blindagem (0-1). A municao perfurante so faz diferenca nos calibres antimaterial. */
    public static float through(int limit, int force, boolean pierce) { if (pierce && force >= ANTI && force < ROCKET) force *= 2; return force <= limit ? 0 : 1 - (float) limit / force; }

    /** 1 = nada muda: nao foi um disparo, a armadura esta incompleta ou nao ha energia para segura-lo. */
    static float resist(ServerPlayer p, SuitType t, DamageSource src, float amount) { Shot s = reader == null ? null : reader.apply(src); return s == null ? 1 : resist(p, t, s, amount, src.getSourcePosition()); }
    private static float resist(ServerPlayer p, SuitType t, Shot s, float amount, Vec3 at) {
        if (!ExoConfig.get(ExoConfig.BULLETPROOF)) return 1; float pass = through(limit(t), force(s.ammo, s.damage), s.pierce);
        if (!Suit.use(p, amount * (1 - pass) * ExoConfig.of(t).energyPerDamage.get())) return 1;
        if (pass <= 0) ping(p, at); return pass;
    }
    /** Antes de a bala acertar: se a armadura a para por completo, ela nem empurra, nem incendeia, nem explode. Com o escudo erguido, quem segura e ele. */
    public static boolean stops(ServerPlayer p, Shot s, float amount, Vec3 at) {
        SuitType t = Suit.core(p); if (t == null || !Suit.full(p) || p.isCreative() || Suit.state(p).has(SuitState.SHIELD) || Suit.state(p).has(SuitState.DOME)) return false;
        return through(limit(t), force(s.ammo, s.damage), s.pierce) <= 0 && resist(p, t, s, amount, at) <= 0;
    }
    private static void ping(ServerPlayer p, Vec3 at) {
        SuitState s = Suit.state(p); if (s.pinged == p.tickCount) return; s.pinged = p.tickCount; // rajadas e chumbo de escopeta soam uma vez por tick
        Vec3 c = p.position().add(0, p.getBbHeight() * .62, 0), d = at == null ? p.getLookAngle() : at.subtract(c); d = d.lengthSqr() < .01 ? p.getLookAngle() : d.normalize(); Vec3 q = c.add(d.scale(.55));
        ServerLevel l = p.serverLevel(); l.sendParticles(ParticleTypes.CRIT, q.x, q.y, q.z, 5, .08, .12, .08, .35); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 3, .05, .08, .05, .4);
        l.playSound(null, q.x, q.y, q.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .16f, 1.75f + p.getRandom().nextFloat() * .25f);
    }
    private Ballistics() {}
}

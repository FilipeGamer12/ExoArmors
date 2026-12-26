package dev.exoarmors.client;

import dev.exoarmors.*;
import dev.exoarmors.data.SuitState;
import java.util.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Valores de animacao suavizados por entidade. */
public final class SuitAnim {
    private static final Map<Entity, SuitAnim> ALL = new WeakHashMap<>();
    public static final SuitAnim IDLE = new SuitAnim();
    /** A partir deste ponto as placas ja envolvem o corpo e o jogador pode sumir por baixo. */
    public static final float SEALED = .86f;
    /** Ajuste com que a doca entrega e recolhe as pecas: fechadas, mas ainda folgadas. */
    public static final float DOCK_FIT = .855f;
    static { Arrays.fill(IDLE.assemble, 1); Arrays.fill(IDLE.assembleO, 1); }

    public float wings, wingsO, boost, boostO, fire, fireO, slam, slamO, kickR, kickRO, kickL, kickLO, drones = 1, dronesO = 1, shield, shieldO, charge, chargeO, shake, shatter, shatterO, fight, fightO, cloak, cloakO, dome, domeO;
    /** Voo com inercia: inclinacao lateral, bico, velocidades no eixo do corpo (blocos por tick), decolagem e freada. */
    public float bank, bankO, nose, noseO, fwd, fwdO, side, sideO, rise, riseO, launch, launchO, beam, beamO, brake, brakeO, speed; boolean boomed; private boolean flew; private float yawWas = Float.NaN;
    private void soar(LivingEntity e, boolean fly) {
        bankO = bank; noseO = nose; fwdO = fwd; sideO = side; riseO = rise; launchO = launch; brakeO = brake; beamO = beam; beam = Math.max(0, beam - .06f); Vec3 v = e.position().subtract(e.xo, e.yo, e.zo); if (v.lengthSqr() > 100) v = Vec3.ZERO; float now = (float) v.length(); boolean auto = !Float.isNaN(steerYaw);
        fwd = Mth.lerp(.25f, fwd, (float) v.dot(Vec3.directionFromRotation(0, e.yBodyRot))); side = Mth.lerp(.25f, side, (float) v.dot(Vec3.directionFromRotation(0, e.yBodyRot + 90))); rise = Mth.lerp(.3f, rise, (float) v.y);
        float yaw = auto ? steerYaw : e.getYRot(), turn = Float.isNaN(yawWas) ? 0 : Mth.wrapDegrees(yaw - yawWas); yawWas = yaw; float to = fly ? Mth.clamp(turn * Mth.lerp(boost, 1.4f, 5.5f) + side * Mth.lerp(boost, 46, 30), -Mth.lerp(boost, 17, 50), Mth.lerp(boost, 17, 50)) : 0; bank = Mth.lerp(fly ? .16f : .3f, bank, to);
        nose = Mth.lerp(.3f, nose, auto ? steerPitch : e.getXRot()); launch = fly && !flew ? 1 : Math.max(0, launch - .065f); flew = fly; brake = Mth.lerp(.2f, brake, fly ? Mth.clamp((speed - now) * 7, 0, 1) : 0); speed = Mth.lerp(.4f, speed, now);
    }
    /** Dobra do joelho em voo: solto ao pairar, esticado em impulso, recolhido na decolagem. */
    float knee(boolean right, float pt) { float w = l(pt, wingsO, wings) * (1 - l(pt, boostO, boost)), k = l(pt, launchO, launch), t = landAge < 0 ? 1 : 0; return t * w * ((right ? .28f : .62f) + Mth.sin((now + pt) * .07f + (right ? 0 : 1.7f)) * .07f + Mth.clamp(l(pt, fwdO, fwd) * .7f, -.15f, .4f) - Math.min(.3f, Math.max(0, l(pt, riseO, rise)) * .9f)) * (1 - k * .8f); }
    private int now;
    /** Especialistas: broca, turbina ou bico trabalhando, quanto ja giraram, garra na parede, passo da escalada, arpao fora e abelhas na colmeia. */
    public float dig, digO, spin, spinO, climb, climbO, reach, hold, holdO; public boolean harpoon, lamp = true; /** DeepSea: helices no mundo, para onde sopram, e quando foram desenhadas. */ public final Vec3[] prop = {Vec3.ZERO, Vec3.ZERO}, wash = {Vec3.ZERO, Vec3.ZERO}; public long propAt = -10; public final float[] bee = {1, 1, 1, 1}, beeO = {1, 1, 1, 1};
    /** Cena da maleta (CaseFx): tick (-1 parada), modo, guardando, onde e para onde o jogador olhava, e a pintura. */
    public int foldAge = -1; public int foldMode; public boolean foldOff; float foldYaw; Vec3 foldAt = Vec3.ZERO; dev.exoarmors.data.Paint foldPaint;
    /** O capacete da maleta ainda nao fechou. */
    public boolean open() { return foldAge >= 0 && !foldOff && assemble[0] < 1; }
    /** MK4 saindo do corpo: quanto dela ainda aparece em cada peca, e com que pintura. */
    public final float[] ghost = new float[4], ghostO = new float[4]; public final dev.exoarmors.data.Paint[] ghostPaint = new dev.exoarmors.data.Paint[4];
    /** Pouso: ticks desde o impacto (-1 = nenhum) e forca de 0 a 1. */
    public int landAge = -1; public float landForce;
    private float pin = Float.NaN;
    /** Rumo do piloto automatico, enquanto a camera olha para outro lado; NaN fora dele. */
    public float steerYaw = Float.NaN, steerPitch; private float body = Float.NaN;
    /** O corpo segue o rumo, nao a camera. */
    void steer(LivingEntity e, float yaw, float pitch) { if (Float.isNaN(yaw)) { steerYaw = body = Float.NaN; return; } steerPitch = Float.isNaN(steerYaw) ? pitch : Mth.lerp(.2f, steerPitch, pitch); steerYaw = yaw; if (Float.isNaN(body)) body = e.yBodyRot; float was = body; body = Mth.rotLerp(.3f, body, yaw); e.yBodyRotO = was; e.yBodyRot = body; }
    public final float[] assemble = new float[4], assembleO = new float[4];
    public final List<double[]> hits = new ArrayList<>(); // x, y, z, idade
    private final SuitType[] last = new SuitType[4];
    private boolean first = true;

    public static SuitAnim of(Entity e) { return ALL.computeIfAbsent(e, k -> { SuitAnim a = new SuitAnim(); if (!(k.level() instanceof net.minecraft.client.multiplayer.ClientLevel)) { Arrays.fill(a.assemble, 1); Arrays.fill(a.assembleO, 1); } return a; }); } // no mundo de demonstracao do Ponder ninguem anima: a armadura ja aparece pronta

    void tick(LivingEntity e) {
        CaseFx.tick(e, this);
        SuitState s = e instanceof Player p ? Suit.state(p) : null;
        // na doca o corpo fica virado para a frente dela; o olhar (e a camera) continua livre
        Float face = s != null && s.has(SuitState.DOCKED) ? facing((Player) e, s) : null;
        if (face == null) pin = Float.NaN;
        else { float was = Float.isNaN(pin) ? e.yBodyRotO : pin; pin = Mth.rotLerp(.4f, was, face); e.yBodyRotO = e.yHeadRotO = was; e.yBodyRot = e.yHeadRot = pin; }
        if (landAge >= 0 && ++landAge > LAND) landAge = -1;
        boolean fly = s != null && s.has(SuitState.FLIGHT) && !e.onGround(), dock = s != null && s.has(SuitState.DOCKED), chg = s != null && s.has(SuitState.CHARGING);
        wingsO = wings; boostO = boost; fireO = fire; slamO = slam; kickRO = kickR; kickLO = kickL; dronesO = drones; shieldO = shield; chargeO = charge; shatterO = shatter; shatter = Math.max(0, shatter - .055f);
        now = e.tickCount; SpecialFx.tick(e, this); soar(e, fly); if (e instanceof Player q) FlightFx.tick(q, this, fly);
        wings = Mth.lerp(.22f, wings, fly ? 1 : 0);
        boost = Mth.lerp(.18f, boost, fly && s.has(SuitState.BOOST) ? 1 : 0);
        if (landAge >= 0) { boost *= .35f; wings = Math.max(wings, landing(0) * .9f); } // asas e placas seguem abertas no impacto
        fire = Mth.lerp(.35f, fire, chg || s != null && s.has(SuitState.FIRING) ? 1 : 0);
        slam = Math.max(0, slam - .09f); kickR *= .6f; kickL *= .6f; shake *= .86f;
        drones = Math.min(1, drones + .012f);
        shield = s != null && s.has(SuitState.SHIELD) ? Math.min(1, shield + .065f) : Math.max(0, shield - .1f);
        charge = chg ? Math.min(1, charge + 1f / SuitServer.beamTicks(Suit.core(e))) : 0;
        hits.removeIf(h -> ++h[3] > 18); fightO = fight; cloakO = cloak; domeO = dome; dome = s != null && s.has(SuitState.DOME) ? Math.min(1, dome + .06f) : Math.max(0, dome - .09f);
        fight = chg || s != null && s.has(SuitState.FIRING) || slam > 0 ? Math.min(1, fight + .2f) : Math.max(0, fight - .022f); cloak = Mth.lerp(.12f, cloak, s != null && s.has(SuitState.CLOAK) ? 1 : 0); if (cloak < .004f) cloak = 0;
        for (int i = 0; i < 4; i++) {
            SuitType t = Suit.at(e, Suit.SLOTS[i]);
            assembleO[i] = assemble[i];
            // na doca os bracos ja trouxeram a peca ate o corpo: so falta o aperto final
            ghostO[i] = ghost[i]; if (ghost[i] > 0) ghost[i] = Math.max(0, ghost[i] - .055f);
            if (t != last[i]) { if (last[i] == SuitType.MK4 && !first && ghostPaint[i] != null) ghost[i] = ghostO[i] = 1; last[i] = t; if (!first && t != null) assemble[i] = assembleO[i] = t == SuitType.MK4 ? 0 : dock ? s.has(SuitState.RACK) ? 1 : DOCK_FIT : 0; }
            assemble[i] = first ? 1 : Math.min(1, assemble[i] + (t == SuitType.MK4 ? .046f : .036f)); if (t == SuitType.MK4) { ghostPaint[i] = dev.exoarmors.data.Paint.of(e.getItemBySlot(Suit.SLOTS[i])); ghost[i] = 0; }
            if (dock && t != null && t != SuitType.MK4 && t != SuitType.MK25 && e.level().getBlockEntity(dev.exoarmors.compat.Ships.block(e)) instanceof dev.exoarmors.block.DockBlockEntity d && d.mode == dev.exoarmors.block.DockBlockEntity.UNDRESS) // afrouxa antes de os bracos levarem
                assemble[i] = Mth.lerp(Mth.clamp((e.level().getGameTime() - d.begun - d.times().release()[i] + 12) / 10f, 0, 1), 1, DOCK_FIT);
        }
        if (foldAge >= 0 && !foldOff) for (int i = 0; i < 4; i++) if (last[i] == SuitType.MK25) { assembleO[i] = CaseFx.slot(this, i, CaseFx.progress(this, 0)); assemble[i] = CaseFx.slot(this, i, CaseFx.progress(this, 1)); }
        if (last[1] == SuitType.MK25) foldPaint = dev.exoarmors.data.Paint.of(e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
        first = false;
    }
    /** Direcao da doca em que o jogador esta, ou null. */
    static Float facing(Player p, SuitState s) {
        if (s.has(SuitState.FOLDING)) { SuitAnim a = of(p); return a.foldAge < 0 ? null : a.foldYaw; }
        if (s.has(SuitState.RACK)) { if (ClientEvents.rackOf(p) instanceof dev.exoarmors.block.RackBlockEntity r) return dev.exoarmors.compat.Ships.yaw(p.level(), r.getBlockPos(), r.facing().toYRot()); for (var o : p.level().getEntitiesOfClass(dev.exoarmors.entity.OpenSuitEntity.class, p.getBoundingBox().inflate(1.5))) if (p.getUUID().equals(o.wearer())) return o.facing(); return null; }
        var q = dev.exoarmors.compat.Ships.block(p); var b = p.level().getBlockState(q); return b.getBlock() instanceof dev.exoarmors.block.DockBlock ? dev.exoarmors.compat.Ships.yaw(p.level(), q, b.getValue(dev.exoarmors.block.MachineBlock.FACING).toYRot()) : null;
    }
    static final int LAND = 44;
    /** O impacto prende a armadura no lugar por um instante. */
    boolean planted() { return landAge >= 0 && (landAge < 3 || landing(0) > .55f); }
    void land(float force) { landAge = 0; landForce = force; }
    private float hold() { return 9 + 11 * landForce; }
    /** Quanto o corpo esta agachado: cai em 2 ticks, segura o peso e levanta devagar. */
    public float landing(float pt) {
        if (landAge < 0) return 0;
        float t = landAge + pt, in = Mth.clamp(t / 2.2f, 0, 1), out = Mth.clamp((t - hold()) / (13 + 5 * landForce), 0, 1);
        return (1 - (1 - in) * (1 - in)) * (1 - out * out * (3 - 2 * out));
    }
    /** A cabeca comeca baixa e se ergue antes do corpo. */
    float bow(float pt) { return landAge < 0 ? 0 : 1 - Mth.clamp((landAge + pt - hold() * .55f) / 7, 0, 1); }
    void hit(Vec3 d) { hits.add(new double[]{d.x, d.y, d.z, 0}); }
    /** O corpo so desaparece depois que a peca fechou em volta dele. */
    public static boolean sealed(LivingEntity e, int slot) { SuitAnim a = of(e); return a.first || a.assemble[slot] >= SEALED; }
    /** Relogio das docas. O Ponder pausa o jogo, entao o mundo de demonstracao usa o relogio real. */
    static long now(net.minecraft.world.level.Level l) { return l instanceof net.minecraft.client.multiplayer.ClientLevel ? l.getGameTime() : net.minecraft.Util.getMillis() / 50; }
    static float part(net.minecraft.world.level.Level l, float pt) { return l instanceof net.minecraft.client.multiplayer.ClientLevel ? pt : net.minecraft.Util.getMillis() % 50 / 50f; }
    static float l(float pt, float o, float n) { return Mth.lerp(pt, o, n); }
}

package dev.exoarmors.data;

/** Estado visivel da armadura, sincronizado com quem esta por perto. */
public final class SuitState {
    public static final int FLIGHT = 1, BOOST = 2, FIRING = 4, NIGHT_VISION = 8, SHIELD = 16, MINING = 32, AREA = 64, CHARGING = 128, DOCKED = 256, RACK = 512, BROKEN = 1024, CLOAK = 2048, SHIFTING = 4096, DOME = 8192, THERMAL = 16384, FOLDING = 32768, RIDING = 1 << 22, LAMP = 1 << 23, SONAR = 1 << 24;
    /** Estados que nunca sobrevivem a relogar. */
    public static final int MOMENTARY = BOOST | FIRING | CHARGING | DOCKED | RACK | SHIFTING | FOLDING | RIDING;
    /** Ferramentas nano: 0 automatico, 1 desligado, 2 em diante uma so ferramenta. Precisao: 0 normal, 1 Fortuna, 2 Toque Suave. Vao nos bits altos, junto das bandeiras. */
    public int tool() { return flags >> 16 & 15; }
    public int precision() { return flags >> 20 & 3; }
    public void tool(int tool, int precision) { flags = flags & 0xFFFF | (tool & 15) << 16 | (precision & 3) << 20; }
    public int flags;
    // Somente servidor
    public transient int fireTicks, flightTicks, minedBlocks, pinged, charge, grace, dockTicks;
    /** Tick do servidor do ultimo tiro: a espera vale tambem para quem solta e aperta de novo. queued: um clique dado durante a espera, que sai assim que ela acabar. */
    public transient int shotAt = Integer.MIN_VALUE; public transient boolean queued;
    /** Descida: altura do ultimo tick, maior velocidade recente e quanto ja desceu. */
    public transient double lastY = Double.NaN, dive, drop, rush, lastX, lastZ; public transient int still, dash; public transient boolean aloft; public transient int off;
    /** Escudo: golpes recentes {tick, dano}, ultimo golpe contado e ticks ate ele voltar. */
    public final transient java.util.ArrayDeque<float[]> blows = new java.util.ArrayDeque<>(); public transient float blow; public transient int blowAt = -100, shieldDown;
    /** Maleta: tick da cena (-1 parada), modo, se esta guardando e onde o jogador estava. */
    public transient int foldAge = -1, fold; public transient boolean foldOff; public transient net.minecraft.world.phys.Vec3 foldAt = net.minecraft.world.phys.Vec3.ZERO;
    public transient boolean alternate, breaking, beaming;
    /** Toupeira: ticks ainda agarrada, calor acumulado na lava, o bloco que a broca esta furando e onde juntar o que cai. DeepSea: ticks acima do teto. */
    public transient int cling, heat, high, zip, air, airMax, airSent = -1; public transient boolean burnt; public transient double clungAt; public transient net.minecraft.core.BlockPos drillAt; public transient float drill; public transient net.minecraft.world.phys.Vec3 gather;
    /** MK4: ticks desde o ultimo uso da ferramenta, contagem do salto espacial e a quem ela ja respondeu. */
    public transient int toolIdle, shift, guard, fled, called;
    /** Ticks ate o som de chegada do salto, e quantos ja tocaram. */
    public transient int arrive, arrived;

    public SuitState() {}
    public SuitState(int flags) { this.flags = flags; }
    public boolean has(int f) { return (flags & f) != 0; }
    public boolean set(int f, boolean on) {
        int old = flags; flags = on ? flags | f : flags & ~f; return old != flags;
    }
}

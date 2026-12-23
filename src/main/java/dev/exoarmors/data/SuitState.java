package dev.exoarmors.data;

/** Estado visivel da armadura, sincronizado com quem esta por perto. */
public final class SuitState {
    public static final int FLIGHT = 1, BOOST = 2, FIRING = 4, NIGHT_VISION = 8, SHIELD = 16, MINING = 32, AREA = 64, CHARGING = 128, DOCKED = 256, RACK = 512, BROKEN = 1024;
    /** Estados que nunca sobrevivem a relogar. */
    public static final int MOMENTARY = BOOST | FIRING | CHARGING | DOCKED | RACK;
    public int flags;
    // Somente servidor
    public transient int fireTicks, flightTicks, minedBlocks, charge, grace, dockTicks;
    /** Descida: altura do ultimo tick, maior velocidade recente e quanto ja desceu. */
    public transient double lastY = Double.NaN, dive, drop, rush, lastX, lastZ; public transient int still, dash; public transient boolean aloft; public transient int off;
    /** Escudo: golpes recentes {tick, dano}, ultimo golpe contado e ticks ate ele voltar. */
    public final transient java.util.ArrayDeque<float[]> blows = new java.util.ArrayDeque<>(); public transient float blow; public transient int blowAt = -100, shieldDown;
    public transient boolean alternate, breaking, beaming;

    public SuitState() {}
    public SuitState(int flags) { this.flags = flags; }
    public boolean has(int f) { return (flags & f) != 0; }
    public boolean set(int f, boolean on) {
        int old = flags; flags = on ? flags | f : flags & ~f; return old != flags;
    }
}

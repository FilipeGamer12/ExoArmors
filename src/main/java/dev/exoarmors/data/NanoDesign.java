package dev.exoarmors.data;

import io.netty.buffer.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.*;
import net.minecraft.util.Mth;

/** Forma da MK4: uma lista de blocos presos as partes do corpo. A peca guarda so o codigo do desenho; o conteudo viaja uma vez e fica em cache. */
public record NanoDesign(List<Box> boxes) {
    public static final int LIMIT = 400;
    /** Partes do corpo. */
    public static final int HEAD = 0, CHEST = 1, WAIST = 2, R_ARM = 3, L_ARM = 4, R_THIGH = 5, L_THIGH = 6, R_BOOT = 7, L_BOOT = 8, REGIONS = 9;
    /** Conjuntos do modo simples. */
    public static final int HELMET = 0, TORSO = 1, BACK = 2, SHOULDERS = 3, ARMS = 4, BELT = 5, THIGHS = 6, BOOTS = 7, GROUPS = 8;
    public static final int PLAIN = 0, PANEL = 1, HEX = 2, VENTS = 3, FIBER = 4, LIGHT = 5, GLASS = 6, CIRCUIT = 7, MATERIALS = 8;
    /** Quando o bloco existe: sempre, voando ou atacando. */
    public static final int ALWAYS = 0, FLYING = 1, FIGHTING = 2, WHENS = 3;
    /** Cores da pintura: 1, 2, grafite e luz. Acima disso, 0x1000000 | rgb. */
    public static final int FIRST = 0, SECOND = 1, DARK = 2, GLOW = 3, OWN = 0x1000000;
    private static final int[] SLOT = {0, 1, 2, 1, 1, 2, 2, 3, 3};

    /** Medidas em unidades do modelo (16 = 1 bloco), a partir da junta da parte. Giro em graus, em volta do centro. */
    public record Box(int region, int group, int material, int when, int color, float x, float y, float z, float w, float h, float d, float rx, float ry, float rz) {
        public Box clean() {
            return new Box(Mth.clamp(region, 0, REGIONS - 1), Mth.clamp(group, 0, GROUPS - 1), Mth.clamp(material, 0, MATERIALS - 1), Mth.clamp(when, 0, WHENS - 1), color >= OWN ? color & 0xFFFFFF | OWN : Mth.clamp(color, 0, 3),
                    r(x, -32, 32), r(y, -32, 32), r(z, -32, 32), r(w, .1f, 24), r(h, .1f, 24), r(d, .1f, 24), turn(rx), turn(ry), turn(rz));
        }
        private static float r(float v, float a, float b) { return Math.round(Mth.clamp(Float.isFinite(v) ? v : 0, a, b) * 100) / 100f; }
        private static float turn(float v) { return Math.round(Mth.wrapDegrees(Float.isFinite(v) ? v : 0) * 10) / 10f; }
        public Box at(float x, float y, float z) { return new Box(region, group, material, when, color, x, y, z, w, h, d, rx, ry, rz); }
        public Box size(float w, float h, float d) { return new Box(region, group, material, when, color, x, y, z, w, h, d, rx, ry, rz); }
        public Box turn(float a, float b, float c) { return new Box(region, group, material, when, color, x, y, z, w, h, d, a, b, c); }
        public Box look(int material, int when, int color) { return new Box(region, group, material, when, color, x, y, z, w, h, d, rx, ry, rz); }
        public int slot() { return SLOT[region]; }
        /** O par do outro lado do corpo. */
        public Box mirror() { return new Box(region == R_ARM || region == R_THIGH || region == R_BOOT ? region + 1 : region == L_ARM || region == L_THIGH || region == L_BOOT ? region - 1 : region, group, material, when, color, -x - w, y, z, w, h, d, rx, -ry, -rz); }
        public boolean twin(Box o) { Box m = mirror(); return m.region == o.region && m.material == o.material && Math.abs(m.x - o.x) < .02 && Math.abs(m.y - o.y) < .02 && Math.abs(m.z - o.z) < .02 && Math.abs(m.w - o.w) < .02 && Math.abs(m.h - o.h) < .02 && Math.abs(m.d - o.d) < .02; }
    }

    public NanoDesign { boxes = boxes.stream().limit(LIMIT).map(Box::clean).toList(); }

    // ------------------------------------------------------------------ bytes, codigo de partilha e identidade
    private static final int VERSION = 1;
    public byte[] bytes() {
        ByteBuf b = Unpooled.buffer(boxes.size() * 24 + 4); b.writeByte(VERSION); VarInt.write(b, boxes.size());
        for (Box q : boxes) {
            b.writeByte(q.region << 4 | q.group); b.writeByte(q.material << 4 | q.when); b.writeInt(q.color);
            for (float v : new float[]{q.x, q.y, q.z, q.w, q.h, q.d}) b.writeShort(Math.round(v * 100)); for (float v : new float[]{q.rx, q.ry, q.rz}) b.writeShort(Math.round(v * 10));
        }
        byte[] o = new byte[b.readableBytes()]; b.readBytes(o); return o;
    }
    /** Nulo se os bytes nao forem um desenho. */
    public static NanoDesign read(byte[] o) {
        try {
            ByteBuf b = Unpooled.wrappedBuffer(o); if (b.readByte() != VERSION) return null; int n = VarInt.read(b); if (n < 0 || n > LIMIT) return null; List<Box> l = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int a = b.readUnsignedByte(), m = b.readUnsignedByte(), c = b.readInt(); float[] v = new float[9]; for (int k = 0; k < 9; k++) v[k] = b.readShort() / (k < 6 ? 100f : 10f);
                l.add(new Box(a >> 4, a & 15, m >> 4, m & 15, c, v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8]));
            }
            return new NanoDesign(l);
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) { return null; }
    }
    public String id() { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes()), 0, 10); } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); } }
    private static final String MARK = "EXO4:";
    /** Texto para copiar e colar, com as cores junto. */
    public String share(Paint p) {
        byte[] b = bytes(); ByteBuf a = Unpooled.buffer(); a.writeInt(p.primary()); a.writeInt(p.secondary()); a.writeInt(p.light()); a.writeBytes(b); byte[] raw = new byte[a.readableBytes()]; a.readBytes(raw);
        Deflater z = new Deflater(9); z.setInput(raw); z.finish(); byte[] o = new byte[raw.length + 64]; int n = 0; while (!z.finished()) { if (n == o.length) o = Arrays.copyOf(o, n * 2); n += z.deflate(o, n, o.length - n); } z.end();
        return MARK + Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(o, n));
    }
    public record Shared(NanoDesign design, Paint paint) {}
    public static Shared parse(String s) {
        s = s == null ? "" : s.strip(); if (!s.startsWith(MARK) || s.length() > 40_000) return null;
        try {
            Inflater z = new Inflater(); z.setInput(Base64.getUrlDecoder().decode(s.substring(MARK.length()).getBytes(StandardCharsets.US_ASCII))); byte[] o = new byte[12 + LIMIT * 24 + 16]; int n = 0, k; while (n < o.length && (k = z.inflate(o, n, o.length - n)) > 0) n += k; z.end();
            if (n < 14) return null; ByteBuf b = Unpooled.wrappedBuffer(o, 0, 12); NanoDesign d = read(Arrays.copyOfRange(o, 12, n)); return d == null ? null : new Shared(d, new Paint(b.readInt(), b.readInt(), b.readInt()).clean());
        } catch (IllegalArgumentException | DataFormatException e) { return null; }
    }
    public static final StreamCodec<ByteBuf, NanoDesign> STREAM = ByteBufCodecs.byteArray(LIMIT * 24 + 16).map(b -> { NanoDesign d = read(b); return d == null ? new NanoDesign(List.of()) : d; }, NanoDesign::bytes);
}

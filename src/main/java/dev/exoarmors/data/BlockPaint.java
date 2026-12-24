package dev.exoarmors.data;

import java.util.*;

/** Cores proprias de blocos da MK2 e da MK3, por cima da pintura comum. Um texto so de letras e numeros: 2 para o bloco (base 36) e 6 para a cor. */
public final class BlockPaint {
    public static final int LIMIT = 1296, CHARS = LIMIT * 8; private static final String MARK = "EXOC:";
    private static final Map<String, int[]> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, int[]> e) { return size() > 128; } });
    private static final int[] NONE = {};
    public static boolean valid(String s) { return s.length() <= CHARS && s.length() % 8 == 0 && s.matches("([0-9a-z]{2}[0-9a-f]{6})*"); }
    /** Cor de cada bloco pelo numero dele; -1 onde vale a pintura comum. */
    public static int[] of(String s) {
        if (s.isEmpty()) return NONE; int[] c = CACHE.get(s); if (c != null) return c; if (!valid(s)) c = NONE; else { int top = 0; for (int i = 0; i < s.length(); i += 8) top = Math.max(top, Integer.parseInt(s.substring(i, i + 2), 36)); c = new int[top + 1]; Arrays.fill(c, -1); for (int i = 0; i < s.length(); i += 8) c[Integer.parseInt(s.substring(i, i + 2), 36)] = Integer.parseInt(s.substring(i + 2, i + 8), 16); } CACHE.put(s, c); return c;
    }
    public static String text(Map<Integer, Integer> m) { StringBuilder b = new StringBuilder(); new TreeMap<>(m).forEach((k, v) -> { if (k >= 0 && k < LIMIT) { String n = Integer.toString(k, 36); b.append(n.length() < 2 ? "0" + n : n).append(String.format("%06x", v & 0xFFFFFF)); } }); return b.toString(); }
    public static Map<Integer, Integer> map(String s) { Map<Integer, Integer> m = new HashMap<>(); int[] c = of(s); for (int i = 0; i < c.length; i++) if (c[i] >= 0) m.put(i, c[i]); return m; }
    // ---- texto para copiar e colar, com as cores comuns junto
    public static String share(String suit, Paint p, String s) { return MARK + suit + ":" + String.format("%06x%06x%06x", p.primary() & 0xFFFFFF, p.secondary() & 0xFFFFFF, p.light() & 0xFFFFFF) + s; }
    /** Nulo se nao e um codigo desta armadura. */
    public static Paint parse(String suit, String in) {
        String s = in == null ? "" : in.strip(), head = MARK + suit + ":"; if (!s.startsWith(head)) return null; s = s.substring(head.length()); if (s.length() < 18 || !s.substring(0, 18).matches("[0-9a-f]{18}") || !valid(s.substring(18))) return null;
        return new Paint(Integer.parseInt(s.substring(0, 6), 16), Integer.parseInt(s.substring(6, 12), 16), Integer.parseInt(s.substring(12, 18), 16), s.substring(18));
    }
    private BlockPaint() {}
}

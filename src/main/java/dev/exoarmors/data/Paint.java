package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;

/** Pintura de uma peca: duas cores de blindagem e a cor das luzes. A MK1 nao aceita pintura. design: codigo da forma da MK4, ou as cores proprias dos blocos na MK2 e na MK3 (BlockPaint); vazio na de fabrica; vem do item, nao e salvo aqui. */
public record Paint(int primary, int secondary, int light, String design) {
    public Paint(int primary, int secondary, int light) { this(primary, secondary, light, ""); }
    public Paint as(String design) { return new Paint(primary, secondary, light, design); }
    public static final Codec<Paint> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("primary").forGetter(Paint::primary), Codec.INT.fieldOf("secondary").forGetter(Paint::secondary), Codec.INT.fieldOf("light").forGetter(Paint::light)).apply(i, Paint::new));
    public static final StreamCodec<ByteBuf, Paint> STREAM = StreamCodec.composite(ByteBufCodecs.INT, Paint::primary, ByteBufCodecs.INT, Paint::secondary, ByteBufCodecs.INT, Paint::light, Paint::new);

    public static Paint standard(SuitType t) { return t.paint == null ? new Paint(0xFFFFFF, 0xFFFFFF, t.color) : t.paint; }
    public static Paint of(ItemStack s) {
        SuitType t = Suit.type(s);
        Paint d = standard(t == null ? SuitType.MK2 : t);
        if (t == null || t.paint == null) return d;
        Paint p = s.getOrDefault(Reg.PAINT.get(), d); return p.as(s.getOrDefault(t == SuitType.MK4 ? Reg.DESIGN.get() : Reg.SKIN.get(), ""));
    }
    /** Cor das luzes do nucleo vestido: usada em disparos, escudo, rastros e HUD. */
    public static int light(LivingEntity e) {
        ItemStack s = e.getItemBySlot(EquipmentSlot.CHEST);
        return of(Suit.type(s) != null ? s : e.getItemBySlot(EquipmentSlot.HEAD)).light();
    }
    /** Vermelho, amarelo e azul, nesta ordem, com folga para tons parecidos (vinho, dourado, ciano). */
    public boolean hero() { return near(primary, 345, 14, .5f, .25f) && near(secondary, 34, 66, .4f, .45f) && near(light, 172, 250, .25f, .45f); }
    private static boolean near(int c, float from, float to, float sat, float val) {
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f, hi = Math.max(r, Math.max(g, b)), d = hi - Math.min(r, Math.min(g, b));
        float a = d == 0 ? 0 : 60 * (hi == r ? (g - b) / d : hi == g ? 2 + (b - r) / d : 4 + (r - g) / d); if (a < 0) a += 360;
        return hi > 0 && d / hi >= sat && hi >= val && (from > to ? a >= from || a <= to : a >= from && a <= to);
    }
    public Paint clean() { return new Paint(primary & 0xFFFFFF, secondary & 0xFFFFFF, light & 0xFFFFFF); }
}

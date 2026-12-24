package dev.exoarmors.compat;

import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;

/** Verdadeira so quando o exocabo do Ender IO foi registrado de fato: se uma versao futura dele mudar, os dados do conduto ficam de fora em vez de impedir o mundo de abrir. */
public record ConduitCondition() implements ICondition {
    public static final MapCodec<ConduitCondition> CODEC = MapCodec.unit(new ConduitCondition());
    @Override public boolean test(IContext c) { return Compat.conduits; }
    @Override public MapCodec<? extends ICondition> codec() { return CODEC; }
}

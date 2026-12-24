package dev.exoarmors.data;

import dev.exoarmors.Reg;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** O que o Jervis sabe fazer. Cada funcao e comprada no servidor e fica gravada nele. */
public enum JervisFn {
    CORE(0, 0, 0, 40, 100_000, () -> List.of(it(Reg.AI_CHIP, 1), it(Reg.SWARM_CIRCUIT, 2))),
    ORE(1, -2, 1, 30, 60_000, () -> List.of(it(Reg.ION_CIRCUIT, 2), new ItemStack(Items.SPYGLASS), new ItemStack(Items.RAW_IRON, 8))),
    ENCHANT(2, -2, 2, 50, 80_000, () -> List.of(it(Reg.SWARM_CIRCUIT, 1), new ItemStack(Items.LAPIS_LAZULI, 16))),
    SENSORS(3, -2, 6, 90, 160_000, () -> List.of(it(Reg.AI_CHIP, 1), new ItemStack(Items.ECHO_SHARD, 2))),
    NAV(1, -1, 1, 30, 60_000, () -> List.of(it(Reg.ION_CIRCUIT, 2), new ItemStack(Items.COMPASS))),
    PILOT(2, -1, 16, 60, 120_000, () -> List.of(it(Reg.AI_CHIP, 1), it(Reg.THRUSTER, 1))),
    BUTLER(1, 0, 1, 40, 60_000, () -> List.of(it(Reg.SERVO, 4), new ItemStack(Items.CHEST, 2))),
    THREATS(1, 1, 1, 30, 60_000, () -> List.of(it(Reg.ION_CIRCUIT, 2), new ItemStack(Items.NOTE_BLOCK))),
    EMERGENCY(2, 1, 128, 60, 100_000, () -> List.of(it(Reg.ION_CELL, 4), new ItemStack(Items.TOTEM_OF_UNDYING))),
    GUARD(3, 1, 256, 90, 160_000, () -> List.of(it(Reg.SWARM_CORE, 1), it(Reg.AI_CHIP, 1)));

    private static ItemStack it(Supplier<? extends Item> i, int n) { return new ItemStack(i.get(), n); }
    /** x e y: lugar na arvore da tela. need: as funcoes que precisam vir antes. */
    public final int x, y, need, data, energy; private final Supplier<List<ItemStack>> items;
    JervisFn(int x, int y, int need, int data, int energy, Supplier<List<ItemStack>> items) { this.x = x; this.y = y; this.need = need; this.data = data; this.energy = energy; this.items = items; }
    public int bit() { return 1 << ordinal(); }
    public boolean in(int mask) { return (mask & bit()) != 0; }
    public boolean open(int mask) { return (mask & need) == need; }
    public List<ItemStack> items() { return items.get(); }
    public Component title() { return Component.translatable("jervis.exoarmors.fn." + name().toLowerCase(java.util.Locale.ROOT)); }
    public Component info(Object... a) { return Component.translatable("jervis.exoarmors.fn." + name().toLowerCase(java.util.Locale.ROOT) + ".info", a); }
    public static final int ALL = (1 << values().length) - 1;
    /** Na beta 1 e na 2 o alcance era comprado na arvore; essas compras viram Range Boosters. */
    public static int boosters(int old) { return (old & 2048) != 0 ? 3 : (old & 1024) != 0 ? 1 : 0; }
}

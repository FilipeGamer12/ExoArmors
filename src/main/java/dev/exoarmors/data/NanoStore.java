package dev.exoarmors.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.exoarmors.*;
import java.util.*;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.item.*;

/** O que ha dentro de um Nucleo Nano, ou da maleta da MK2.5: as quatro pecas e a armadura comum que ela substituiu. Imutavel. */
public final class NanoStore {
    public static final Codec<NanoStore> CODEC = RecordCodecBuilder.create(i -> i.group(ItemStack.OPTIONAL_CODEC.listOf().fieldOf("pieces").forGetter(s -> s.pieces), ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("stash", List.of()).forGetter(s -> s.stash)).apply(i, NanoStore::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, NanoStore> STREAM = StreamCodec.composite(ItemStack.OPTIONAL_LIST_STREAM_CODEC, s -> s.pieces, ItemStack.OPTIONAL_LIST_STREAM_CODEC, s -> s.stash, NanoStore::new);
    private static final ArmorItem.Type[] TYPES = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
    private final List<ItemStack> pieces, stash;
    public NanoStore(List<ItemStack> p, List<ItemStack> s) { pieces = four(p); stash = four(s); }
    private static List<ItemStack> four(List<ItemStack> l) { List<ItemStack> o = NonNullList.withSize(4, ItemStack.EMPTY); for (int i = 0; i < Math.min(4, l.size()); i++) o.set(i, l.get(i)); return o; }
    /** Um nucleo recem-montado ja vem com a armadura inteira, sem carga. */
    public static NanoStore of(ItemStack core) { NanoStore s = core.get(Reg.NANO_STORE.get()); return s != null ? s : new NanoStore(Arrays.stream(TYPES).map(t -> new ItemStack(Reg.SUITS.get(core.is(Reg.SUITCASE.get()) ? SuitType.MK25 : SuitType.MK4).get(t).get())).toList(), List.of()); }
    public ItemStack piece(int i) { return pieces.get(i).copy(); }
    public ItemStack stash(int i) { return stash.get(i).copy(); }
    /** So para olhar, sem copiar. */
    public ItemStack peek(int i) { return pieces.get(i); }
    public int count() { return (int) pieces.stream().filter(s -> !s.isEmpty()).count(); }
    public NanoStore with(int i, ItemStack piece, ItemStack old) { List<ItemStack> p = new ArrayList<>(pieces), s = new ArrayList<>(stash); p.set(i, piece.copy()); s.set(i, old.copy()); return new NanoStore(p, s); }
    public void put(ItemStack core) { core.set(Reg.NANO_STORE.get(), this); }
    @Override public boolean equals(Object o) { return o instanceof NanoStore n && ItemStack.listMatches(pieces, n.pieces) && ItemStack.listMatches(stash, n.stash); }
    @Override public int hashCode() { return ItemStack.hashStackList(pieces) * 31 + ItemStack.hashStackList(stash); }
}

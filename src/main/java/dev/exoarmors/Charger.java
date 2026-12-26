package dev.exoarmors;

import dev.exoarmors.block.CableBlock;
import dev.exoarmors.compat.CuriosBridge;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Carregador sem Fio: a armadura alimenta os itens que o jogador leva e, no nivel maximo, os blocos em volta. */
public final class Charger {
    /** O que carregar, guardado nas calcas junto da reserva (bits 8 a 15, em %) e do alcance (16 a 19). */
    public static final int ITEMS = 1, BLOCKS = 2, DEFAULT = ITEMS | BLOCKS | 20 << 8 | 3 << 16;
    public static int of(Player p) { return p.getItemBySlot(EquipmentSlot.LEGS).getOrDefault(Reg.CHARGER.get(), DEFAULT); }
    public static int reserve(int v) { return Math.clamp(v >> 8 & 255, 0, 95); }
    public static int range(int v) { return Math.clamp(v >> 16 & 15, 1, ExoConfig.get(ExoConfig.CHARGER_RANGE)); }
    public static boolean blocks(Player p) { return Modules.active(p, SuitModule.WIRELESS) >= ExoConfig.get(ExoConfig.CHARGER_BLOCKS); }
    public static void set(ServerPlayer p, int v) { ItemStack l = p.getItemBySlot(EquipmentSlot.LEGS); if (Modules.of(l).levels().containsKey(SuitModule.WIRELESS)) l.set(Reg.CHARGER.get(), v & 3 | reserve(v) << 8 | range(v) << 16); }

    private static final Map<ServerPlayer, List<BlockPos>> NEAR = new WeakHashMap<>();
    static void tick(ServerPlayer p) {
        int n = Modules.active(p, SuitModule.WIRELESS); if (n == 0) return; int set = of(p);
        long spare = p.isCreative() ? Integer.MAX_VALUE : Suit.energy(p) - Suit.capacity(p) * reserve(set) / 100; int budget = (int) Math.min(spare, (long) SuitModule.WIRELESS.force(n)); if (budget <= 0) return; int[] left = {budget};
        if ((set & ITEMS) != 0) {
            var inv = p.getInventory(); for (int i = 0; i < inv.getContainerSize() && left[0] > 0; i++) if (i < 36 || i > 39) left[0] -= give(inv.getItem(i), left[0]); // menos a armadura vestida
            CuriosBridge.each(p, s -> true, (s, q) -> left[0] -= give(s, left[0]));
        }
        if ((set & BLOCKS) != 0 && blocks(p) && left[0] > 0) {
            ServerLevel l = p.serverLevel(); if (p.tickCount % 20 == 0 || !NEAR.containsKey(p)) NEAR.put(p, look(p, l, range(set)));
            for (BlockPos q : NEAR.get(p)) { IEnergyStorage e = port(l, q); if (e == null || left[0] <= 0) continue; int k = e.receiveEnergy(left[0], false); left[0] -= k; if (k > 0 && p.tickCount % 20 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, q.getX() + .5, q.getY() + 1.05, q.getZ() + .5, 3, .25, .05, .25, .02); }
        }
        if (budget > left[0]) Suit.drain(p, budget - left[0]);
    }
    private static int give(ItemStack s, int max) { if (max <= 0 || s.isEmpty() || s.getCount() > 1) return 0; IEnergyStorage e = s.getCapability(Capabilities.EnergyStorage.ITEM); return e == null || !e.canReceive() ? 0 : e.receiveEnergy(max, false); }
    private static List<BlockPos> look(ServerPlayer p, ServerLevel l, int r) {
        List<BlockPos> o = new ArrayList<>(); BlockPos at = p.blockPosition(), ship = dev.exoarmors.compat.Ships.block(p); for (BlockPos c : at.equals(ship) ? List.of(at) : List.of(at, ship))
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) { var s = l.getBlockState(q); if (s.hasBlockEntity() && !(s.getBlock() instanceof CableBlock) && l.mayInteract(p, q) && port(l, q) != null) o.add(q.immutable()); } return o;
    }
    /** O lado do bloco que aceita energia agora, ou nulo. */
    private static IEnergyStorage port(ServerLevel l, BlockPos q) { for (int i = -1; i < 6; i++) { IEnergyStorage e = l.getCapability(Capabilities.EnergyStorage.BLOCK, q, i < 0 ? null : Direction.values()[i]); if (e != null && e.canReceive() && e.receiveEnergy(1, true) > 0) return e; } return null; }
    private Charger() {}
}

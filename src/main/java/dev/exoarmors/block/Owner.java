package dev.exoarmors.block;

import dev.exoarmors.compat.FtbTeams;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Dono, modo privado e pessoas de confianca, iguais nas duas docas. Sem dono (docas antigas), o primeiro a privar vira dono. */
public final class Owner {
    public static final int LIMIT = 32;
    /** Acesso pelo FTB Teams: ninguem, membros do time, membros e aliados. */
    public static final int NONE = 0, MEMBERS = 1, ALLIES = 2;
    public UUID id; public String name = ""; public boolean locked; public int team;
    /** Lista manual do dono. */
    public final Map<UUID, String> trusted = new LinkedHashMap<>();
    /** Quem o time libera agora; so para o cliente saber, o servidor sempre pergunta ao FTB Teams. */
    private Set<UUID> mates = Set.of();

    public void set(Player p) { id = p.getUUID(); name = p.getGameProfile().getName(); }
    public void copy(Owner o) { id = o.id; name = o.name; locked = o.locked; team = o.team; trusted.clear(); trusted.putAll(o.trusted); mates = o.mates; }
    public boolean mine(Player p) { return id == null || id.equals(p.getUUID()); }
    /** Operadores no criativo passam, para administrar o servidor. */
    private static boolean admin(Player p) { return p.isCreative() && p.hasPermissions(2); }
    /** Pode usar: vestir, guardar, pintar, chamar. */
    public boolean allows(Player p) { return !locked || mine(p) || trusted.containsKey(p.getUUID()) || mate(p) || admin(p); }
    private boolean mate(Player p) { return team != NONE && id != null && (p instanceof ServerPlayer ? FtbTeams.LOADED && FtbTeams.allows(id, p.getUUID(), team == ALLIES) : mates.contains(p.getUUID())); }
    /** Para quem o Jervis deste servidor trabalha; ser operador nao conta. */
    boolean serves(ServerPlayer p) { return !locked || id != null && id.equals(p.getUUID()) || trusted.containsKey(p.getUUID()) || mate(p); }
    /** O mesmo que allows, para um jogador que pode estar fora do jogo. */
    boolean admits(UUID who) { return !locked || who != null && (who.equals(id) || trusted.containsKey(who) || team != NONE && id != null && FtbTeams.LOADED && FtbTeams.allows(id, who, team == ALLIES)); }
    /** Pode quebrar, converter e mudar quem entra: so o dono. Confiar em alguem nao da a doca a essa pessoa. */
    public boolean rules(Player p) { return !locked || mine(p) || admin(p); }
    public boolean check(ServerPlayer p) {
        if (allows(p)) return true;
        p.displayClientMessage(Component.translatable("message.exoarmors.fail.private", name).withColor(0xFF6B5A), true); return false;
    }
    /** So o dono mexe no acesso, mesmo com a doca publica. */
    public boolean manage(ServerPlayer p) {
        if (!mine(p) && !admin(p)) { p.displayClientMessage(Component.translatable("message.exoarmors.fail.not_owner", name).withColor(0xFF6B5A), true); return false; }
        if (id == null) set(p);
        return true;
    }
    public boolean toggle(ServerPlayer p) {
        if (!manage(p)) return false;
        locked = !locked;
        p.displayClientMessage(Component.translatable("message.exoarmors.private." + (locked ? "on" : "off")).withColor(0x46D6C4), true);
        return true;
    }
    /** Atualiza a lista do time que o cliente enxerga; verdadeiro se mudou. */
    public boolean refresh() {
        Set<UUID> now = locked && team != NONE && id != null && FtbTeams.LOADED ? FtbTeams.mates(id, team == ALLIES) : Set.of();
        if (now.equals(mates)) return false;
        mates = now; return true;
    }
    void save(CompoundTag t) {
        if (id == null) return;
        t.putUUID("owner", id); t.putString("ownerName", name); t.putBoolean("locked", locked); t.putInt("team", team);
        ListTag l = new ListTag(); trusted.forEach((u, n) -> { CompoundTag c = new CompoundTag(); c.putUUID("id", u); c.putString("name", n); l.add(c); }); t.put("trusted", l);
        ListTag m = new ListTag(); for (UUID u : mates) m.add(NbtUtils.createUUID(u)); t.put("mates", m);
    }
    void load(CompoundTag t) {
        id = t.hasUUID("owner") ? t.getUUID("owner") : null; name = t.getString("ownerName"); locked = t.getBoolean("locked"); team = Math.clamp(t.getInt("team"), 0, 2);
        trusted.clear(); for (Tag q : t.getList("trusted", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) q; trusted.put(c.getUUID("id"), c.getString("name")); }
        Set<UUID> m = new HashSet<>(); for (Tag q : t.getList("mates", Tag.TAG_INT_ARRAY)) m.add(NbtUtils.loadUUID(q)); mates = m;
    }
}

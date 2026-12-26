package dev.exoarmors;

/** Valores de fabrica de uma armadura; na primeira execucao viram o arquivo de configuracao. Listas de 4: capacete, peitoral, calcas, botas. */
public final class SuitStats implements Cloneable {
    /** Energia (FE) por peca, FE/t de recarga e FE por ponto de dano absorvido. */
    public int capacity = 100_000, chargeRate = 500, energyPerDamage = 150;
    /** Ataque principal (repete enquanto a tecla estiver apertada) e especial: dano, FE por uso e ticks de espera. */
    public double primaryDamage = 3, secondaryDamage = 12; public int primaryCost = 60, primaryCooldown = 4, secondaryCost = 2_000, secondaryCooldown = 80;
    /** Feixe carregado, para quem descende da MK2 ou da MK3. */
    public double beamDamage = 60; public int beamTicks = 40, beamCost = 12_000, beamCooldown = 120;
    /** Voo em FE/t, pairando e em impulso, e quantas vezes cada acao custa mais do que na MK1. */
    public int hoverCost = 60, boostCost = 180; public double energyUse = 1;
    /** Dano somado ao soco, reducao extra de dano (0-1), velocidade no chao (0,2 = 20% a mais) e de voo em blocos por tick (0 = nao voa). */
    public double punch = 6, reduction = .25, moveSpeed = -.08, flightSpeed;
    /** Forca do maior calibre que a blindagem para por completo (ver Ballistics): 600 = 9 mm, 1750 = 5,56, 4200 = .45-70, 9000 = .50 BMG. */
    public int bulletLimit = Ballistics.LIGHT;
    /** Segundos de ar debaixo d'agua; 0 nao veda. */ public int air;
    public double mineSpeed = 5; /** wood, stone, iron, diamond ou netherite. */ public String mineTier = "iron";
    /** Vem quando chamada, como a MK3. */ public boolean callable; /** Tipos de modulos por peca. */ public int moduleSlots = 3;
    public int[] armor = {3, 7, 5, 2}; public float toughness = 1, knockback = .15f; public int durability = 30;
    public SuitStats copy() { try { SuitStats s = (SuitStats) clone(); s.armor = armor.clone(); return s; } catch (CloneNotSupportedException e) { throw new AssertionError(e); } }
}

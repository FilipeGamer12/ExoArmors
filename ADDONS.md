# Addons for ExoArmors

*Prefere ler em português? Este texto também existe em [português](ADDONS.pt-BR.md).*

An addon is a regular NeoForge 1.21.1 mod that depends on ExoArmors. It can add:

- full **suits** (4 pieces, model, flight, HUD, abilities, paint, dock);
- **upgrades** (installable modules, with an attribute, a continuous effect or both);
- **items** (parts and materials);
- **recipes** for the Exo Bench and **research** for the tree, using only JSON files.

The [addon-exemplo](addon-exemplo/) folder is a ready-made, tested addon. Copy it, change the names and run `gradlew build`. The ExoArmors jar goes in `libs/`.

## 1. Dependency

`neoforge.mods.toml`:

```toml
[[dependencies.myaddon]]
modId="exoarmors"
type="required"
versionRange="[1.0.0,2)"
ordering="AFTER"
side="BOTH"
```

## 2. Registration

Everything goes through `ExoAddon`, in the mod constructor. `register()` comes last.

```java
public MyAddon(IEventBus bus, ModContainer container) {
    ExoAddon exo = ExoAddon.create(container, bus);

    ALLOY = exo.item("alloy");

    FALCON = exo.suit("falcon", SuitType.MK2, s -> s
        .color(0xFFB338)                                       // interface color
        .paint(new Paint(0x3A4048, 0xD9772B, 0xFFC94A))        // plating, details, lights
        .repair(() -> ALLOY.get())
        .stats(v -> { v.flightSpeed = 1.75; v.capacity = 650_000; })
        .secondary((player, suit) -> { /* your special */ }));

    REACH = exo.module("reach", m -> m
        .slots(SuitModule.CHESTPLATE).tier(1).max(3).power(1)
        .attribute(Attributes.BLOCK_INTERACTION_RANGE, AttributeModifier.Operation.ADD_VALUE));

    exo.register();
}
```

### Suit

The **base** (`MK1`, `MK2` or `MK3`) defines everything you do not change: attacks, HUD style, animations and numbers.

| Base | Attack | Special | HUD |
|---|---|---|---|
| MK1 | flamethrower | piston hammer | brass and steam |
| MK2 | ions | charged beam | digital visor |
| MK3 | homing plasma, beam | drones, shield | cyberpunk |

- `tier` goes from 1 to 4: which modules it accepts and which data it gathers (tiers 3 and 4 gather the MK3 data).
- `stats` holds all the numbers, in `SuitStats`. `hoverCost` and `boostCost` are the flight cost in FE/t, and `energyUse` multiplies the cost of every other action. `bulletLimit` is the largest caliber the plating stops (600 = 9 mm and .45 ACP, 1750 = 5.56, 4200 = .45-70, 9000 = .50 BMG); if you leave it alone, the base suit's value applies.
- `SuitModule.Builder.free()` creates a module that takes no slot in the piece.
- The numbers in `stats` become the defaults in `config/<addon>-exoarmors.toml`.
- `primary` and `secondary` replace the abilities. They run on the server, with power and cooldown already charged. The configured damage is in `suit.config().secondaryDamage`.
- `paint(null)`: the suit cannot be painted.
- The MK1 Dock only stores the MK1. Addon suits use the MK2 Dock.

Items created: `falcon_helmet`, `falcon_chestplate`, `falcon_leggings`, `falcon_boots`.

### Upgrade

- `slots`: a sum of `HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS`.
- `attribute`: adds power × level to the attribute while the module is on and the suit has power.
- `tick((player, module, level) -> ...)`: called every tick on the server. `module.pay(player)` charges the cost; `module.force(level)` returns power × level.
- In your own events, `Modules.active(player, MODULE)` returns the active level, or 0.

Item created: `module_reach`.

## 3. Resource files

In `assets/<addon>/`:

| File | What for |
|---|---|
| `exo_models/falcon.json` | 3D model; without it, the base suit's model is used |
| `textures/suit/falcon.png`, `_glow`, `_a`, `_b` | texture, lights and the two paintable layers (grayscale); anything missing comes from the base |
| `models/item/...`, `textures/item/...` | icons for the pieces, modules and items |
| `textures/gui/research/falcon_frame.png` | drawing on the bench screen, 48x48, white on transparent; optional |
| `textures/suit/falcon_c.png` | grayscale sheet of every block, for the color editor; optional |

The model is a list of parts with name, parent, pivot, rotation and cubes; see `falcon.json` in the example. The parts `head`, `body`, `right_arm`, `left_arm`, `right_leg`, `left_leg`, `chest`, `waist`, `right_thigh`, `left_thigh`, `right_boot` and `left_boot` are required. The base animations move parts by name (`right_wing`, `visor`...); any that do not exist are ignored. To add movement of your own, on the client: `ExoSuitModel.animator(FALCON, (model, anim, partialTick, age) -> model.p("fin").zRot += anim.wings)`.

### Text

| Key | Text |
|---|---|
| `suit.<addon>.falcon` | name on the HUD and docks |
| `item.<addon>.falcon_helmet` | name of the piece (and of the other three) |
| `tooltip.<addon>.falcon.helmet` | description of the piece |
| `ability.<addon>.secondary.falcon` and `.info` | name and explanation, if you replaced the ability |
| `item.<addon>.module_reach`, `module.<addon>.reach` | name and description of the module |
| `research.<addon>.falcon_frame` and `.desc` | research |

## 4. Recipes and research

Exo Bench, in `data/<addon>/recipe/assembly/falcon_helmet.json`:

```json
{
  "type": "exoarmors:assembly",
  "ingredients": [
    { "item": "myaddon:alloy", "count": 5 },
    { "tag": "c:ingots/iron", "count": 2 },
    { "choose": [
      { "mod": "create", "items": [ { "item": "create:andesite_alloy", "count": 2 } ] },
      { "items": [ { "tag": "c:ingots/copper", "count": 2 } ] }
    ] }
  ],
  "result": { "id": "myaddon:falcon_helmet", "count": 1 },
  "energy": 60000, "time": 300, "order": 501,
  "research": "myaddon:falcon_frame"
}
```

`choose` uses the first option whose mod is installed. `order` is the position in the bench list. At most 9 ingredients.

`station` is optional: 0 builds at the bench, 1 requires an Exo Factory, 2 requires an MK2 factory. Without it, pieces of tier 2 and 3 suits need a factory, and those of tier 4 need an MK2 factory.

Research, in `data/<addon>/exoarmors/research/falcon_frame.json`:

```json
{
  "icon": "myaddon:falcon_helmet", "x": 5, "y": -2,
  "parents": ["exoarmors:mk2_frame"],
  "cost": [ { "tier": 2, "amount": 80 } ],
  "items": [ { "item": "exoarmors:ion_circuit", "count": 2 } ],
  "energy": 60000
}
```

`"server": true` makes the research require a server connected to the bench. `x` and `y` are the position in the tree. The mod uses `x` from 0 to 14 and `y` from -1 to 2. `tier` is the kind of data: 0 Mechatronics (no suit), 1 Power Armors (MK1), 2 Automation (MK2), 3 Artificial Intelligence (MK3 onward). The suit's blueprint appears on the bench screen once the `<suit>_frame` research is done; to use another one, call `.research(...)`.

Recipes and research also work in regular datapacks, with no code.

## Good practice

- Use only `dev.exoarmors.api`, `SuitType`, `SuitStats`, `SuitModule`, `Suit`, `Modules`, `Paint`, `ExoConfig.Suit` and `ExoSuitModel.animator`. The rest may change between versions.
- If an addon is removed, its modules disappear from the suits, but the ExoArmors suits stay intact.

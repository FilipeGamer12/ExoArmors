# ExoArmors in modpacks

*Prefere ler em português? Este texto também existe em [português](MODPACKS.pt-BR.md).*

**You can add ExoArmors to any modpack, on any platform, public or private, without asking.** Two rules: keep the jar as published, and do not upload it as a separate download. Link to the mod's page instead.

The examples were tested in the game with KubeJS 2101.7.2 and FTB Quests 2101.1.42. They are also in [pack-exemplo](pack-exemplo/): copy the folders into your instance and keep only what you want. The config file there raises the difficulty and turns the MK4 off, just to show how.

## Where each suit fits

Raw cost of a full suit with no other mods installed. Docks, the Exo Factory and research are extra.

| Suit | Main materials | Power spent at the bench | Fits in |
|---|---|---|---|
| MK1 Deadbolt | 50 iron, 42 redstone, 18 copper | 39 kFE | the first days |
| MK1.5 Mole | 49 iron, 41 redstone, 20 copper | 45 kFE | right after the MK1; optional |
| MK2 Ranger | 88 quartz, 70 redstone, 54 amethyst, 48 iron, 34 gold, 6 diamonds, 4 breeze rods | 418 kFE | after the Nether and a trial chamber |
| MK2.5 Suitcase | 47 iron, 42 redstone, 30 quartz, 30 amethyst, 2 breeze rods | 212 kFE | next to the MK2 |
| MK2.6 DeepSea | 75 quartz, 57 redstone, 44 amethyst, 39 iron, 28 gold, 12 dried kelp blocks, 3 breeze rods, 1 nautilus shell | 359 kFE | next to the MK2; optional |
| MK3 Swarm | 178 amethyst, 100 quartz, 78 gold, 66 obsidian, 22 ender pearls, 16 netherite ingots, 4 echo shards | 1.8 MFE | after netherite and an ancient city |
| MK3.6 Worker | 164 amethyst, 92 quartz, 74 gold, 56 obsidian, 20 ender pearls, 16 honeycombs, 14 netherite ingots, 4 honeycomb blocks | 1.7 MFE | next to the MK3; optional |
| MK4 Ultimate | 608 amethyst, 492 quartz, 328 gold, 96 ender pearls, 52 netherite ingots, 32 echo shards, 6 nether stars | 6.4 MFE | the end game |

Recipes swap part of this for parts of the mods you have: Mekanism, Create, Oritech, Immersive Engineering, Applied Energistics 2, Just Dire Things, Refined Storage and Powah. No setup is needed.

## Config

Gameplay options are in `config/exoarmors-server.toml` and reach the players on their own. The HUD and the effects are in `config/exoarmors-client.toml`. Both can also be edited in the game, under Mods > ExoArmors > Config, and every option has an explanation there and in the file.

Your pack only needs to ship what it changes. The game fills in the rest:

```toml
[balance]
	preset = "HARD"

[mk4]
	suitEnabled = false

[abilities]
	mk3NeedsSurface = false

[modules.godus]
	moduleEnabled = false
```

| I want to | Option |
|---|---|
| make the whole mod easier or harder | `preset` in `[balance]`: `EASY`, `NORMAL` or `HARD` |
| remove a suit | `suitEnabled = false` in `[mk1]`, `[mk15]`, `[mk2]`, `[mk26]`, `[mk25]`, `[mk3]`, `[mk36]` or `[mk4]`. It leaves the research tree, the bench and JEI, and later research stays reachable |
| remove a module | `moduleEnabled = false` in `[modules.<name>]` |
| use a world with no surface, such as a stone world | `mk3NeedsSurface = false`, or the MK3 will not come when called |
| slow down or speed up research | `dataMultiplier`; `requireResearch = false` unlocks everything from the start |
| change what the first research asks for | `collectorRequired = false` gives Mechatronics data with no Data Collector and no metal armor; `collectorBonus` is the extra data suits earn with it |
| fix what counts as metal armor | item tags `exoarmors:metal_armor` and `exoarmors:not_metal_armor`. Armor repaired with ingots already counts |
| have fewer machines | `suitsNeedStation = false` (no Exo Factory), `jervisNeedsServer = false` and `mk4NeedsServer = false` (no Jervis Server) |
| keep the terrain safe | `beamBreaksBlocks = false`, `mk1FlamesIgnite = false`. `meltdown` is already off |
| tune the specialist suits | the `[specialists]` section: vein size, ziplines, lava seconds, flight ceiling, sonar, harpoon, and blocks per job of the bees |
| forbid travel between dimensions | `crossDimensionCall = false`, `shiftCrossDimension = false` |
| cover your own dimensions with the Range Boosters | `rangeBooster1Dimensions` and `rangeBooster2Dimensions`; the third booster covers them all |
| balance guns from other TaCZ packs | `caliberForce` |

`EASY` halves energy costs, adds 25% to weapon damage and doubles research data. `HARD` doubles energy costs, takes 30% off weapon damage and 20% off damage reduction, and halves the shield limit and the research data. Both apply on top of the other values.

## Recipes with KubeJS

The bench recipe type is `exoarmors:assembly`, and KubeJS knows it. In `kubejs/server_scripts/exoarmors.js`:

```js
ServerEvents.recipes(event => {
  // Lock a suit behind your end game: the MK4 comes from the Nano Core, so changing the core is enough.
  // In a pack with AllTheModium, swap the heavy core for 'allthemodium:unobtainium_ingot'.
  event.remove({ id: 'exoarmors:assembly/nano_core' })
  event.recipes.exoarmors.assembly('exoarmors:nano_core', [
    '4x exoarmors:nano_brain', '4x exoarmors:swarm_core', '32x exoarmors:hexalloy_scale',
    '4x exoarmors:ion_thruster', '16x exoarmors:ion_cell', '8x #c:ingots/netherite',
    '2x minecraft:nether_star', '4x minecraft:heavy_core'
  ]).research('exoarmors:mk4_frame').energy(1000000).time(900).order(36).station(2).id('exoarmors:assembly/nano_core')

  // Take a recipe away.
  event.remove({ id: 'exoarmors:assembly/module_space_shift' })

  // Swap one ingredient in every bench recipe.
  event.replaceInput({ type: 'exoarmors:assembly' }, 'minecraft:echo_shard', 'minecraft:amethyst_shard')
})
```

- Up to 9 ingredients per recipe.
- `research`: what unlocks it. Leave it out and the recipe is always available.
- `time` is in ticks, and `order` is the position in the bench list.
- `station`: 0 builds at the bench, 1 needs an Exo Factory, 2 needs an MK2 factory. Without it, MK2 and MK3 pieces need a factory and MK4 pieces need an MK2 factory.
- Recipe ids follow the item: `exoarmors:assembly/mk2_chestplate`, `exoarmors:assembly/module_battery`, `exoarmors:assembly/suitcase`.
- The bench, the MK1 Dock, the cable, the wrench and the generator are normal crafting recipes: `exoarmors:exo_bench`, `exoarmors:suit_rack` and so on.
- If your pack adds a normal crafting recipe for an item the bench builds, it also shows up in the bench as an alternative, with no research and no energy cost.

Without KubeJS, the same recipes work in a datapack, in `data/exoarmors/recipe/assembly/<name>.json`. The format is in [ADDONS.md](ADDONS.md#4-recipes-and-research).

## Research

Each research is a file. To change one, put yours in `kubejs/data/exoarmors/exoarmors/research/<name>.json` or, in a datapack, in `data/exoarmors/exoarmors/research/<name>.json`. This one makes the MK4 ask for the dragon egg and more data:

```json
{
  "icon": "exoarmors:nano_core", "x": 11, "y": 0,
  "parents": ["exoarmors:nano_theory"],
  "cost": [ { "tier": 3, "amount": 600 } ],
  "items": [
    { "item": "exoarmors:nano_brain", "count": 1 },
    { "item": "minecraft:nether_star", "count": 1 },
    { "item": "minecraft:dragon_egg", "count": 1 }
  ],
  "energy": 500000,
  "server": true
}
```

The file replaces the whole research, so start from [the original](src/main/resources/data/exoarmors/exoarmors/research/) and keep its `features` list: it is what unlocks flight, the scanner and other abilities. To lock a suit behind a quest, ask for an item that only the quest gives.

## Quests

Every milestone is an advancement, so any quest mod can follow it. In FTB Quests, use the Advancement task: name and icon come from the advancement.

[pack-exemplo](pack-exemplo/config/ftbquests/quests/chapters/exoarmors.snbt) has a chapter with all of them, already connected. Copy it to `config/ftbquests/quests/chapters/`. To name the chapter, add this line to your `config/ftbquests/quests/lang/en_us.snbt`:

```
chapter.0E0A45E11CC9E4F3.title: "ExoArmors"
```

If you turned a suit off, delete its quests from the chapter.

In KubeJS, the same advancements trigger events:

```js
PlayerEvents.advancement('exoarmors:mk1', event => {
  event.player.give('8x minecraft:cooked_beef')
})
```

<!-- conquistas -->
| Advancement | Name | How to earn it |
|---|---|---|
| `exoarmors:root` | ExoArmors | Craft an Exo Bench |
| `exoarmors:collector` | Taking notes | Craft a Data Collector |
| `exoarmors:generator` | First spark | Get a Steam Generator |
| `exoarmors:mk1` | Tin can | Wear the full MK1 |
| `exoarmors:mk15` | Digging in | Wear the full MK1.5 Mole |
| `exoarmors:zipline` | Feet off the ground | String a zipline with the MK1.5 claw |
| `exoarmors:rack` | A proper hanger | Get an MK1 Dock |
| `exoarmors:module` | A little extra | Install a module |
| `exoarmors:module_full` | Fully loaded | Fill every module slot of a piece |
| `exoarmors:space` | Deep breath | Breathe away from Earth inside the suit |
| `exoarmors:dock` | Serious workshop | Turn an MK1 Dock into an MK2 Dock |
| `exoarmors:coupler` | Official workaround | Get a Network Coupler |
| `exoarmors:paint` | Your colors | Paint a suit at the dock |
| `exoarmors:fab` | Assembly line | Build an Exo Factory |
| `exoarmors:fab2` | Nanometer precision | Bring the factory to tier MK2 |
| `exoarmors:mk2` | Cleared for takeoff | Wear the full MK2 |
| `exoarmors:beam` | Form a line | Hit 3 creatures with one beam |
| `exoarmors:mk25` | Carry-on | Suit up from the case |
| `exoarmors:mk26` | Twenty thousand leagues | Wear the full MK2.6 DeepSea |
| `exoarmors:flight` | No chicken wings | Take off in a suit |
| `exoarmors:landing` | Grand entrance | Fly into the ground and land hard |
| `exoarmors:mk3` | The swarm | Wear the full MK3 |
| `exoarmors:all_research` | Nothing left to learn | Complete the research tree |
| `exoarmors:shield_break` | Everything has a limit | Have your shield broken |
| `exoarmors:mk36` | Beehive on your back | Wear the full MK3.6 Worker |
| `exoarmors:worker` | Teamwork | Have the bees place 100 blocks in one job |
| `exoarmors:jervis` | At your service | Have Jervis find something |
| `exoarmors:butler` | Tidy house | Let Jervis store your items |
| `exoarmors:lifesaver` | Guardian angel | Be saved by Jervis |
| `exoarmors:server` | A home of his own | Install Jervis on a server |
| `exoarmors:booster` | Full bars everywhere | Install three Range Boosters in one server |
| `exoarmors:server_full` | Know-it-all | Unlock every Jervis function |
| `exoarmors:call` | Come here | Call a suit |
| `exoarmors:homecoming` | It knows the way | Die in the MK3 and let the pieces return to the dock |
| `exoarmors:nano_dock` | Four little doors | Turn an MK2 Dock into an MK3 Dock |
| `exoarmors:mk4` | Ultimate | Wear the full MK4 |
| `exoarmors:godus` | Beyond the limit | Use Godus |
| `exoarmors:scram` | It did say it was hot | Let the fission reactor overheat |
| `exoarmors:sculpt` | Work of art | Apply your own design to the MK4 |
| `exoarmors:shift` | Shortcut | Use the Space Shift |
| `exoarmors:nano` | Fits in a pocket | Suit up from the Nano Core |
| `exoarmors:rescue` | Not yet | Be saved by the automatic rescue |
<!-- /conquistas -->

## With other mods

- **JEI and EMI** show the bench recipes, with the research each one needs.
- **Create Aeronautics**: docks, benches, servers and cables work aboard ships and keep everything inside when the ship is assembled or taken apart. The MK3 can be called from a dock on a ship and to a player on one, and Jervis can take the player there. If the ship is too far away to be loaded, the player is told so.
- **Create**: contraptions and trains cannot move docks, servers or factories.
- **Better Combat**: weapon swings work with the suits. To see the gauntlets in first person, players turn on the arms in Better Combat's options.
- **Curios**: the mod adds an ear slot for the Communicator and a belt slot for the Nano Core.
- **FTB Teams**: a private dock or server can be opened to the owner's team, and to allies too.
- **AE2 and Refined Storage**: autocrafting can use the Exo Bench, and the bench orders what is missing.

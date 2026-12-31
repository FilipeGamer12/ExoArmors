# ExoArmors

*Prefere ler em português? Este texto também existe em [português](README.pt-BR.md).*

Powered armor mod for **Minecraft 1.21.1 (NeoForge)**: eight suits with their own 3D models, step-by-step research, docks that suit you up, and integration with tech mods. The game text is available in English, Brazilian Portuguese, Spanish, French and Russian; corrections from native speakers are welcome.

![All the suits, from left to right: MK1 Deadbolt, MK1.5 Mole, MK2 Ranger, MK2.5 Suitcase, MK2.6 DeepSea, MK3 Swarm, MK3.6 Worker and MK4 Ultimate](docs/armaduras.png)

## Suits

| | Style | Highlights |
|---|---|---|
| **MK1 Deadbolt** | brass and steam | flamethrower, piston hammer, steam jump |
| **MK1.5 Mole** | stout miner | specialist in digging: 3x3 drill that takes whole ore veins, a claw that climbs walls and strings ziplines anyone can ride, 10 seconds inside lava, a working headlamp, a pulse that marks ores close by, double armor underground; weak in a fight on the surface |
| **MK2 Ranger** | pilot suit | flight, ion shots, charged beam, scanner |
| **MK2.5 Suitcase** | light and fragile | an MK2 that folds into a case: wear it anywhere, with no dock, including caves and other dimensions the MK3 cannot reach; closes around you if Jervis sees you are about to die |
| **MK2.6 DeepSea** | diver | specialist in the sea: fast swimming, 30 minutes of air (endless with modules), clear sight, headlamp, ion cannon, harpoon and sonar, and guardians ignore it; in the air, only a low flight up to 15 blocks high |
| **MK3 Swarm** | graphite and neon | six drones that hunt on their own or attack whoever you point at, homing plasma, beam, shield; flies to you when called, above ground and in the same dimension; with Jervis and Navigation, also through cave entrances and portals |
| **MK3.6 Worker** | bee and construction site | specialist in building: four bees build, replace, copy, cut and paste, with a live preview, using blocks from your bag or your AE2/Refined Storage network; no weapon, but a stronger shield |
| **MK4 Ultimate** | nanotechnology | fits in one item in your bag or in Curios; your hand turns into a tool, built-in reactors, cloak, automatic rescue and an editable shape |

From the MK2 onward, suits are built in an **Exo Factory** connected to the bench, and Jervis lives in a **server**.

![MK2 Ranger and MK3 Swarm](docs/ranger-enxame.jpg)

It all starts at the **Exo Bench**, which takes up 2 blocks: gather data, research, and build the pieces. Every tab has a search box, the window grows with your screen, the research tree zooms, and the storage tab shows the suits kept in your docks. When an item has more than one recipe, including crafting recipes from other mods, you pick which one the bench uses. The **?** button on the bench opens the full guide inside the game.

![Exo Bench](docs/bancada.jpg)

![MK3 HUD](docs/hud-mk3.jpg)

## Features

- Docks that suit you up, and store, recharge and paint the suits
- Data Collector: a cheap handheld, crafted with no research, that records the first research data while you wear metal armor, and makes every suit earn data 20% faster. Works in the hotbar or in Curios
- 27 installable modules, such as battery, magnet, life support, reactors and space shift
- Jervis, an assistant from the MK3 onward: tracks ores and enchantments, guides you or flies you to a place (on foot in the MK1), keeps watch, stores your items, warns you of danger and calls your suit when you need it
- Thermal vision from the MK3 onward (by module on the MK2), and a Wireless Charger for items and nearby blocks
- Exo Factory: running on its own power, its arms build each piece in front of you and, if you like, deliver it straight to a dock
- Jervis Server: functions bought one by one, and a panel of the whole network
- Range Booster: up to three per server, so Jervis reaches the Overworld, then the Nether, and finally every dimension, including modded ones
- Generators from MK1 to MK4: a steam boiler, an ion turbine, a plasma core and a nano core. They burn furnace fuel, only when there is room for the power, and Upgrade Kits bring a placed one to the next tier
- Exo Cable: powers any machine it touches by itself, from any mod, and splits the power evenly; 100 kFE/t per connection, one reserve shared by the whole network, each side set with the Exo Wrench, with a window that shows power flowing through, and facades that copy any full block
- Docks with a name and a favorite suit; a key of its own for each ability
- Communicator: Jervis without a suit, on your head or in Curios, linked to your server
- MK4 reactor with its own grid: where you place the rods and the cooling matters
- Dome: a shield that also protects whoever is close to you
- Marked points with a name, icon and color, shared with JourneyMap and Xaero's Minimap (optional)
- MK3 Dock with a nanotech editor: ready-made shapes or block by block, with saved projects and a code to share
- Block-by-block color editor for the MK2 and the MK3
- The MK4 moves onto an armor stand and back with a sneaking click
- A HUD with its own style for each suit, editable on screen
- Hold Shift over an item to see how much power it uses
- Ponder scenes for the machines
- Almost everything can be changed in the config, starting with three ready-made difficulty levels, and each suit can be turned off

![MK2 Dock painting a suit](docs/doca.jpg)

## Compatibility

All optional: Create, Create Aeronautics, Mekanism, Applied Energistics 2, Refined Storage, Oritech, Powah, Just Dire Things, Ender IO, XNet, Timeless and Classics Zero, Immersive Engineering, Ad Astra, Better Combat, JEI, EMI, Ponder, KubeJS, FTB Teams, FTB Quests, Jade, The One Probe, Curios and Avaritia (Re:Avaritia and AvaritiaNeo).

- Recipes use parts from the mods you have installed, such as Create brass sheets in the MK1.
- AE2 and Refined Storage autocrafting can use the Exo Bench, and the bench orders whatever is missing from the network.
- Suits stop TaCZ bullets according to caliber: the MK1 up to .45 ACP, the MK2 up to 5.56, the MK3 up to .45-70, and only rockets and armor-piercing .50 BMG hurt the MK4.
- On Create Aeronautics ships, docks, servers and cables work on board, and the MK3 comes and goes while the ship moves.
- Exo conduit for Ender IO, and a Network Coupler for AE2, Refined Storage and XNet cables.
- Jervis can also pilot flight items from other mods, such as flight rings and jetpacks.
- With a wireless terminal in your bag, Jervis stores items straight into the network.

## Modpacks

You can add ExoArmors to any modpack, on any platform, without asking. Keep the jar as published and do not upload it as a separate download. See [MODPACKS.md](MODPACKS.md) for the config, recipes with KubeJS, research, quests and ready-made files in [pack-exemplo](pack-exemplo/).

## Addons

Other mods can add suits, upgrades and items. See [ADDONS.md](ADDONS.md) and the ready-made project in [addon-exemplo](addon-exemplo/).

## Building

Requires Java 21.

```
gradlew build      builds the mod (output in ~/.gradle/exoarmors-build/libs)
gradlew deliver    builds and copies the jar to dist/
gradlew runClient  opens the game with the mod
```

To build the example addon, run `gradlew deliver` here and then `gradlew build` inside `addon-exemplo`.

Models, textures, sounds, text and recipes are generated by the scripts in `tools/` (Python with numpy and Pillow). The generated files are already in the repository.

## Coming from ExoForge

Up to version 0.6.0 the mod was called ExoForge. Delete the old jar before installing; worlds from 0.6.0 keep working. Back up your world first.

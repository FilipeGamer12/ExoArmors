# ExoArmors

*Prefere ler em português? Este texto também existe em [português](README.pt-BR.md).*

Powered armor mod for **Minecraft 1.21.1 (NeoForge)**: four suits with their own 3D models, step-by-step research, docks that suit you up, and integration with tech mods. The game text is available in English and Brazilian Portuguese.

![The four suits: MK1 Deadbolt, MK2 Ranger, MK3 Swarm and MK4 Ultimate](docs/armaduras.png)

## Suits

| | Style | Highlights |
|---|---|---|
| **MK1 Deadbolt** | brass and steam | flamethrower, piston hammer, steam jump |
| **MK2 Ranger** | pilot suit | flight, ion shots, charged beam, scanner |
| **MK2.5 Suitcase** | light and fragile | an MK2 that folds into a case: wear it anywhere, with no dock, including caves and other dimensions the MK3 cannot reach; closes around you if Jervis sees you are about to die |
| **MK3 Swarm** | graphite and neon | six drones that hunt on their own or attack whoever you point at, homing plasma, beam, shield; flies to you when called, above ground and in the same dimension; with Jervis and Navigation, also through cave entrances and portals |
| **MK4 Ultimate** | nanotechnology | fits in one item in your bag or in Curios; your hand turns into a tool, built-in reactors, cloak, automatic rescue and an editable shape |

From the MK2 onward, suits are built in an **Exo Factory** connected to the bench, and Jervis lives in a **server**.

![MK2 Ranger and MK3 Swarm](docs/ranger-enxame.jpg)

It all starts at the **Exo Bench**, which takes up 2 blocks: gather data, research, and build the pieces. Every tab has a search box. The **?** button on the bench opens the full guide inside the game.

![Exo Bench](docs/bancada.jpg)

![MK3 HUD](docs/hud-mk3.jpg)

## Features

- Docks that suit you up, and store, recharge and paint the suits
- 27 installable modules, such as battery, magnet, life support, reactors and space shift
- Jervis, an assistant from the MK3 onward: tracks ores and enchantments, guides you or flies you to a place (on foot in the MK1), keeps watch, stores your items, warns you of danger and calls your suit when you need it
- Thermal vision from the MK3 onward (by module on the MK2), and a Wireless Charger for items and nearby blocks
- Exo Factory: running on its own power, its arms build each piece in front of you and, if you like, deliver it straight to a dock
- Jervis Server: functions bought one by one, and a panel of the whole network
- Range Booster: up to three per server, so Jervis reaches the Overworld, then the Nether, and finally every dimension, including modded ones
- Exo Cable at 100 kFE/t, set side by side with the Exo Wrench, with a window that shows power flowing through, and facades that copy any full block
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
- Almost everything can be changed in the config

![MK2 Dock painting a suit](docs/doca.jpg)

## Compatibility

All optional: Create, Mekanism, Applied Energistics 2, Refined Storage, Ender IO, XNet, Timeless and Classics Zero, Immersive Engineering, Ad Astra, JEI, Ponder, FTB Teams, Jade, The One Probe, Curios and Avaritia (Re:Avaritia and AvaritiaNeo).

- Recipes use parts from the mods you have installed, such as Create brass sheets in the MK1.
- AE2 and Refined Storage autocrafting can use the Exo Bench, and the bench orders whatever is missing from the network.
- Suits stop TaCZ bullets according to caliber: the MK1 up to .45 ACP, the MK2 up to 5.56, the MK3 up to .45-70, and only rockets and armor-piercing .50 BMG hurt the MK4.
- Exo conduit for Ender IO, and a Network Coupler for AE2, Refined Storage and XNet cables.
- Jervis can also pilot flight items from other mods, such as flight rings and jetpacks.
- With a wireless terminal in your bag, Jervis stores items straight into the network.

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

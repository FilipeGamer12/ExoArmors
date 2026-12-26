// ExoArmors examples for modpacks. Keep what you need and delete the rest.
// Guide: https://github.com/FilipeGamer12/ExoArmors/blob/main/MODPACKS.md

ServerEvents.recipes(event => {
  // 1. Lock a suit behind your end game: the MK4 comes from the Nano Core, so changing the core is enough.
  //    In a pack with AllTheModium, swap the heavy core for 'allthemodium:unobtainium_ingot'.
  event.remove({ id: 'exoarmors:assembly/nano_core' })
  event.recipes.exoarmors.assembly('exoarmors:nano_core', [
    '4x exoarmors:nano_brain', '4x exoarmors:swarm_core', '32x exoarmors:hexalloy_scale',
    '4x exoarmors:ion_thruster', '16x exoarmors:ion_cell', '8x #c:ingots/netherite',
    '2x minecraft:nether_star', '4x minecraft:heavy_core'
  ]).research('exoarmors:mk4_frame').energy(1000000).time(900).order(36).station(2).id('exoarmors:assembly/nano_core')

  // 2. Take a recipe away. The item can no longer be built and leaves JEI and EMI.
  event.remove({ id: 'exoarmors:assembly/module_space_shift' })

  // 3. Swap one ingredient in every bench recipe.
  event.replaceInput({ type: 'exoarmors:assembly' }, 'minecraft:echo_shard', 'minecraft:amethyst_shard')

  // 4. A new recipe at the Exo Bench, with no research needed.
  event.recipes.exoarmors.assembly('4x minecraft:ender_pearl', ['2x minecraft:diamond', '4x #c:dusts/redstone']).energy(20000).time(100)
})

// 5. React to a milestone. The full list of advancements is in the guide.
PlayerEvents.advancement('exoarmors:mk1', event => {
  event.player.give('8x minecraft:cooked_beef')
})

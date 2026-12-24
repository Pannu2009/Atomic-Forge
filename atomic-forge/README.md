# Atomic Forge 1.0.0

Standalone NeoForge 1.21.1 technology mod. Particle accelerator transmutation, thermal engineering and steam.

## Install
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21
- Required: Atomic Core 1.0.0 (separate jar, not bundled)
- Optional: JEI, Patchouli (guide book + Visualize hologram), Jade (tooltips)

## Accelerator
- Experimental 7x7x5 (1 coil layer), Industrial 11x11x7 (2), Advanced 16x16x9 (3)
- Frame floor/pillars/top ring, coil/port ring, controller front centre, empty chamber, hologram orb with rotating rings
- Ports: energy, item in/out, fluid in/out (any non-corner coil cell)
- Blueprint item: hologram preview, sneak-click air changes size. Patchouli Visualize also works.
- Wrench: rotate machines; sneak-click accelerator revalidates.
- Upgrades (max 3 each, right-click controller): Speed, Efficiency (-15% FE/level), Coolant (-20% coolant/level)
- Redstone signal on controller pauses processing (configurable).

## Recipes (fixed output, no %)
7x7: 4 Coal -> Diamond Fragment; 4 Copper -> 4 Redstone; 4 Copper -> 2 Prismarine Shards; 4 Quartz -> 2 Glowstone Dust.
11x11: 4 Copper -> 2 Iron; 8 Iron + 1000 mB Water -> Gold; 4 Quartz -> Ender Pearl; 8 Lapis -> Blaze Rod.
16x16: 8 Gold -> Netherite Scrap (disabled by default, server config).
Crafting: 9 Diamond Fragments -> Diamond.
Datapack type `atomicforge:transmutation`: category, input tag/item+count, output, energy_per_tick, duration_ticks, min_ring, optional fluid_input/temperature/pressure/waste/enabled. Recipe "+" button appears only for multi-recipe inputs; JEI transfer sets target.

## Thermal / steam
Fluids: Cold Water 4C, Ice Water -15C, Scalding Water 85C, Steam 100C. No mixing.
Chiller: water->cold 100 FE/t 4s/1000mB; cold->ice 400 FE/t 10s.
Ice Crusher: ice/packed/blue -> 24/48/64 crushed ice. Cooling Tank: 250 mB + 1 crushed per step (water->cold, cold->ice).
Coolant: 7x7 50 mB/s cold/ice, 11x11 100 mB/s ice, 16x16 200 mB/s ice; scalding out 1:1; overheat pauses safely.
Boiler: fuel heat, water/scalding -> steam 1:1 (scalding faster, less heat). Steam Pipe 1000 mB/t, pulls/pushes. Water Pump 50 FE/t, 100 mB/t. Lava Heat Generator finite FE + scalding. Steam Turbine: steam -> FE (20 FE/mB, 50 mB/t) + condensed water.
Machines push outputs to neighbours; buckets drain outputs / fill inputs.

## Config
Server: enableNetheriteRecipe, enableCooling, redstonePauses. Common: debugLogging, enableSounds, formed particles.

See CHANGELOG.md, KNOWN-ISSUES.md, TESTING-REPORT.md.

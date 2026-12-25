# Atomic Forge 1.0.5

Standalone NeoForge 1.21.1 technology mod. Particle accelerator transmutation, thermal engineering and steam.

## Install
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21
- Required: Atomic Core 1.0.0 (separate jar, not bundled)
- Optional: JEI, Patchouli (guide book + Visualize hologram), Jade (tooltips), Almost Unified (see below; not a dependency)

## Accelerator
- Experimental 7x7x5 (1 coil layer), Industrial 11x11x7 (2), Advanced 16x16x9 (3)
- Frame floor/pillars/top ring, coil/port ring, Atomic Glass sides above coils + Atomic Glass roof (65/189/420 glass; totals 170/442/932), controller front centre, empty chamber, hologram core
- Ports: energy, item in/out, fluid in/out (any non-corner coil cell)
- Blueprint item: hologram preview, sneak-click air changes size. Patchouli Visualize also works.
- Upgrades (max 3 each, right-click controller): Speed (+25% progress/level; FE/t, steam and coolant rates scale with speed, FE total +5%/level), Efficiency (-15% FE/level), Coolant (-20% coolant/level)
- Tier speed: 11x11 runs recipes 1.5x, 16x16 2.5x (7x7 1x); FE/t, steam and coolant rates scale by the same factor, so faster tiers finish sooner at the same recipe totals, not cheaper.
- Redstone signal on controller pauses processing (configurable).

## Recipes (fixed output, no %)
7x7: 4 Coal -> Diamond Fragment; 4 Copper -> 4 Redstone; 4 Copper -> 2 Prismarine Shards; 4 Quartz -> 2 Glowstone Dust; 8 Redstone -> Lapis Lazuli.
11x11: 4 Copper -> 2 Iron; 8 Iron + 1000 mB Water -> Gold; 4 Quartz -> Ender Pearl; 8 Lapis -> Blaze Rod; 4 Gold -> Emerald; 4 Amethyst Shards -> 2 Echo Shards.
16x16: 8 Prismarine Crystals -> Heart of the Sea; 8 Gold -> Netherite Scrap (disabled by default, server config).
Crafting: 9 Diamond Fragments -> Diamond.
Fixed pressure per recipe (bar): redstone/glowstone 20, prismarine 25, diamond fragment 30, lapis 35, blaze rod 45, iron 50, ender pearl/echo shard 55, emerald 60, gold 70, heart of the sea 90, netherite scrap 100. Pressure comes only from steam fed through a fluid input port (100 mB steam = 1 bar; no free pressure). A recipe consumes a fixed steam total of pressure x 100 mB, paid tick by tick before progress advances: if the tank cannot cover a tick's share the machine pauses (a steam trickle cannot carry a recipe to completion). Steam is a gas and moves through Atomic Forge fluid/universal pipes (or external pipes such as Pipez) via the standard fluid capability. Formed idle drain 5/10/20 FE/t. Temp can reach 100,000C; above 100C recipes slow (log scale, min 10% speed) unless cooled. Datapack type `atomicforge:transmutation`: category, input tag/item+count, output, energy_per_tick, duration_ticks, min_ring, pressure (20-100), optional fluid_input/temperature/waste/enabled. Recipe "+" button appears only for multi-recipe inputs; JEI transfer sets target.

## Thermal / steam
Fluids: Cold Water 4C, Ice Water -15C, Scalding Water 85C, Steam 100C. No mixing.
Chiller: water->cold 100 FE/t 4s/1000mB; cold->ice 400 FE/t 10s.
Ice Crusher: ice/packed/blue -> 24/48/64 crushed ice. Cooling Tank: 250 mB + 1 crushed per step (water->cold, cold->ice).
Coolant: 7x7 50 mB/s cold/ice, 11x11 100 mB/s ice, 16x16 200 mB/s ice (rate scales with tier/speed-upgrade speed, total fixed); scalding out 1:1; overheat pauses safely.
Machines push outputs to neighbours; buckets drain outputs / fill inputs.

JEI transmutation pages show the exact steam total for one run (pressure bar x 100 mB, drained over the recipe) and the coolant for one run at the minimum ring, base rate, no coolant upgrades, full speed (a bigger ring drains coolant faster; coolant upgrades drain less). Patchouli guide has a Thermal & Steam section: boiler/steam/pressure, chiller/coolant loop, tier comparison.

## Almost Unified (optional, no dependency)
Atomic Forge does not depend on Almost Unified. AU's generic unifier rewrites recipe `input`/`output` JSON, so the transmutation codec is lenient about it: unknown fields are ignored, an input carrying both `tag` and `item` uses the tag, `output`/`waste` accept `id` or `item`, and a missing `count` means 1. A recipe that is still malformed (unknown item/fluid, out-of-range numbers, tag-only output) loads disabled with a log warning instead of failing the datapack reload - check the log for "Ignoring invalid atomicforge:transmutation recipe" if a recipe is missing in game.
Recommended modpack config, so AU never rewrites or duplicate-merges the fixed-output recipes: add `"atomicforge:transmutation"` to `ignored_recipe_types` in every `config/almostunified/unification/*.json` (keep existing entries such as `cucumber:shaped_tag`) and in `config/almostunified/duplicates.json`, then `/reload` or rejoin the world. Tag inputs (e.g. `c:ingots/copper`) still accept any mod's ingot; outputs stay exactly as authored. Older AU (pre-1.21.1 config layout): same idea via `ignoredRecipeTypes` in `config/almostunified/unify.json`.

## Config
Server: enableNetheriteRecipe, enableCooling, redstonePauses. Common: debugLogging, enableSounds, formed particles.

See CHANGELOG.md, KNOWN-ISSUES.md, TESTING-REPORT.md.

## Pipes (stage 1, original system)
Item, Fluid, Energy and Universal Pipe; Pipe Wrench; Basic/Improved/Advanced/Ultimate/Infinity Pipe Upgrades. Pull-only: configure an extracting side, machines cannot push into a pipe.
Controls: wrench a side connected -> extract -> off (pipe-to-pipe on/off); sneak+wrench extracting side = distribution mode (Improved+); upgrade on extracting side installs (old returned); empty hand = redstone mode (Basic+); sneak+empty hands removes upgrade. Universal: one upgrade/settings per side for all types.
Default rates (config atomicforge-pipes-server.toml): none 4 items/500mB/512FE, 20t; Basic 8/1000/2048, 15t; Improved 16/4000/8192, 10t; Advanced 32/8000/32768, 5t; Ultimate 64/32000/131072, 2t; Infinity 256/256000/2000000, 1t.
Not yet: gas (Mekanism) pipe, filters, tabbed GUI, destination configurator, copy settings. See PIPES.md.

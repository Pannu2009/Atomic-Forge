# Known issues (1.0.5 draft)
- Runtime NOT TESTED by builder: boot, forming, recipes, thermal chain, Patchouli/Jade/JEI, multiplayer, dedicated server all need in-game check (see TESTING-REPORT.md). 1.0.4 docs/compat changes specifically need a check with and without Almost Unified, JEI and Patchouli installed: AU-lenient recipe loading, JEI steam/coolant totals, Patchouli Thermal & Steam pages.
- Pressure is enforced (since 1.0.2): steam only, 100 mB = 1 bar, the recipe's full steam total must be in the tank to start and is drained over the run. It is not a full pressure-network simulation. No explosions by design.
- Recipe `temperature` field is parsed/validated but not enforced; chamber temperature, coolant and the heat slowdown are the enforced system.
- Malformed transmutation recipes (bad datapack JSON, unknown item/fluid, Almost Unified rewrite the codec cannot use) load disabled with a log warning instead of failing the reload, so a broken recipe silently disappears from the GUI/JEI - search the log for "Ignoring invalid atomicforge:transmutation recipe". Recommended AU ignore config is in README.
- JEI coolant total is the minimum-ring, base-rate, no-upgrades, full-speed figure; a bigger ring, coolant upgrades, speed upgrades or heat slowdown change the actual drain.
- Fluids/energy in broken machines/controller are lost (no free buckets).
- Patchouli tag cells render as one representative block in Visualize; any port may replace a coil.
- 16x16 Patchouli pattern shows one controller centre; validator accepts either.
- Repo visibility: check GitHub settings if private is intended.

- Pipes stage 1: pull-only (machine cannot push in), removing last extracting side forgets redstone/distribution settings, large networks not performance tested, no gas/filters/GUI/destination tool/copy settings yet. Pipe textures 16x16 (rest of mod 32x32), look not yet approved in-game.

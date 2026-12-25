# Known issues (1.1.0 draft)
- Runtime NOT TESTED by builder: boot, forming, recipes, thermal chain, Patchouli/Jade/JEI, multiplayer, dedicated server all need in-game check (see TESTING-REPORT.md). 1.0.4 docs/compat changes specifically need a check with and without Almost Unified, JEI and Patchouli installed: AU-lenient recipe loading, JEI steam/coolant totals, Patchouli Thermal & Steam pages.
- Pressure is enforced (since 1.0.2): steam only, 100 mB = 1 bar, the recipe's full steam total must be in the tank to start and is drained over the run. It is not a full pressure-network simulation. No explosions by design.
- Recipe `temperature` field is parsed/validated but not enforced; chamber temperature, coolant and the heat slowdown are the enforced system.
- Malformed transmutation recipes (bad datapack JSON, unknown item/fluid, Almost Unified rewrite the codec cannot use) load disabled with a log warning instead of failing the reload, so a broken recipe silently disappears from the GUI/JEI - search the log for "Ignoring invalid atomicforge:transmutation recipe". Recommended AU ignore config is in README.
- JEI coolant total is the minimum-ring, base-rate, full-speed figure; a bigger ring or heat slowdown changes the actual drain.
- Fluids/energy in broken machines/controller are lost (no free buckets).
- Patchouli tag cells render as one representative block in Visualize; any port may replace a coil.
- Free-size: width cap 64 by default; raising toward 128 needs performance testing (multiple large accelerators, simultaneous validation, chunk reload). Validation is incremental/event-driven with a per-tick cell cap; unloaded chunks pause validation without force-loading. Floor/roof interior coils do not show the perimeter pulse.
- Repo visibility: check GitHub settings if private is intended.

- Pipes: pull-only, large networks not performance tested, no gas pipe/destination tool/copy settings. 1.1.0 pipe GUI is a clean single-screen redo (side chips, settings left, filter grid right); runtime NOT TESTED by builder.

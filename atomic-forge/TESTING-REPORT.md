# Atomic Forge 1.0.3 — Testing Report
- CI: compile + JUnit (incl. new recipe catalogue test, core 10 exact).
- Asset audit: all JSON valid, all model texture refs and blockstate model refs exist, no dead coil_link/steam_pipe/turbine/wrench/steam_bucket refs.
- Runtime NOT TESTED by builder. Ajay test: form 7x7 (glass wall/roof frame only on perimeter, coil conduit continuous), watch hologram idle->running->idle (no jump), sounds on form/start/complete/unform, new recipes in JEI (redstone->lapis 7x7; gold->emerald, amethyst->echo 11x11; prismarine crystal->heart 16x16).

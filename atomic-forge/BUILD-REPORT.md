# Atomic Forge 1.0.6 — Build Report

Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Requires Atomic Core 1.0.0 separate (not bundled).
CI: .github/workflows/atomic-forge.yml builds Core first, then Forge, verifies zero com/arzh/atomiccore classes in Forge jar.
Changes: Ajay-approved textures/models (diamond fragment, vanilla-style buckets, modelled animated chiller/boiler/heat generator/water pump, pipes/wrench/pipe upgrades, no orange/arrows); Blueprint item removed (Patchouli Visualize remains); machine Speed/Efficiency/Coolant upgrades removed with one-time material refund for installed levels (pipe upgrades stay); hologram coolant-fill/steam-wisp/temperature effect; coolant cools toward 4C/-15C running and idle; Atomic Glass angle-line fix; pipe audit fixes (scoped cache, sticky-NONE reconnect, transactional transfers, extract-face protection, round-robin/redstone) + tabbed pipe GUI with whitelist/blacklist ghost filters.
Preserved: advancements, synced coil pulse, Claude GUI, pressure=steam, tier speed 1.5x/2.5x, core 10+4 fixed recipes.
Limits: pipe travelling flow pulse not code-overlay (texture pulse only); no gas pipe/destination tool/copy settings; uninstalled blueprint/upgrade stacks vanish on load (installed levels refunded).
Runtime NOT TESTED by builder. Ajay playtest: boot, machines look/animation, hologram coolant/steam, glass angle, pipe GUI/filters, steam run, reload old save.

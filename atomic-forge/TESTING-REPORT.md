# Atomic Forge 1.0.5 — Testing Report

Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Requires Atomic Core 1.0.0 separate (not bundled).
CI: .github/workflows/atomic-forge.yml builds Core first, then Forge, verifies zero com/arzh/atomiccore classes in Forge jar.
Changes: original pipe stage 1 — Item/Fluid/Energy/Universal pipes, Pipe Wrench, 5 upgrades, redstone + 4 distribution modes, recipes/models/textures (orange recoloured cyan), PipeLogicTest. Advancements + synced coil pulse from 1.0.4 preserved. Core 10 + 4 extra recipes preserved.
Not included: gas pipe, filters, tabbed GUI, destination configurator, copy settings.
Runtime NOT TESTED by builder. Ajay playtest: boot, place/wrench each pipe, extract item/fluid/FE/steam, universal, upgrades, redstone/distribution, break/reload, dedicated server.

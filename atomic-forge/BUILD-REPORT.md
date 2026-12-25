# Atomic Forge 1.0.4 — Build Report
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Requires Atomic Core 1.0.0 (separate jar, not bundled).
- Built by GitHub Actions workflow atomic-forge.yml (Core built first, Forge jar verified zero com/arzh/atomiccore classes).
- Changes: steam-trickle exploit fix (fixed steam total, pause if tick share unpaid), speed-upgrade + tier (11x11 1.5x, 16x16 2.5x) cost scaling so totals not discounted, recipe cache + setChanged throttle + packet cooldown, glass/interior revalidation + port handler invalidation + no chunk force-load, Almost Unified lenient codec, advancements chain, synced travelling coil pulse (perimeter phase, adjacent end=start), Patchouli thermal pages, JEI exact steam totals.
- Runtime NOT TESTED by builder.

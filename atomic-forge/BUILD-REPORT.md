# Atomic Forge 0.5.1 — Phase 5 Finalization Build Report

Version 0.5.1 (next build after Phase 5 testing passed; Phase 6 3D not
implemented — diagrams submitted for approval first, per spec order).
Minecraft 1.21.1, NeoForge 21.1.268, Java 21, Atomic Core 1.0.0 separate
dependency, unchanged. Previous releases and Atomic Core preserved.

## Changes
- Recipe selection GUI: standalone cycle button removed. Small "+"
  button beside the input slots, visible only when the current input has
  multiple valid recipes; clicking opens a recipe-selection list
  (name, ring size, FE/t, selected marked). Hidden when one recipe
  matches. Selected recipe shown as text. JEI transfer unchanged.
  Selection persists in NBT; packet re-validated server-side.
- Single-recipe inputs: server auto-selects the one unambiguous recipe
  (so coal etc. still run without JEI). Multiple recipes never auto-pick.
- Ring-size validation: 7x7 runs 7-tier only, 11x11 runs 7+11, 16x16
  runs all. Server-side gate before any item/fluid/energy consumption;
  clear status "Unavailable: Ring Too Small" (also if ring shrinks
  mid-process: paused, progress/inputs kept, nothing consumed).
- All 10 approved recipes preserved exactly (counts, FE/t, durations,
  categories, datapack JSON, JEI). Netherite still disabled by default,
  config-gated. Fixed outputs, no %.
- Phase 6 diagrams: docs/PHASE6-DIAGRAMS.md + docs/phase6-3d-diagrams.png
  (7x7x5 / 11x11x7 / 16x16x9 layer maps, block counts, approval
  questions). No 3D code, no boiler/steam/pump in this build.

## Files changed
build.gradle + neoforge.mods.toml (0.5.1), client/AcceleratorScreen.java
(+ button/list), machine/ProcessingLogic.java (ringAllows, RING_TOO_SMALL
status), blockentity/AcceleratorControllerBlockEntity.java (auto-select
single, ring status), test Phase51LogicTest, docs/, reports, README.

## Verification
GitHub Actions clean build + JUnit (see TESTING-REPORT.md). Jar checked:
modId atomicforge 0.5.1, zero com/arzh/atomiccore/ classes. NOT
boot-tested by builder; Ajay in-game test pending.

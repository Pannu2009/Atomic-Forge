# Atomic Forge 0.2.0 — Phase 2 Build Report

Implemented: 7x7/11x11/16x16 accelerator multiblock (shared implementation,
size-specific Atomic Core definitions), controller/coil/structural frame/
energy/item/fluid ports, formation validation in all 4 rotations, explicit
component linking (persisted, no radius scan), claim protection against a
second formed controller, chunk-unload-safe revalidation, shared Atomic Core
MachineState, direction-restricted port capabilities, formed visual state +
light, controller info GUI (size/formed/energy/pressure/temperature/ports/
status), graphite/cyan/orange art from the Phase 1 art pack, crafting
recipes, loot tables, creative tab.

Tests: JUnit AcceleratorLayoutTest (sizes, perimeter/interior counts,
controller offsets incl. 16x16 dual centre, port placement rules,
unsupported sizes, rotations) run in CI via `./gradlew build`.
Runtime/boot testing: NOT done — no Minecraft launch claimed.
Known limits: ports optional for formation; energy/tank caps fixed across
sizes (4,000,000 FE / 64,000 mB placeholders); no recipes/processing/
boiler/coolant/waste/animation (later phases); screenshots unavailable
without runtime.
Dependency: Atomic Core 1.0.0 required separate jar, not bundled
(CI verifies no com/arzh/atomiccore classes in the Forge jar).

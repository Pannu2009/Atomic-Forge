# Atomic Forge 0.3.0 — Phase 3 Build Report

Functional 7x7 Experimental accelerator. 11x11/16x16 still form (Phase 2)
but do not process yet (out of scope). Atomic Core 1.0.0 unchanged,
required separate jar, not bundled. Previous releases preserved.

## Port-counter root cause
Server counted ports correctly during formation. The client GUI never
received them: AcceleratorMenu used the controller's ContainerData on the
client, and that ContainerData.set() was a no-op, so every synced value
was dropped; the client block entity's portCounts were also never synced
(getUpdateTag only sent formedSize). Fix: client menu uses a
SimpleContainerData cache, controller guiData.set() stores synced values,
getUpdateTag now sends port counts/matched/total/recipe/progress, counts
are recomputed from actual linked components each revalidation, cleared
when the structure is invalid, and large FE/mB values are short-safe
encoded (ContainerData syncs shorts; 4,000,000 FE / 64,000 mB overflowed).

## Implemented
- Functional ports (formed + linked controller only): Energy Port receive
  FE into shared storage; Item Input accepts recipe ingredients only;
  Item Output extract-only; Fluid Input fill-only (water, Phase 3 recipes);
  Fluid Output drain-only. Direction-restricted capabilities, capacity
  respected, no voiding.
- Transactional processing (7x7): recipe starts only when inputs, fluid,
  energy/tick, item-output space and fluid-output space all pass; inputs
  consumed once at start; active recipe + progress persist in NBT;
  pause on unform/low energy; BLOCKED at completion if output fills;
  outputs generated exactly once.
- Recipes: 8 coal -> 1 diamond (500 FE/t, 10s); 4 copper -> 2 iron
  (250 FE/t, 5s); 8 iron + 1000mB water -> 1 gold (1000 FE/t, 20s);
  8 sugar + 1000mB water -> 4 redstone + 500mB water (300 FE/t, 10s).
  All require 7x7.
- Controller GUI: size/tier, formed %, status, energy stored/capacity,
  pressure, temperature, fluid in/out with capacities, all five port
  counts, active recipe, progress % + bar. Server-authoritative sync.
- Tests: JUnit Phase3LogicTest + AcceleratorLayoutTest in CI.

## Changed files
build.gradle, META-INF/neoforge.mods.toml (0.3.0),
AtomicForge.java, blockentity/AcceleratorControllerBlockEntity.java,
menu/AcceleratorMenu.java, client/AcceleratorScreen.java,
machine/PortHandlers.java, machine/PortCounter.java (new),
machine/GuiEncoding.java (new), recipe/AcceleratorRecipe.java (new),
src/test/.../Phase3LogicTest.java (new), BUILD-REPORT.md,
TESTING-REPORT.md, .github/workflows/atomic-forge.yml (release notes/assets).

## Known limitations
- Not boot-tested in Minecraft by the builder; Ajay runtime test pending.
- 11x11/16x16 processing, boiler/pressure progression, coolant, pump,
  heat generator, waste, JEI category, animations: later phases.
- Fluid system is water-only this phase; pressure is display/state only
  (no recipe pressure requirement yet); energy/tank caps fixed.
- GUI screenshot unavailable without runtime (not claimed).

# Atomic Forge 0.4.0 — Phase 4: Energy & Processing Build Report

Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Atomic Core 1.0.0 required
separate jar, unchanged, not bundled. JEI optional (API compile-only).
No steam, boiler, pressure requirement, pump, heat generator, coolant
production, waste, or 11x11/16x16 processing in this phase.

## Implemented
- **Creative Energy Injector**: creative-tab only block, no crafting
  recipe. Right-click (creative) on/off, sneak-right-click cycles rate
  100 / 1,000 / 5,000 / 20,000 / 100,000 FE/t (default 5,000), action-bar
  shows rate/state. Pushes FE each tick into adjacent energy
  capabilities through the normal system (Energy Port included), total
  capped at rate across neighbours; it exposes no capability of its own,
  so it cannot bypass the port. Survival players cannot configure it,
  and an injector not placed by a creative player never generates
  (`creativePlaced` persisted in NBT). Active/inactive models, facing,
  light level 9 while actually pushing.
- **Energy**: existing shared storage via Energy Port (receive-only,
  formed-only, capability invalidation from 0.3.1 preserved), GUI stored/
  capacity + current FE/t, consumption per tick, pause on insufficient
  energy with progress/inputs preserved, auto-resume on power return,
  never negative (pure `ProcessingLogic`, unit-tested).
- **Processing**: transactional engine from Phase 3 kept (validate
  ingredients/output space/energy/fluid before consuming once, NBT
  active recipe + progress, exactly-once output, output-full pause).
  Decisions extracted to pure `ProcessingLogic.decide` used by controller.
- **Recipes** (6, all JEI-visible): 8 coal→diamond, 4 copper→2 iron,
  8 iron+1000mB water→gold, 8 sugar+1000mB water→4 redstone+500mB,
  NEW 1 iron→1 gold nugget (200 FE/t, 5s), NEW 4 coal→1 diamond
  fragment (300 FE/t, 10s; 9 fragments craft 1 diamond). Bulk recipes
  listed first so they win when enough input is present.
- **JEI**: optional plugin + Atomic Transmutation category (input,
  water bucket when needed, output, total FE + FE/t, time, ring size,
  water mB), catalysts controller/coil/energy port, localized.
- **GUI**: status detail Idle / Ready / Processing / Paused:
  Insufficient Energy / Paused: Output Full / Invalid Structure with
  colour dot, recipe + % + FE/t, clean progress bar, energy gauge,
  ports, fluids (existing layout kept).
- **Item handling**: 2 input + 2 output slots kept; valid ingredients
  only in, take back before processing, running recipe's ingredient
  locked in GUI, take-only outputs, shift-click both ways, outputs
  never overwritten (fit checked before start and at completion).
- **Art**: original graphite/cyan/orange injector textures (front
  active/inactive, side, top, bottom, 32x32 matching existing assets),
  blockstates/models/item model, diamond fragment icon;
  generator source in `tools/gen_phase4_textures.py`. Existing 0.3.1
  textures untouched.

## Changed/new files
build.gradle, META-INF/neoforge.mods.toml (0.4.0, optional JEI),
AtomicForge.java, registry/ModRegistries.java,
block/CreativeEnergyInjectorBlock.java (new),
blockentity/CreativeEnergyInjectorBlockEntity.java (new),
blockentity/AcceleratorControllerBlockEntity.java,
machine/InjectorLogic.java (new), machine/ProcessingLogic.java (new),
machine/GuiEncoding.java (22 data values), menu/AcceleratorMenu.java,
client/AcceleratorScreen.java, recipe/AcceleratorRecipe.java,
compat/jei/AtomicForgeJeiPlugin.java (new),
compat/jei/TransmutationCategory.java (new),
assets: injector blockstate/models/textures, diamond_fragment
model/texture, lang; data: injector loot table,
diamond_from_fragments recipe, pickaxe tag;
tools/gen_phase4_textures.py; tests Phase4LogicTest (new),
Phase3LogicTest (recipe count 6); README, reports.

## Known limitations
- Not boot-tested by builder; Ajay in-game test pending (checklist in
  TESTING-REPORT.md). JEI display likewise NOT TESTED in-game.
- Injector restriction is placement-based: placed in creative it keeps
  generating if the player later switches to survival (by design for
  testing); survival-placed never generates; survival cannot toggle.
- 11x11/16x16 form but do not process. Fluids water-only. Pressure
  display only. Stored FE / sub-1000mB water lost on controller break
  (carried from 0.3.1, noted).

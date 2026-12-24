# Atomic Forge 0.5.0 — Phase 5: Recipe Engine Build Report

Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Atomic Core 1.0.0 required
separate jar, unchanged, not bundled. JEI optional (API compile-only).
No boiler, steam, pump, new ring construction or 3D layout in this phase.

## Implemented
- **Datapack recipe type** `atomicforge:transmutation` (registered
  RecipeType + RecipeSerializer with MapCodec + StreamCodec, so recipes
  load from datapacks and sync to clients). Schema: category
  (structural/chemical/nuclear/fictional), input (exactly one of
  tag/item + count), output id+count, energy_per_tick, duration_ticks,
  min_ring (7/11/16), optional fluid_input, temperature, pressure,
  waste, enabled. Serializer validation rejects invalid recipes with
  readable errors. Fixed outputs only, no percentage system.
- **Approved catalogue (10)**: 7x7 4 Coal->1 Diamond Fragment
  (structural, 300 FE/t, 10s), 4 Copper(tag c:ingots/copper)->4 Redstone
  (chemical, 200, 8s), 4 Copper->2 Prismarine Shard (chemical, 250, 10s),
  4 Quartz->2 Glowstone Dust (chemical, 200, 8s); 11x11 4 Copper->2 Iron
  (nuclear, 800, 20s), 8 Iron(tag c:ingots/iron)+1000mB Water->1 Gold
  (nuclear, 1500, 40s), 4 Quartz->1 Ender Pearl (fictional, 1000, 25s),
  8 Lapis->1 Blaze Rod (fictional, 900, 20s); 16x16 8 Gold(tag)->1
  Netherite Scrap (fictional, 3000, 60s, enabled:false in JSON, server
  config `enableNetheriteRecipe` default false); crafting 9 Fragments
  -> Diamond. No invented waste quantities; temperature/pressure
  reserved fields.
- **Recipe selection**: GUI button cycles valid recipes for the current
  input (all enabled when empty, for pre-selection), showing ring
  requirement + FE/t. JEI "+" transfer moves ingredients and sets the
  target recipe. Selection persists in NBT across saves; the
  client->server packet is re-validated server-side (controller exists,
  player in range, recipe exists + enabled). Multiple recipes sharing
  an input never auto-start; only the selected recipe processes.
- **Processing**: server-authoritative from the server recipe manager.
  Larger rings run smaller-ring recipes; too-small ring never runs.
  Transactional consume-once with consumed snapshot (exact items +
  fluid) in NBT; output/waste fit, energy and fluid checked before
  start; pause on output-full / insufficient energy; exactly-once
  output. Datapack reload removing the selected recipe clears the
  selection safely; removing the active recipe refunds consumed inputs.
  Controller break refunds the snapshot (carried from 0.3.1, now exact).
- **Compatibility**: tag inputs (c:ingots/copper, c:ingots/iron,
  c:ingots/gold) for modpack unification, datapack add/override/disable,
  no Almost Unified or other hard dependency. JEI category shows
  category, FE total + FE/t, time, ring, fluid; catalysts unchanged.

## Changed/new files
build.gradle + neoforge.mods.toml (0.5.0), AtomicForge.java (payload +
server config + level-aware validInput), AtomicForgeConfig.java (server
spec), registry/ModRegistries.java (recipe type/serializer),
recipe/TransmutationRecipe.java (new), recipe/RecipeCatalog.java (new),
recipe/AcceleratorRecipe.java (removed, replaced by datapack recipes),
network/SelectRecipePayload.java (new),
blockentity/AcceleratorControllerBlockEntity.java (selection, datapack
processing, snapshot refund), menu/AcceleratorMenu.java,
client/AcceleratorScreen.java (selection button),
compat/jei/TransmutationCategory.java (RecipeHolder),
compat/jei/TransmutationTransferHandler.java (new),
compat/jei/AtomicForgeJeiPlugin.java, machine/GuiEncoding.java (24),
data/atomicforge/recipe/*.json (9 transmutation + fragment crafting),
lang, tests Phase3/4 updated + Phase5RecipeTest (new), README, reports.

## Known limitations
- Not boot-tested by builder; in-game checklist in TESTING-REPORT.md.
- Temperature/pressure fields reserved, not enforced.
- Waste only when a datapack defines it; no default waste.
- Stored FE / sub-1000mB fluid lost on controller break (carried).

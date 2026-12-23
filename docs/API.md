# Atomic Core API

Packages:
- `api` - PressureState, TemperatureState, RecipeProgress, MachineStatus (pure logic, unit-tested)
- `multiblock` - PatternGrid (layers of char rows, 'C' = controller), MultiblockDefinition (char -> role + block matcher, validate(level,pos)), ComponentRole
- `machine` - MachineState (FE + input/output FluidTanks + pressure + temperature + status, NBT, sync hash), MachineRecipe, AbstractMachineBlockEntity (controller base: revalidation, change-only sync, ContainerData), AbstractComponentBlockEntity (delegates to controller's shared state), AtomicEnergyStorage
- `client` - GuiHelpers (panel/gauge/progress bar/text), AnimationHelpers (orbit/pulse/heat-glow math). Client-only; never load on a server.
- `example` - complete working example machine using all of the above.

## Minimal usage

1. Define a PatternGrid and a MultiblockDefinition mapping chars to
   blocks/roles.
2. Extend AbstractMachineBlockEntity with a MachineState sized for
   your machine; implement definition() and machineTick().
3. Extend AbstractComponentBlockEntity for structure parts/ports;
   register FE/fluid/item capabilities on components delegating to
   `be.controller()` so every part shares the controller state.
4. Recipes: MachineRecipe + RecipeProgress. Consume inputs once at
   start; each tick check recipe.conditionsMet(state), pause the
   progress if false, resume when true.
5. GUI: read the ContainerData (energy, pressure, temperature,
   progress %, fluid, formed, status) and draw with GuiHelpers.

Sync: server authoritative. AbstractMachineBlockEntity sends a block
update only when the state hash changes; GUIs use ContainerData.

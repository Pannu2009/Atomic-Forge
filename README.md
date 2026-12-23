# Atomic Forge

Steam-powered particle accelerator for Minecraft 1.21.1 (NeoForge).
Change elements. Forge diamonds. Handle the waste.

Version rule: every build +0.0.1, ten builds = 0.1.0, a hundred = 1.0.0.

## v0.0.1

- Steam Boiler: coal/charcoal + water bucket -> steam
- Steam Pipe: moves steam boiler -> accelerator
- Accelerator Controller + Coils: build a square coil ring around the
  controller. Smallest 7x7, bigger rings (9/11/13/15) run faster.
  Design cap 16x16.
- Test recipe: 8 coal + 1 cold water bucket + 4000 steam -> 1 diamond
  + 1 radioactive waste
- Chiller: ice + water bucket -> cold water bucket (also craftable)
- Radioactive Waste Bin: storage for waste, no radiation damage
- Input Port / Output Port: automation in and out
- Atomic Wrench: right-click a machine to cycle its side/mode

## Quick start

1. Boiler next to steam pipes, pipes to the controller.
2. Coil ring flat on the ground, controller in the centre, same height.
3. Feed boiler coal + water. Feed controller 8 coal + cold water.
4. Wait. Diamond + waste come out. Bin the waste.

Build: `./gradlew build` (Java 21). Jar in `build/libs/`.
Requires Patchouli (guide book). Craft the guide: book + copper ingot.
Not boot-tested yet.

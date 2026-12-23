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
2. Core in the centre, coil ring flat around it, controller outside touching a side coil.
3. Feed boiler coal + water. Feed controller 8 coal + cold water.
4. Wait. Diamond + waste come out. Bin the waste.

Build: `./gradlew build` (Java 21). Jar in `build/libs/`.
Requires Patchouli (guide book). Craft the guide: book + copper ingot.
Not boot-tested yet.

## v0.0.2 water system
- Water 20C (1000mb/bucket), Cold Water 4C for 7x7-9x9 rings, Ice Water -15C for 11x11-16x16, Scalding Water 85C output.
- Chiller catalyst: snowball 1000mb/4s + small steam; ice block cools 5 buckets at 2s each; packed ice 10; blue ice 5 buckets ice water; crushed ice 250mb/1.2s.
- Ice Crusher: ice=24 crushed, packed=48, blue=96 (2s). Crushed route gives 6000mb per ice vs 5000mb direct.
- Cooling Tank 10,000mb, +10,000mb per Tank Upgrade (max 50,000mb). Fluid Output Port drains scalding water to buckets.

## v0.0.5
- Patchouli Ring Blueprint: visualize pages for every ring 7x7 to 16x16
  (page 2 = 7x7, then 8x8 ... 16x16). Even rings now work in game too:
  controller one block off centre, as the blueprint shows.
- New block look from Chahat's texture pack + design sheet: boiler
  furnace + chimney, controller atom screen, coil copper rings in a
  frame, chiller snowflake + fan top, crusher hopper, cooling tank
  glass blue core, glowing ports, blue wrench.
- Pipez optional: item pipes feed machines/ports, fluid pipes move
  water / cold / ice / scalding water. Steam stays in the Steam Pipe.
- Jade optional: look at a machine for steam, coolant, progress, ring.
- Mekanism hookup planned later.

## v0.0.6
- New clean machine GUI: side tank gauges, labelled slots, progress
  arrow, inventory below. No text overlap. Controller GUI is info
  only (no inventory) - feed it through ring ports / pipes.
- Ring forms into one structure: coils join with glowing beam arms,
  corners turn, core lights a beam column. Incomplete = separate.
- Accelerator Core in the centre; controller outside beside the ring.
- Input/Output/Fluid ports can sit in ring sides (corners stay coil).
  Max ports = ring size - 5 (7x7: 2, 16x16: 11). Ring ports feed and
  drain the controller across the ring.
- Transmutation recipes: coal->diamond, copper->iron, sugar->redstone,
  quartz->amethyst, iron->gold (9x9+), diamond->emerald and
  gold->netherite scrap (11x11+). JEI optional category shows steam,
  coolant, time and ring size.
- Wrench: rotate (side click), configure side (top click), form/un-form
  ring (click ring), sneak-click dismantle keeping contents stored.
- Bucket icons redrawn: cold blue, ice pale, scalding orange.
- Water Pump: beside water = endless supply, feeds Boiler/Chiller/
  Cooling Tank, bucket slot, Pipez can drain it. Uses 5 FE/t.
- Heat Generator: adjacent lava 20 FE/t, lava bucket 80 FE/t
  (20,000 FE), 100k storage. FE Cable moves power; Pipez/Mekanism
  energy pipes connect through the FE capability.
- Blueprint HUD near a core (wrench/book in hand, within 32 blocks),
  perimeter count fixed (16x16 = 60 perimeter, 62 total).

## v0.0.7 (build 18 - shared machine system audit)
- Capability roles for every machine: pipes insert only into input
  slots, extract only from output slots / empty buckets, fill only
  input tanks, drain only output tanks (drain returns the output
  fluid first). FE: generator only gives, pump only takes, cable both.
- Steam is a real fluid now, so Pipez/Mekanism fluid pipes can move
  steam. Steam Pipe modes fixed: input-only = entry pipe, output-only
  = exit pipe, auto = both; pipe runs equalise downhill.
- Ports anywhere on ring sides, many at once: every non-corner side
  block can be a port (7x7 up to 20, 16x16 up to 56). Input Port also
  takes coolant fluid in; Output Port also gives scalding water out.
- Sync fixes: tanks mark dirty on capability transfers, GUI data
  syncs every value to the client, block entities sync to clients,
  Jade tooltip shows actual stored steam/fluids/FE/ring/ports/mode.
- Wrench side config now honoured by pipes and neighbouring machines.
- Jobs pause instead of resetting when blocked (paid steam/coolant/
  water is not lost). Heat Generator no longer eats a lava bucket
  while its FE storage is full.

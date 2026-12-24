# Atomic Forge 0.6.0 — Phase 6: 3D Accelerator Build Report

Ajay accepted the 7x7x5 hologram direction; diagrams approved and
implemented for all tiers. Also includes 0.5.1 (released separately as
atomicforge-14): "+" recipe list GUI + ring validation status.
Minecraft 1.21.1, NeoForge 21.1.268, Java 21, Atomic Core 1.0.0
separate, unchanged. Previous releases/Core preserved. All 10 recipes
unchanged. No boiler/steam/pump.

## 3D multiblock (docs/PHASE6-DIAGRAMS.md)
- Experimental 7x7x5 (145 blocks), Industrial 11x11x7 (361),
  Advanced 16x16x9 (736). Complete outside bounds validated server-side.
- Layer 1 full Structural Frame floor; middle layers frame corner
  pillars + coil/port perimeter walls + empty chamber; top layer frame
  perimeter ring, chamber open. Controller front-centre middle layer
  (16x16 either centre cell), facing outward.
- Ports replace any non-corner perimeter cell on any middle layer.
- Largest-first validation: smaller structure never qualifies as larger.
- Linking, claim protection, orphan unlink, capability invalidation,
  chunk-unload preservation carried over. Flat-ring structures from
  0.5.x no longer form (rebuild to 3D).

## Hologram + textures (vision image direction)
- Hologram orb renderer: translucent cyan sphere + orange core + two
  rotating orbit rings in chamber centre when formed; brighter/pulsing
  while processing. Cheap geometry, no particles.
- Heavy Structural Frame texture: thick bevel rim, rivets, cross brace,
  orange hazard ticks, cyan channels (formed = glowing).
- Detailed coils: concentric copper/cyan rings + core (front), copper
  bands (side). Formed coils animated: 4-frame strips + .mcmeta
  (front arcs rotate/core pulses, side energy pulse travels).
- Generator: tools/gen_phase6_textures.py. GUI shows 7x7x5 etc.

## Verification
GitHub Actions clean build + JUnit (TESTING-REPORT.md). Jar: modId
atomicforge 0.6.0, zero Atomic Core classes. NOT boot-tested by builder.

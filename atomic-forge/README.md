# Atomic Forge

Standalone NeoForge 1.21.1 technology mod built on Atomic Core 1.0.0
(separate required jar, never bundled).

Phase 2: Particle Accelerator multiblock foundation.
- Sizes: 7x7 Experimental, 11x11 Industrial, 16x16 Advanced (full outside footprint)
- Controller sits on the ring perimeter, front facing out, ring behind it
- Corners: Structural Frame. Other perimeter cells: Accelerator Coil, or any
  port (Energy / Item Input / Item Output / Fluid Input / Fluid Output),
  anywhere, multiple ports allowed
- Interior: empty central chamber (future animated energy orb)
- Formed structure links every component to the controller's shared
  Atomic Core state (energy, pressure, temperature, fluids, status)
- Right-click controller (or any linked component) for the info GUI

Not yet: transmutation recipes, processing, boiler, coolant, waste, animation.
Build: GitHub Actions `atomic-forge.yml` (builds Atomic Core first into libs/).

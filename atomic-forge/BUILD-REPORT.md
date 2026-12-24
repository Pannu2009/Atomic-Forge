# Atomic Forge 0.6.1 — Vision Textures Build Report

Every block and item texture regenerated to match the accepted hologram
vision image (repo root `docs/design/atomic-forge-vision.png`): near-black
blue-graphite casing, bright cyan energy inlay / crystal, small orange
accents. No gameplay, recipe, multiblock or Atomic Core changes.

## What changed
- New generator `tools/gen_vision_textures.py` — single source for the
  whole set (32x32; animated coil strips 32x128, 4 frames, frametime 3).
  Labelled preview sheet: `docs/textures-preview.png`.
- Structural Frame: heavy riveted graphite, diagonal braces, cyan inlay
  channels to all four edges, orange hazard ticks; formed = lit channels
  + glowing hub, now on **all faces** (0.6.0 only lit the north face).
- Accelerator Coil: cyan crystal glass with lattice grid, concentric
  energy rings, rotating nodes + pulsing core (animated when formed);
  side = crystal columns with travelling energy pulse (animated).
  Copper bands from 0.6.0 removed — vision coil is cyan crystal.
- Controller: cyan waveform screen with grid + orb icon, status bar,
  orange buttons, status light; formed = brighter waveform/bar.
- Machine casing / port side: graphite vents + cyan strip light;
  NEW formed variants (`machine_casing_formed`, `port_side_formed`)
  wired into formed controller/port models.
- Ports (energy / fluid in / fluid out / item in / item out): recessed
  socket ring, distinct glyph (bolt / droplet / arrow), cyan = input,
  orange = output, formed = glowing ring nodes.
- Creative Energy Injector: bolt-in-ring front, vented sides, ring-core
  top; NEW active side/top variants wired into the active model.
- Diamond Fragment item: faceted cyan crystal shard.
- Version 0.6.0 -> 0.6.1 (`build.gradle`, `neoforge.mods.toml`).

## Verification (pre-push)
- All model texture references resolve to existing PNGs (script check).
- All textures 32x32 except the two animated coil strips (32x128).
- CI build + JUnit + no-bundled-Atomic-Core check: see Actions run for
  this release. NOT boot-tested by builder.

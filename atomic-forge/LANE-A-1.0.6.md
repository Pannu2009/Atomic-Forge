# Lane A — 1.0.6 textures/models (from 1.0.5 copy)

Source previews: `your_files/atomic-forge-texture-previews-2026-12-24/lane1` … `lane5`
(the task's `lane1-5` path does not exist; lanes are separate folders).
Installer (rerunnable): `tools/install_laneA_1_0_6_textures.py`.
No push/release. Version strings left at 1.0.5 for integration. Registry IDs unchanged.
Blockstates and item models unchanged (machine item models already parent the block
models, so they pick up the new geometry; pipe item models already use the pipe textures).

## Installed
- lane1: `item/diamond_fragment`, `item/{cold,ice,scalding}_water_bucket` (32×32, vanilla-style buckets).
- lane5: `item/pipe_wrench`, `item/{basic,improved,advanced,ultimate,infinity}_pipe_upgrade`.
- lane4: `block/pipe/{item,fluid,energy,universal}` + per-type `{kind}_nozzle`;
  the four `models/block/{kind}_pipe_extract.json` now point `"n"` at the per-type
  nozzle (old shared `block/pipe/nozzle.png` kept, now unreferenced).
- lane2: `block/{chiller,boiler}_{front,side,top}` (32×32).
- lane3: `block/{lava_heat_generator,water_pump}_{front,side,top}` (32×32).

## Modelled machines (original, Mekanism-style chassis)
`models/block/{chiller,boiler,lava_heat_generator,water_pump}.json` rewritten from
plain cubes to element models: plinth, inset body, corner pillars, top rim slab,
plus per machine — chiller: raised fan panel, east/west coil rails, 4 top port cubes;
boiler: raised tank panel, side pipes + valve wheel, chimney flange/stack, 2 top ports;
heat generator: front grate bars (3 vertical + 2 horizontal), recessed top core with
rim frame + cross grate; water pump: raised rotor panel, east octagonal pipe port,
top octagonal port. All elements stay inside 0–16 (preview ports that poked past the
block were shrunk flush, per lane3 README option). Faces omit UV so Minecraft auto-UV
keeps protruding parts aligned with the approved face art; explicit UV only on port
end caps / chimney top. Side texture repeats on south/east/west as before, so the
pump's modelled east port has drawn-only counterparts on the other sides.

## Animation (.png.mcmeta vertical frame strips)
Preview GIFs are isometric renders, not face frames, so strips were derived from the
approved 32×32 faces in the installer:
- `chiller_front`: 8 frames, frametime 2 — 5-blade fan redrawn rotating one blade pitch/loop.
- `boiler_front`: 8 frames, frametime 3 — bubbles rising in the tank window.
- `lava_heat_generator_{front,side,top}`: 8 frames, frametime 3, interpolate — cyan pulse.
- `water_pump_front`: 12 frames, frametime 2 — 6-blade rotor rotating one blade pitch/loop.
- `pipe/{item,fluid,energy,universal}`: 8 frames, frametime 3, interpolate — subtle
  global band brightness pulse. A travelling flow pulse (lane4 GIF) needs per-block
  phase, i.e. a code overlay like CoilPulse; not done in this lane (textures/models only).

## Checks
- All JSON + .mcmeta under `src/main/resources` parse.
- Changed-model texture refs exist; element bounds within 0–16; rotation angles legal (45°).
- No orange pixels in any changed texture (pixel scan); no arrows in installed art.
- Animated strips: height = frames × 32; fan/rotor frames all distinct.
- Not compiled/booted (no local Gradle per workspace notes; CI/Ajay boot test pending).

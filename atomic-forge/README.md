# Atomic Forge

Standalone NeoForge 1.21.1 technology mod built on Atomic Core 1.0.0
(separate required jar, never bundled).

0.6.1: all block/item textures regenerated to the hologram vision (graphite/cyan/orange, animated cyan crystal coils). Preview: docs/textures-preview.png, generator: tools/gen_vision_textures.py.
0.6.1: vision textures (graphite/cyan, no orange, no port arrows), 7x7x5 with exactly ONE coil layer on the frame floor (11x11x7: two coil layers, 16x16x9: three), frame corner pillars + top ring, open sides, hologram orb at mid-height, animated formed coils. Diagrams: docs/PHASE6-DIAGRAMS.md.
Phase 4: energy + processing, Creative Energy Injector. No steam.
Particle Accelerator 3D multiblock: Experimental 7x7x5, Industrial 11x11x7, Advanced 16x16x9. Controller front-centre on the middle layer, frame floor, coil/port walls, frame top ring, empty chamber with hologram orb when formed.
- Controller on the ring perimeter, front facing out, ring behind it
- Corners: Structural Frame. Other perimeter cells: Coil or any port
  (Energy / Item Input / Item Output / Fluid Input / Fluid Output),
  anywhere, multiple ports allowed
- Interior: empty central chamber (future animated energy orb)
- Formed structure links every component to the controller's shared
  Atomic Core state (energy, pressure, temperature, fluids, status)

## Transmutation recipes (datapack)

Recipes are datapack JSON, type `atomicforge:transmutation`, in
`data/<namespace>/recipe/`. Modpacks can add, override or disable them.
Outputs are fixed quantities; there is no percentage-based output.

```json
{
  "type": "atomicforge:transmutation",
  "category": "chemical",
  "input": { "tag": "c:ingots/copper", "count": 4 },
  "output": { "id": "minecraft:redstone", "count": 4 },
  "energy_per_tick": 200,
  "duration_ticks": 160,
  "min_ring": 7,
  "fluid_input": { "fluid": "minecraft:water", "amount": 1000 },
  "temperature": null,
  "pressure": null,
  "waste": null,
  "enabled": true
}
```

- `category`: `structural` | `chemical` | `nuclear` | `fictional`
- `input`: exactly one of `tag` / `item`, plus `count`
- `fluid_input`, `temperature`, `pressure`, `waste`, `enabled` optional.
  Waste, when defined, is a fixed item output. Temperature/pressure are
  reserved for future phases (parsed + validated, not enforced yet).
- `min_ring`: 7, 11 or 16. Larger rings can run smaller-ring recipes.
- Invalid recipes are rejected with readable log errors.

Approved catalogue: 7x7 Coal->Diamond Fragment, Copper->Redstone,
Copper->Prismarine Shard, Quartz->Glowstone Dust; 11x11 Copper->Iron,
Iron+1000mB Water->Gold, Quartz->Ender Pearl, Lapis->Blaze Rod;
16x16 Gold->Netherite Scrap (disabled by default; server config
`enableNetheriteRecipe`); crafting 9 Diamond Fragments -> Diamond.

Recipe selection: GUI button cycles valid recipes for the current input;
JEI "+" sets the target. Selection persists across saves and is always
re-validated server-side. No recipe auto-starts when several share an
input — the player picks.

Not yet: boiler/steam, pump, coolant, 3D ring layout, animation.
Build: GitHub Actions `atomic-forge.yml` (builds Atomic Core first into libs/).

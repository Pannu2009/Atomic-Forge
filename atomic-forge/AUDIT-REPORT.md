# Atomic Forge 0.6.1 — Audit Report (texture pass)

| Item | Finding / spec | Confirmed | Files changed | Fix / status | Test |
|---|---|---|---|---|---|
| Coil look | 0.6.0 coil was copper/orange bands; vision coil is cyan crystal | Yes, vs vision image | `tools/gen_vision_textures.py`, coil PNGs + mcmeta | Cyan crystal lattice, rings, animated nodes/pulse | PASS script / NOT TESTED in-game |
| Frame formed faces | Only north face used formed texture | Yes, model JSON | `structural_frame_formed.json` model | All faces formed | PASS script |
| Controller/port sides | Formed models reused unformed casing/port_side | Yes, model JSON | new `machine_casing_formed`, `port_side_formed` + 6 models | Lit formed sides | PASS script |
| Injector active | Only front changed when active | Yes, model JSON | new side/top active PNGs + active model | Active sides/top | PASS script |
| Port glyphs | Plain squares/arrows, weak identity | Yes, preview | 10 port PNGs | Socket ring + bolt/droplet/arrow, cyan in / orange out | PASS preview |
| Fragment | Flat diamond icon | Yes, preview | `diamond_fragment.png` | Faceted cyan shard | PASS preview |
| Gameplay | No logic changes intended | n/a | none in `src/main/java` | Textures/models/version only | CI JUnit |

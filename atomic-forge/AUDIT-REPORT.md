# Atomic Forge 0.6.1 — Audit Report

| Item | Finding | Fix | Test |
|---|---|---|---|
| Orange in formed textures | Confirmed, Ajay rejected | Orange removed from all textures + orb core | PASS pixel scan, runtime NOT TESTED |
| Arrows on item/fluid ports | Confirmed, Ajay rejected | Filled/hollow cube & droplet glyphs; energy bolt kept | PASS preview, runtime NOT TESTED |
| Coil walls 3 layers vs vision 1 layer | Confirmed mismatch | 7x7 one coil layer on frame floor; 11 two, 16 three; pillars/top ring/open sides | PASS JUnit counts, runtime NOT TESTED |
| Orb at controller layer | Would sit in coil ring after layout change | Orb floats at structure mid-height | NOT TESTED runtime |
| Recipes | All 10 planned verified present, exact values | No change | PASS |
| Atomic Core | Untouched, not bundled | No change | PASS jar check in CI |

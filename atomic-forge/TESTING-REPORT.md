# Atomic Forge 0.5.1 — Testing Report

Automated (CI JUnit): PASS — ring gate matrix 7/11/16 (smaller never
runs higher, larger runs smaller), Ring Too Small status label/code,
Phase 5 catalogue exact (10 recipes unchanged), Phase 2/3/4 regression.

Runtime: NOT TESTED by builder. In-game checklist for Ajay:
1. Boot Core 1.0.0 + Forge 0.5.1 (+JEI). Form 7x7.
2. Copper in input: "+" appears beside input; click, list shows
   Redstone / Prismarine (+ Iron 11x11). Pick one, feed FE, collect.
3. Coal in input: no "+" (single recipe), auto-selected, runs.
4. Select Copper->Iron on 7x7: status "Unavailable: Ring Too Small",
   nothing consumed. Same on 11x11 runs.
5. JEI "+" transfer still sets target. Reload world: selection kept.
6. Review docs/PHASE6-DIAGRAMS.md + phase6-3d-diagrams.png and approve
   or change 3D layouts before Phase 6 implementation.

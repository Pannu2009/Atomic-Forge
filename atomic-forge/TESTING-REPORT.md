# Atomic Forge 0.6.0 — Testing Report

Automated (CI JUnit): PASS — 3D layout counts exact per diagrams
(85F/59C/145, 181F/179C/361, 344F/391C/736), heights 5/7/9, controller
middle layer, floor/top/chamber kinds, ring gate matrix, 10-recipe
catalogue exact, Phase 2/3/4/5 regression.

Runtime: NOT TESTED by builder. In-game checklist for Ajay:
1. Boot Core 1.0.0 + Forge 0.6.0 (+JEI).
2. Build 7x7x5 per docs/PHASE6-DIAGRAMS.md (controller middle layer
   front centre). Forms? Hologram orb in chamber? Coils animate?
3. Copper in: "+" list, pick Redstone, injector on Energy Port, run.
   Orb pulses brighter while processing.
4. Break one wall coil: unforms, orb gone, nothing lost. Replace: reforms.
5. 11x11x7 iron+water->gold; 7x7 Copper->Iron shows Ring Too Small.
6. Screenshot vs vision image: frame heavy enough? coil detail?

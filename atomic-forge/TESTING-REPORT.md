# Atomic Forge 0.4.0 — Testing Report

Automated = JUnit logic tests in CI + clean Gradle build.
In-game = actual Minecraft runtime. Builder did NOT boot Minecraft;
runtime items are NOT TESTED, never claimed working.

## Automated (CI)
| Test | Result |
|---|---|
| Clean Gradle build (Core built first, Forge build+test) | see release run |
| Recipe validation (all 6 validate(), low-tier present, bulk-first) | PASS (logic) |
| Energy consumption / never negative | PASS (logic) |
| Insufficient-energy pause decision | PASS (logic) |
| Resume after energy returns (same progress) | PASS (logic) |
| Output-full pause decision | PASS (logic) |
| Input consumption shape / output fit / duplicate prevention shape | PASS (logic) |
| Creative Injector restrictions (creative-placed + enabled only) | PASS (logic) |
| Injector rates cycle/clamp/push cap | PASS (logic) |
| Status detail labels/codes | PASS (logic) |
| Phase 2 layout + Phase 3 logic regression | PASS (logic) |
| Save/load processing progress (NBT activeRecipe+progressTicks) | NOT TESTED runtime (code from Phase 3, unchanged) |
| Jar contains no Atomic Core classes | checked in CI step |

## In-game checklist for Ajay (all NOT TESTED by builder)
1. Boot Core 1.0.0 + Forge 0.4.0 (+JEI, +Majium optional). No missing-texture purple/black; injector + diamond fragment in Atomic Forge tab.
2. Form 7x7 (frame corners, coils, controller south centre facing out, ports anywhere). GUI: FORMED, Idle/Ready.
3. Place Creative Energy Injector beside Energy Port (creative). It lights active; GUI energy climbs. Right-click toggles off/on (energy stops/starts), sneak-click cycles FE/t shown in action bar.
4. Survival: right-click injector = creative-only message; place injector in survival (give command) = never generates.
5. Put 1 iron ingot in input: recipe iron_to_gold_nugget, Processing, 200 FE/t, gold nugget out in ~5s.
6. Put 4 coal: diamond fragment out; craft 9 fragments = diamond. Put 8 coal: bulk diamond recipe wins.
7. Mid-recipe toggle injector off / drain energy: Paused: Insufficient Energy, progress frozen; power back = resumes, finishes once.
8. Fill both output slots with dirt, run recipe: Paused: Output Full, nothing deleted; clear space = completes.
9. Break a coil mid-recipe: Invalid Structure, pause; replace: resumes. Break controller mid-recipe: inputs drop back.
10. JEI: U on controller/coil, R on iron ingot / gold nugget / coal: all 6 recipes with FE, FE/t, time, ring.
11. Shift-click ingredients in, outputs out; running ingredient cannot be taken from input slot.
12. Save/quit/reload mid-recipe: progress kept, output exactly once.

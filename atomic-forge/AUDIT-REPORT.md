# Atomic Forge 0.4.0 — Audit Report (bug-by-bug)

Format per Ajay/Chahat requirement: original finding, confirmed?,
files changed, fix, test result PASS / FAIL / NOT TESTED.
"Confirmed" = faulty code path present by inspection; runtime repro
only where Ajay tested in-game (7x7 formation Phase 2/3).

## Claude Phase 2/3 audit carry-over (fixed in 0.3.1, preserved in 0.4.0)
| # | Finding | Confirmed | Files | Fix | Test |
|---|---|---|---|---|---|
| B1 | Stale port capabilities after unform/removal | Yes | PortHandlers, AtomicForge, controller BE, component block | Per-transfer formed re-check + invalidateCapabilities on form/unform/orphan/removal | NOT TESTED runtime, CI PASS |
| B2 | Controller break destroys inventory + consumed inputs | Yes | AcceleratorControllerBlock, controller BE | Drop inventory, refund active inputs, water buckets, unlink/unlight, once-only | NOT TESTED runtime, CI PASS |
| B3 | GUI port counts / match % zero | Yes | AcceleratorMenu, controller BE | SimpleContainerData client cache + update tag counts | NOT TESTED runtime, CI PASS |
| B4 | Orphaned components after controller removal | Yes | Membership (new), controller BE | Membership diff unlink/unlight/invalidate; orphan links cleared | PASS logic, runtime NOT TESTED |
| B5 | Transfers not marked for saving | Yes | PortHandlers, controller BE | onChange -> setChanged on real transfers | NOT TESTED runtime, CI PASS |
| B6 | Controller bypasses port direction rules | Yes | AtomicForge, PortHandlers | Direction-restricted formed-only controller caps | NOT TESTED runtime, CI PASS |
| B7 | GUI never closes | Yes | AcceleratorMenu | stillValid block + range check | NOT TESTED runtime, CI PASS |
| B8 | Same-tick replacement keeps unformed visuals | Yes | controller BE | Visuals reconciled every revalidation | NOT TESTED runtime, CI PASS |
| B9 | Redundant update packets | Yes | controller BE | Structural immediate, else quantised max 1/10 ticks | NOT TESTED runtime, CI PASS |
| — | Input jam (wrong ingredients stuck) | Yes | PortHandlers, AcceleratorMenu, AcceleratorScreen | Input port extraction + GUI slots/shift-click | NOT TESTED runtime, CI PASS |
| — | Progress bar overflow / fluid text overflow | Yes | AcceleratorScreen | 248 panel, bar inside, compact fluid lines | PASS layout arithmetic |

## Phase 4 spec items
| Item | Confirmed/needed | Files | Implementation | Test |
|---|---|---|---|---|
| No steam dependency | Spec | — | No boiler/steam/pressure gate added; FE only | PASS by inspection |
| Creative Injector creative-only | Spec | CreativeEnergyInjectorBlock/BE, InjectorLogic | Creative placement flag + creative-only interaction, no recipe | PASS logic, runtime NOT TESTED |
| Injector through Energy Port, no bypass | Spec | Injector BE | Push via neighbour capability, no own capability, rate-capped total | PASS logic, runtime NOT TESTED |
| Energy pause/resume, no loss/dupe | Spec | ProcessingLogic, controller BE | decide() pause states, progress+inputs kept, exactly-once completion | PASS logic, runtime NOT TESTED |
| JEI recipes visible | Spec (Phase 3 JEI missing) | compat/jei/*, lang, mods.toml | Optional JEI category, 6 recipes, catalysts | NOT TESTED in-game, CI compile |
| GUI status values | Spec | AcceleratorScreen, controller BE, GuiEncoding | Detail enum + colour dot + FE/t | PASS logic, runtime NOT TESTED |
| Ingredient lock while processing | Spec | AcceleratorMenu, controller BE | mayPickup blocked for active input item | NOT TESTED runtime |
| Injector textures/models active/inactive | Spec §11 | assets + tools/gen_phase4_textures.py | Graphite/cyan/orange 32x32, facing+active blockstate | NOT TESTED in-game (no purple/black check yet) |

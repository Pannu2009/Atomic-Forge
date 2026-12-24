# Atomic Forge 0.5.1 — Audit Report (bug-by-bug)

Carry-over Claude B1-B9: fixes from 0.3.1 retained unchanged in 0.5.1
(capability invalidation, break refunds, orphan unlink, setChanged,
controller direction rules, visuals, packet throttle, input jam,
progress bar). Runtime status unchanged: NOT TESTED by builder;
Phase 5 in-game testing passed per Ajay/Charger.

| Item | Finding / spec | Confirmed | Files changed (0.5.1) | Fix / status | Test |
|---|---|---|---|---|---|
| GUI selection | Cycle button clunky; want "+" list | Spec | AcceleratorScreen | "+" beside input, list only when multi-recipe, hidden single | CI PASS logic, runtime NOT TESTED |
| Single recipe | Hiding "+" would strand coal etc. | Design gap | Controller BE | Server auto-selects exactly-one recipe; multi never auto | CI PASS, runtime NOT TESTED |
| Ring gate | Smaller ring must never run higher tier | Already gated 0.5.0, status unclear | ProcessingLogic, Controller BE | ringAllows gate pre-consume + "Unavailable: Ring Too Small" | PASS JUnit matrix, runtime NOT TESTED |
| Recipes | Preserve all 10, no rebalance | Spec | none (JSON untouched) | Exact catalogue retained, netherite off default | PASS JUnit exact |
| Phase 6 3D | Diagrams approval before implement | Spec order | docs/PHASE6-DIAGRAMS.md, docs/phase6-3d-diagrams.png | Diagrams only, no 3D code | N/A proposal |

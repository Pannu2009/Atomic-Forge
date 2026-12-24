# Atomic Forge 0.5.0 — Audit Report (bug-by-bug)

Phase 5 is a feature phase; no new Claude audit findings were supplied.
Carry-over status from the 0.3.1 audit (B1-B9) is unchanged by Phase 5
except where noted. "Confirmed" = faulty code path present by inspection.

| Bug | Claude finding | Confirmed | Files changed (0.5.0) | Fix / status | Test |
|---|---|---|---|---|---|
| B1 | Stale port capabilities | Yes (0.3.0) | Controller BE (processing rewrite keeps invalidation) | Fixed 0.3.1, preserved | NOT TESTED runtime |
| B2 | Controller break destroys items | Yes (0.3.0) | Controller BE refund snapshot | Fixed 0.3.1; 0.5.0 refunds exact consumed items/fluid | NOT TESTED runtime |
| B3 | Zero port counts GUI | Yes | Screen/GuiEncoding (24 values) | Fixed 0.3.0/0.3.1, preserved | NOT TESTED runtime |
| B4 | Orphaned components | Yes | — | Fixed 0.3.1, preserved | PASS logic |
| B5 | Changes not marked saving | Yes | Controller BE setChanged on selection/process | Fixed 0.3.1, preserved | NOT TESTED runtime |
| B6 | Controller bypasses port rules | Yes | AtomicForge validInput now datapack-driven | Fixed 0.3.1, preserved | NOT TESTED runtime |
| B7 | GUI never closes | Yes | — | Fixed 0.3.0 | NOT TESTED runtime |
| B8 | Same-tick replacement visuals | Yes | — | Fixed 0.3.1 | NOT TESTED runtime |
| B9 | Redundant update packets | Yes | Sync hash now includes selection | Fixed 0.3.1, preserved | NOT TESTED runtime |
| P5-1 | Recipe choice ambiguity (copper x3) | Design review | Screen button, payload, JEI transfer, controller | Explicit selection only, server-validated, persisted | NOT TESTED runtime |
| P5-2 | Removed recipe after datapack reload | Design review | Controller BE | Selection cleared; active refunded from snapshot | NOT TESTED runtime |

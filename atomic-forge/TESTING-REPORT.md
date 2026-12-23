# Atomic Forge 0.3.0 — Phase 3 Testing Report

Builder has no Minecraft runtime in this environment. Logic/compile tests
run in GitHub Actions CI (./gradlew build incl. JUnit). Runtime items are
honestly marked NOT TESTED until Ajay boots it.

| # | Test | Result |
|---|------|--------|
| 1 | 7x7 forms | PASS (Ajay, Phase 2 in-game; formation code preserved) |
| 2 | All five port types counted | NOT TESTED runtime; PASS logic (PortCounter unit test) + sync fix reviewed |
| 3 | Energy enters/stores | NOT TESTED runtime |
| 4 | Item input accepts valid / rejects invalid | NOT TESTED runtime; PASS logic (valid-input set unit test) |
| 5 | Item output exports | NOT TESTED runtime |
| 6 | Fluid input accepts water | NOT TESTED runtime |
| 7 | Fluid output exports | NOT TESTED runtime |
| 8 | Valid recipe starts | NOT TESTED runtime; PASS logic (recipe definitions unit test) |
| 9 | Energy consumption correct | NOT TESTED runtime |
| 10 | Progress updates | NOT TESTED runtime |
| 11 | Outputs exactly once | NOT TESTED runtime; design: consume-once + persisted active recipe |
| 12 | Full output pauses safely | NOT TESTED runtime; PASS logic (outputFits unit test) |
| 13 | Block removal invalidates safely | NOT TESTED runtime (Phase 2 revalidation preserved) |
| 14 | Reformation restores port counts | NOT TESTED runtime |
| 15 | Chunk unload/reload no dup/loss | NOT TESTED runtime; NBT persistence reviewed |
| - | GUI encoding short-safe (FE/mB) | PASS logic (unit test) |
| - | Layout sizes/ports/rotations | PASS logic (unit tests, CI) |
| - | Clean Gradle build | CI result in release run |

Ajay runtime checklist: form 7x7 with all 5 port types, open GUI counts,
feed FE + 8 coal via ports, watch progress, collect diamond, fill output
and confirm BLOCKED, break/replace a coil and confirm counts.

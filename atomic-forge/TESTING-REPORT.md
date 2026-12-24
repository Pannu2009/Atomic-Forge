# Atomic Forge 0.5.0 — Testing Report

Automated (CI JUnit): Phase5RecipeTest (approved catalogue exact values
in JSON, iron->gold 1000mB water, tag inputs, netherite disabled, no
invented waste, validation readable errors, ring gate), Phase2 layout,
Phase3 port counts/GUI encoding/membership/output-fit, Phase4 injector/
processing decisions/status. Compile + tests run in GitHub Actions.

| # | Acceptance test | Result |
|---|---|---|
| 1 | All approved recipes load (JSON catalogue exact) | PASS (logic) / NOT TESTED runtime |
| 2 | Multiple recipes same input selectable (copper x3) | NOT TESTED runtime |
| 3 | JEI selection sets target | NOT TESTED runtime |
| 4 | 7x7 cannot run 11x11/16x16 recipes | PASS (logic gate) / NOT TESTED runtime |
| 5 | Larger ring runs smaller recipe | PASS (logic gate) / NOT TESTED runtime |
| 6 | Energy consumption matches FE/t | NOT TESTED runtime |
| 7 | Water input 1000mB iron->gold | PASS (JSON) / NOT TESTED runtime |
| 8 | Output-full loses nothing | PASS (logic) / NOT TESTED runtime |
| 9 | Save/reload preserves state + selection | NOT TESTED runtime |
| 10 | Multiplayer server-side processing | NOT TESTED runtime |
| 11 | Invalid datapack recipe readable error | PASS (validation logic) / NOT TESTED runtime |
| 12 | Netherite off by default, config enables | PASS (JSON+config default) / NOT TESTED runtime |
| 13 | Removed selected/active recipe handled safely | NOT TESTED runtime |

In-game checklist for Ajay: boot Core 1.0.0 + Forge 0.5.0 (+JEI), form
7x7, put copper in, cycle Recipe button (Redstone/Prismarine; Iron
needs 11x11), feed FE, collect output; JEI "+" on a recipe sets target;
11x11 iron+water->gold; break controller mid-recipe (inputs refund);
reload world (selection kept).

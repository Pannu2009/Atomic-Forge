# Atomic Forge 0.6.1 — Testing Report

PASS (CI JUnit / local checks):
- 3D counts exact: 7x7x5 85F/19C/105, 11x11x7 181F/71C/253,
  16x16x9 344F/167C/512; coil layers 1/2/3; controller y=1;
  open sides above coils; pillars + top ring.
- All 10 recipes present with exact inputs/outputs/FE/t/duration/ring;
  netherite disabled by default; iron->gold 1000 mB water.
- Texture pixel scan: 0 orange pixels, 30 textures.
- Phase 2/3/4/5/5.1 regression tests.

NOT TESTED (runtime, Ajay to test):
- Boot, building 7x7x5 one-coil-layer structure forming, hologram orb
  position, animated coils in game, copper "+" recipe list, recipe run,
  break coil unforms with no loss, 11x11 iron+water->gold, JEI display,
  save/reload, multiplayer.

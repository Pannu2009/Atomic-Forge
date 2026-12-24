# Atomic Forge 0.6.1 — Build Report

Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Requires Atomic Core 1.0.0
(separate jar, unchanged, not bundled).

## Changes
- Vision textures for every block/item: near-black graphite + bright cyan,
  orange removed completely (pixel scan: 0 orange pixels in all 30
  textures), item/fluid port arrows removed (filled cube/droplet = input,
  hollow = output), energy bolt kept. Formed coils animated (4-frame
  strips + .mcmeta). Generator: tools/gen_vision_textures.py.
- Structure per approved hologram image: frame floor, coil ring layer(s)
  directly on the floor — 7x7x5 exactly ONE coil layer, 11x11x7 two,
  16x16x9 three — frame corner pillars, frame top ring, open sides above
  coils, controller front-centre in first coil layer, ports in coil layers.
  Block counts: 105 / 253 / 512. Flat-ring and 0.6.0 builds no longer form.
- Formed hologram orb floats at structure mid-height: translucent cyan
  sphere, cyan-white core (orange core removed), two rotating orbit rings,
  brighter/pulsing while processing, no particles.
- All 10 approved recipes verified present and unchanged: 4 Coal ->
  Diamond Fragment; 4 Copper -> 4 Redstone; 4 Copper -> 2 Prismarine
  Shards; 4 Quartz -> 2 Glowstone Dust (7x7); 4 Copper -> 2 Iron;
  8 Iron + 1000 mB Water -> Gold; 4 Quartz -> Ender Pearl; 8 Lapis ->
  Blaze Rod (11x11); 8 Gold -> Netherite Scrap (16x16, disabled by
  default, configurable); crafting 9 Diamond Fragments -> Diamond.
  Fixed outputs, no percentages, datapack JSON, JEI integration kept.

## Build
GitHub Actions clean build + JUnit (see TESTING-REPORT.md). Jar verified:
modId atomicforge 0.6.1, zero com/arzh/atomiccore classes.
NOT boot-tested by builder.

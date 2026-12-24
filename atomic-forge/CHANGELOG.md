# Changelog

## 1.0.3
- Smooth hologram loop: accumulated phase with eased idle/running speed (no jump/reset when recipes start/stop), ping-pong scan band, controller screen animation ping-pongs instead of resetting.
- Visual polish: charge rings rise floor->orb, roof beam while running, beam brightens with charge, progress ring/comets cyan-violet (orange removed).
- Better sounds: layered form/unform, recipe charge-up, hum pitch rises with progress, completion chime.
- Connected textures actually connected: Atomic Glass frame only on outer perimeter (per-edge strips) + internal faces culled; formed coil texture tileable with edge-to-edge cyan conduit, formed top/bottom tileable.
- 4 new fixed-output recipes (core 10 unchanged): 8 Redstone -> Lapis (7x7, 35 bar); 4 Gold -> Emerald (11x11, 60 bar); 4 Amethyst Shards -> 2 Echo Shards (11x11, 55 bar); 8 Prismarine Crystals -> Heart of the Sea (16x16, 90 bar).

## 1.0.2
- Claude clean GUI (no Progress/Inventory overlap), updated hologram + chamber particles.
- Pressure is steam only: 100 mB steam = 1 bar, fixed recipe pressure, steam consumed during processing.
- Removed steam pipe, steam turbine and Atomic Wrench. Steam remains a gas for external pipes (Pipez compatible).
- Custom light-grey Atomic Glass (connected texture) required instead of tinted glass; formed coils show connected links.
- Animated controller screen texture.
## 1.0.1
- Tinted glass required on all sides above coils + roof (all tiers); blueprint/Patchouli counts updated (170/442/932).
- Fixed pressure per recipe (20-100 bar), compressor build/consume, idle FE drain, temperature to 100,000C with slowdown above 100C, coolant prevents slowdown.
- Jade status sync fix; all machine GUIs resized/relaid out (controller 248x266, machines 220x214), compact numbers.
- Port textures redrawn: no arrows, no orange. Detailed frame/coil textures. Claude hologram renderer.
- Holding a block places it against structure instead of opening GUI.
- JEI machine category (crusher/chiller/cooling tank/boiler/turbine/pump/lava) so crushed ice recipe shows; transmutation JEI shows pressure.
- Steam bucket item removed (steam is pipe/tank only).
## 1.0.0
- Audit fixes: machine output extraction (pipe pull + machine push), coolant routing/grade/drain, stale recipe selection, output max-stack, JEI transfer on error, menu validity/shift-click locks, payload checks, recipe validation, boiler stored-heat/fuel remainder, pipe oscillation, no free buckets on break, blue-ice yield cap.
## 0.7.1
- GUI overlap fix, orb rings 360, blueprint/Patchouli removed (restored fixed in 1.0.0).
## 0.7.0
- Thermal engineering, steam, blueprint, particles.
## 0.6.1
- Vision textures, 1-coil-layer 7x7, hologram orb.
- Review fixes: Phase-7 machines + Atomic Glass now mineable with pickaxe (dropped nothing before); upgrades refunded on controller break; recipe fluid tank rejects non-water (no permanent jam); Jade pressure syncs steam tank; Patchouli glass/pressure text corrected; ambient hum no longer spams at low speed; swarm fades instead of popping.

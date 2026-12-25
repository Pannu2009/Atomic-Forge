# Changelog

## 1.1.1
- Bug-fix patch: complete shell required (no holes/open walls), strict clear interior, lazy bounded validation candidates, unloaded distant chunks no longer block smaller builds, non-player interior changes revalidate.
- Distinct pipe textures (item cube/green, fluid droplet/blue, energy bolt/yellow, universal combined/violet); machine model see-through gaps fixed.
- Jade duplicate tanks fixed (4 unique controller tanks); fluid validity matches routing; input remainder removable during processing; datapack-reload fluid refund; recipe temperature minimum enforced.
- Lava Heat Generator passive: adjacent lava source sides generate FE without consumption, stacks with tank mode; rates documented consistently.
- Chiller/Cooling Tank progress survives reload; pipe cache invalidates on chunk unload; boiler scalding ratio consistent.
- Coolant is a static cold-water fill inside the chamber only; steam fog clamped inside; hologram cache eviction; GUI labels cleaned (In/Out/Coolant/Steam, Speed x).

## 1.1.0
- Free-size accelerator: width 7-64 (config cap, 128 future max after performance testing), height 5-32, frame on all 12 edges, coils in shell, interior clear, glass optional, ports/controller any wall.
- Speed sqrt(coils/19) min 1x; FE/t base x speed^1.5; coolant 50 mB/s x speed; steam total fixed; pressure fixed per recipe.
- Recipe gates split into min_width + min_coils (7/14, 11/48, 16/80, netherite 16/100); legacy min_ring mapped.
- Incremental tick-spread validation, validation stages + operating preview in GUI, safe pause/revalidate on structure change, coil placement feedback, no chunk force-loading.
- Hologram and coil pulse scale to measured size; advancements become width/coil milestones (same IDs).
- Pipe settings GUI redone clean single-screen (original layout): side chips, settings left, filter grid right; fixes stale redraw.
- Blueprint item and machine upgrades stay removed. No orange.
- Chamber visuals: coolant fills chamber to exact tank fraction (100% = full height); steam fog fills whole chamber, density proportional to pressure (100 bar = thick fog).

## 1.0.6
- Approved textures/models installed: diamond fragment, vanilla-style buckets, modelled chiller/boiler/heat generator/water pump (animated fronts), pipes/wrench/pipe upgrades (animated pipe pulse). No orange/arrows.
- Accelerator Blueprint item removed (Patchouli Visualize remains). Machine Speed/Efficiency/Coolant upgrades removed; installed levels refunded as materials once on load/break. Pipe upgrades stay.
### Hologram/glass/coolant
- Coolant actually lowers temperature: cools toward coolant temperature (cold 4C / ice -15C) instead of warming to a 90/40C floor, works while idle/paused (latched: starts above 30C, stops at coolant temperature, ambient drift cannot restart it; scalding still 1:1, no free loop), removal scales with actual drain (clamped 0.75-2.5x nominal) plus a capped proportional term. Rates documented in CoolingLogic/README.
- Hologram storage effect (client only, ~700 fixed quads max, detail off past 64 blocks): coolant fill/swirl/spirals scaled by tank level, steam wisps + pressure ring scaled by pressure, temperature-driven shell/core colour and intensity. All blends eased, phases from accumulated anim phase (no pop/reset). Coil pulse and GUI untouched.
- Atomic Glass slight-line fix: top/bottom frame strips gated on the face they are drawn on (was always south, drawing internal strips between connected panes), edge-strip planes staggered 0.04-0.08 model units off the base face so strips no longer z-fight the pane or each other at corners. Connected look preserved.
- Controller sync hash now includes coolant/steam levels so hologram storage changes reach clients while idle.
- Runtime NOT TESTED by builder (no JDK in build VM; pure-logic rates verified by simulation, JSON validated).

### Pipes
- Tabbed pipe GUI (per extracting face: Settings / Items / Fluids) with basic 3x3 whitelist/blacklist item and fluid ghost filters, server-authoritative payloads. Empty hand on an extracting side now opens the GUI instead of cycling redstone.
- Pipe audit fixes: scoped (footprint) network cache invalidation instead of global; NONE faces reconnect when a structure forms / capability appears / chunk loads; transactional item/fluid/energy transfers with persisted pending buffer on simulate/execute mismatch (no deletion); wrenching a joint no longer overwrites/traps a neighbour EXTRACT face or its upgrade, settings retained after last extract face removed; round-robin rotates after last served destination; redstone/distribution reset on downgrade instead of running fail-open. See PIPES.md. Runtime NOT TESTED by builder.

## 1.0.5
- Original pipe system stage 1 (Claude, from scratch, Pipez-inspired functionality only, no Pipez code/assets): Item/Fluid/Energy/Universal pipes, Pipe Wrench (connected->extract->off), five upgrade tiers, redstone modes, four distribution modes, original textures/models/recipes, server config atomicforge-pipes-server.toml. Pull-only.
- Orange removed from pipe textures (energy/nozzle/universal recoloured cyan).
- Not in this stage: gas pipe, filters, tabbed GUI, destination tool, copy settings. Runtime NOT TESTED by builder.

## 1.0.4
- Steam-trickle exploit fixed: fixed steam total (pressure x 100 mB) enforced, tick share paid before progress, pauses if unpaid.
- Speed upgrades and bigger tiers (11x11 1.5x, 16x16 2.5x) scale FE/t, steam and coolant rates - faster, not cheaper.
- Performance: recipe catalogue cache, setChanged throttle, recipe-select packet cooldown. Glass/interior break unforms; port handlers invalidate on break/unform; no chunk force-load.
- Advancements: Experimental Ring -> First Transmutation -> Steam Age -> Industrial Ring -> Advanced Ring -> Heart of the Sea.
- Synced travelling coil pulse: perimeter phase so one coil block's end matches the next block's start; stronger while running.
- Almost Unified compatibility (no AU dependency): transmutation recipe codec is lenient about AU's generic input/output rewriting - unknown fields ignored, input tag+item uses the tag, output/waste accept `id` or `item`, missing `count` means 1, unknown category falls back to fictional. Still-malformed recipes load disabled with a log warning instead of throwing/failing the datapack reload, and the netherite server config cannot resurrect a malformed copy. README documents the recommended AU `ignored_recipe_types` config.
- JEI transmutation category shows the exact steam total per recipe (pressure bar x 100 mB) plus coolant per run at the minimum ring/base rate, and fluid input amount where a recipe has one.
- Patchouli guide: new Thermal & Steam section - Boiler, Steam & Pressure; Chiller & Coolant Loop; Tier Comparison.
- KNOWN-ISSUES refreshed: pressure is enforced via steam (stale 1.0.0 note removed), recipe `temperature` field still not enforced, 1.0.4 changes NOT TESTED.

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

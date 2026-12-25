# Atomic Pipes, stage 2 (1.0.6 lane D)

**Not yet compiled against NeoForge or tested in game.** Original
implementation; no Pipez code or assets. Functionality inspired by
the general idea of tiered extraction pipes only.

## Blocks and items
Item, Fluid, Energy and Universal Pipe; Pipe Wrench; Basic, Improved,
Advanced, Ultimate and Infinity Pipe Upgrades.

## Controls
| Action | Result |
|---|---|
| Wrench a side | connected -> extract -> off (pipe-to-pipe: on / off) |
| Empty hand on an extracting side | open the tabbed settings GUI for that side |
| Sneak + wrench an extracting side | distribution mode (Improved+, shortcut) |
| Upgrade on an extracting side | install / swap (the old one is returned) |
| Sneak + empty hand on an extracting side | remove upgrade |

Universal pipes use one upgrade and one set of settings per side for
all resource types.

## GUI and filters
Empty-hand an extracting side. Tabs across the top switch between
that pipe's extracting faces; below them are **Settings**, **Items**
and **Fluids** tabs for the selected face (item/fluid tabs only when
the pipe carries that resource).

- Settings: upgrade tier, redstone mode button (Basic+), distribution
  mode button (Improved+), remove-upgrade button, and a "Holding …"
  line when a destination refused part of a transfer (see below).
- Items / Fluids: whitelist/blacklist toggle plus a 3x3 ghost filter.
  Click a cell with an item on the cursor to set it (fluids: a filled
  container such as a bucket); click with an empty cursor or
  right-click to clear. Ghost entries are not real stacks and cannot
  be taken out. Setting an entry already present moves it.
- An empty filter passes everything in both modes. Matching is by
  registry id only: item/fluid components (enchantments, names, fluid
  data) are ignored. Filters work at every upgrade tier, including
  none. Energy has no filter.
- Everything is server-authoritative: clicks are payloads the server
  re-validates (range, loaded chunk, extracting face, open pipe menu,
  tier/kind gates, carried stack matching the claimed filter entry),
  rate-limited per player. The screen redraws from the synced block
  entity; it never changes state locally.

## Default rates (config: atomicforge-pipes-server.toml)
| Upgrade | Items per move | Fluid mB per move | FE per tick | Ticks between moves |
|---|---|---|---|---|
| none | 4 | 500 | 512 | 20 |
| Basic | 8 | 1,000 | 2,048 | 15 |
| Improved | 16 | 4,000 | 8,192 | 10 |
| Advanced | 32 | 8,000 | 32,768 | 5 |
| Ultimate | 64 | 32,000 | 131,072 | 2 |
| Infinity | 256 | 256,000 | 2,000,000 | 1 |

## Audit fixes in this stage
- **Scoped cache invalidation.** Network searches are no longer
  invalidated by every pipe change in the world. Each change records
  only its dimension and position; a cached network rebuilds only
  when a later change is at or next to its footprint (its pipes,
  targets and frontier). A 100-tick age backstop remains for chunk
  loads and capability-only changes.
- **Sticky NONE reconnect.** A face with nothing to connect to now
  re-checks every 40 ticks while it faces a non-air block or an
  unloaded chunk, so it connects on its own when a structure forms
  and its port gains a capability, or a chunk loads. OFF and EXTRACT
  are player choices and never auto-reconnect.
- **Transactional transfers.** Simulate/execute mismatch no longer
  deletes items, fluid or energy. Fluid transfer no longer uses
  `FluidUtil.tryFluidTransfer` (which ignored how much the
  destination actually accepted); all three resources simulate, take
  exactly what fits, and if execute accepts less — or the source
  hands over something different from its simulation — the remainder
  is offered back to the source and whatever will not go back is held
  in a persisted per-side pending buffer, retried before new
  extraction of that resource (backpressure). Held items drop if the
  pipe is broken; held fluid/energy are lost with the pipe.
- **Extract-face merge/trap.** Wrenching one end of a pipe joint no
  longer overwrites an EXTRACT face on the other end (which trapped
  its upgrade and settings); it refuses and tells you to wrench that
  face. Transit through a joint needs LINK on both ends. The block
  entity is kept while it holds an upgrade, non-default settings, a
  filter or held resources, so removing the last extracting face no
  longer forgets settings or traps an upgrade. Duplicate machine
  faces in one network are de-duplicated (nearest route wins).
- **Round-robin.** Rotation now starts after the last destination
  actually served (stable identity, persisted), instead of a counter
  that skipped/repeated destinations when the target list changed
  size or one operation served several. Within one operation a served
  destination goes to the back of the queue. Distance ties break
  deterministically.
- **Redstone fail-open.** Downgrading or removing an upgrade resets
  redstone/distribution modes the new tier cannot control, at that
  moment, instead of storing them ignored (pipe running open) and
  resurrecting them later. The stored mode always applies in the
  tick (fail-closed); a stored non-default mode can always be cycled
  back to default in the GUI, so it cannot trap the pipe. Old saves
  with unsupported stored modes are reset on load.

## Not in this stage
Gas (Mekanism) pipe, destination configurator, copying settings,
filter by tag/component, more than 9 filter entries per resource.

## Known limits
- Pipes only pull; a machine cannot push into a pipe.
- Fluid filter cannot skip to a second fluid behind a blocked one in
  the same tank; the generic fluid handler only offers its first
  drainable fluid.
- A held (pending) resource pauses new extraction of that resource on
  that side until it is delivered or taken back. If the filter was
  changed to exclude it and the source will not take it back, fix the
  filter or free source space; the GUI Settings tab shows what is held.
- Reconnect polling is every 40 ticks (2 s), so a newly formed
  structure may take up to 2 s to connect. A pipe face set to OFF
  stays off until wrenched, even if a capability appears.
- Retained settings block entities (no extracting face) do not tick.
  Their survival across chunk reload still needs an in-game check.
- Large networks have not been performance tested. The 100-tick cache
  age backstop still rebuilds each extracting side's search about
  every 5 s while it is actively moving resources.


1.1.0 GUI redo: clean single screen, original layout - extracting-side chips on top, settings column left (side, upgrade, redstone, route, remove upgrade, holding), filter panel right (Items/Fluids toggle, whitelist/blacklist, 3x3 ghost grid). No nested tabs, no copied Pipez artwork/code. Server re-validates every action.

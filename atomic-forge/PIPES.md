# Atomic Pipes, stage 1

**Not yet compiled against NeoForge or tested in game.**

## Blocks and items
Item, Fluid, Energy and Universal Pipe; Pipe Wrench; Basic, Improved, Advanced, Ultimate and Infinity Pipe Upgrades.

## Controls
| Action | Result |
|---|---|
| Wrench a side | connected -> extract -> off (pipe-to-pipe: on / off) |
| Sneak + wrench an extracting side | distribution mode (Improved+) |
| Upgrade on an extracting side | install (the old one is returned) |
| Empty hand on an extracting side | redstone mode (Basic+) |
| Sneak + empty hands on an extracting side | remove upgrade |

Universal pipes use one upgrade and one set of settings per side for all resource types.

## Default rates (config: atomicforge-pipes-server.toml)
| Upgrade | Items per move | Fluid mB per move | FE per tick | Ticks between moves |
|---|---|---|---|---|
| none | 4 | 500 | 512 | 20 |
| Basic | 8 | 1,000 | 2,048 | 15 |
| Improved | 16 | 4,000 | 8,192 | 10 |
| Advanced | 32 | 8,000 | 32,768 | 5 |
| Ultimate | 64 | 32,000 | 131,072 | 2 |
| Infinity | 256 | 256,000 | 2,000,000 | 1 |

## Not in this stage
Gas (Mekanism) pipe, filters, GUI with tabs, destination configurator, copying settings.

## Known limits
- Pipes only pull; a machine cannot push into a pipe.
- Removing the last extracting side on a pipe forgets that pipe's redstone and distribution settings.
- Large networks have not been performance tested.

# Atomic Forge design

Standalone tech mod. Late-game automation: a particle accelerator that
changes one element into another. Proton count decides cost.

## Elements (vanilla only)

| Item | Protons | Notes |
|---|---|---|
| Coal / Diamond | Carbon 6 | diamond = carbon under pressure |
| Copper | 29 | |
| Iron | 26 | |
| Gold | 79 | |
| Quartz / Amethyst | Silicon 14 + Oxygen 8 | |
| Emerald | Beryllium 4 + Aluminum 13 + Silicon 14 | |
| Lapis | Sodium 11 + Aluminum 13 + Silicon 14 + Sulfur 16 | |
| Redstone | fictional, assigned 40 | catalyst paths, coal+sugar chemistry |
| Netherite | fictional, assigned 90 | endgame |

Sugar is C12 H22 O11: food items can be chemistry inputs later
(coal + sugar + water -> redstone path).

## Systems

- Steam: boiler burns coal + water. Steam = pressure + power in one.
  Pipes move it. Bigger ring = faster, more steam per run.
- Accelerator ring: square of coils around controller, 7x7 minimum,
  design max 16x16 (v0.0.1 checks odd sizes 7/9/11/13/15).
  Size changes time, steam cost, pressure.
- Cooling: cold water from ice (chiller machine or crafting).
- Waste: every run outputs radioactive waste. No radiation damage;
  player must bin it. Full waste slot stops the machine.
- Wrench configures sides/modes. Input/output ports for automation.
- Upgrades later: speed, efficiency, safety.
- Compat later: common tags so other mods' lead/gold/etc work.
  Lead (82) -> gold (79) is close, so it must cost a lot and take long.

## Roadmap

- v0.0.1 boiler, pipe, ring check, coal->diamond, waste, chiller,
  wrench, ports, GUI
- Next: more element recipes, steam tank, upgrade items, ring particles
  and sound, JEI recipes, FE input option

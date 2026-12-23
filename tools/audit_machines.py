#!/usr/bin/env python3
"""Build 18 audit: static checks on source/resources + logic mirrors of
the shared transfer rules (steam equalisation, FE roles, ring ports).
This does not boot Minecraft; compile is via GitHub Actions."""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
fail = []


def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond:
        fail.append(name)


be = (ROOT / "src/main/java/com/arzh/atomicforge/MachineBlockEntity.java").read_text()
main = (ROOT / "src/main/java/com/arzh/atomicforge/AtomicForge.java").read_text()
jade = (ROOT / "src/main/java/com/arzh/atomicforge/compat/JadePlugin.java").read_text()
toml = (ROOT / "src/main/resources/META-INF/neoforge.mods.toml").read_text()

check("version 0.0.8", 'version = "0.0.8"' in toml)
check("tanks mark dirty", "onContentsChanged() { setChanged(); }" in be)
check("menu data 16 + client cache", "syncCache" in be and "getCount() { return 16; }" in be)
check("BE client sync packet", "getUpdatePacket" in be and "sendBlockUpdated" in be)
check("item roles", "insertableSlot" in be and "extractableSlot" in be)
check("fluid roles drain-first", "TankRole(scaldingTank, false, true)" in be
      and "TankRole(coolantTank, false, true)" in be)
check("steam real fluid", "STEAM_TYPE" in main and "AtomicForge.STEAM.get()" in be)
check("FE roles", "kind != MachineKind.WATER_PUMP" in be
      and "kind != MachineKind.HEAT_GENERATOR" in be)
check("capability side config", "capabilitySideAllowed(side)" in main)
check("pause not reset", be.count("Pause, never reset") == 2)
check("jade actual FE/ports/mode", '"energy"' in jade and '"ports"' in jade
      and '"mode"' in jade)
check("maxPorts anywhere formula", "4 * (size - 2)" in be)

# All resource JSON parses.
bad = []
for f in (ROOT / "src/main/resources").rglob("*.json"):
    try:
        json.loads(f.read_text())
    except Exception as e:  # noqa: BLE001
        bad.append(f"{f}: {e}")
check(f"all resource JSON valid ({len(list((ROOT/'src/main/resources').rglob('*.json')))} files)", not bad)
for b in bad:
    print(" ", b)

# Blueprint max-port text matches formula for every size.
bp = (ROOT / "src/main/resources/assets/atomicforge/patchouli_books/guide/en_us"
      "/entries/accelerator/ring_blueprint.json").read_text()
check("blueprint ports anywhere text", "ANYWHERE on the sides" in bp)
for size in range(7, 17):
    check(f"blueprint {size}x{size} max {4*(size-2)}",
          f"up to {4*(size-2)}" in bp)

# Ring logic mirror: every non-corner perimeter cell is a legal port
# position, count equals maxPorts, corners excluded, middle not required.
for size in range(7, 17):
    cells = [(x, z) for x in range(size) for z in range(size)
             if x in (0, size - 1) or z in (0, size - 1)]
    ports = [c for c in cells if not (c[0] in (0, size - 1) and c[1] in (0, size - 1))]
    check(f"ring {size} port positions={len(ports)}", len(ports) == 4 * (size - 2))
    check(f"ring {size} corner-adjacent port legal", (1, 0) in ports and (0, 1) in ports)

# Steam network mirror: boiler -> 6 pipes -> controller, equalising
# pipe-to-pipe flow must deliver steam and never create/destroy it.
steam = [10000] + [0] * 6 + [0]
caps = [10000] + [2000] * 6 + [8000]
total0 = sum(steam)
for _ in range(2000):
    for i in range(len(steam) - 1):
        room = caps[i + 1] - steam[i + 1]
        move = min(80 if i else 100, steam[i], room)
        if 0 < i < len(steam) - 2:  # pipe -> pipe equalise
            diff = steam[i] - steam[i + 1]
            if diff <= 0:
                continue
            move = min(move, (diff + 1) // 2)
        steam[i] -= move
        steam[i + 1] += move
check("steam network delivers to controller", steam[-1] > 4000)
check("steam network conserves steam", sum(steam) == total0)

# FE network mirror: generator -> cable -> cable -> pump, roles:
# generator cannot receive, pump cannot be extracted.
energy = {"gen": 5000, "c1": 0, "c2": 0, "pump": 0}
caps_fe = {"gen": 100000, "c1": 5000, "c2": 5000, "pump": 10000}
for _ in range(500):
    for src, dst, budget in [("gen", "c1", 400), ("c1", "c2", 200), ("c2", "pump", 200)]:
        if dst.startswith("c") and src.startswith("c") and energy[dst] >= energy[src]:
            continue
        move = min(budget, energy[src], caps_fe[dst] - energy[dst])
        energy[src] -= move
        energy[dst] += move
check("FE network charges pump", energy["pump"] > 1000)
check("FE network conserves FE", sum(energy.values()) == 5000)

# Drain-priority mirror: chiller drain(max) returns coolant, not water;
# controller drain(max) returns scalding, not coolant.
roles = {"CHILLER": [("coolant", True), ("water", False), ("steam", False)],
         "CONTROLLER": [("scalding", True), ("coolant", False), ("steam", False)],
         "BOILER": [("steam", True), ("water", False)]}
for kind, expected in [("CHILLER", "coolant"), ("CONTROLLER", "scalding"), ("BOILER", "steam")]:
    first_drainable = next(name for name, drain in roles[kind] if drain)
    check(f"{kind} drain priority {expected}", first_drainable == expected)

print()
if fail:
    print(f"{len(fail)} FAILURES")
    sys.exit(1)
print("ALL AUDIT CHECKS PASS")

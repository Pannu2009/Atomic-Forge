#!/usr/bin/env python3
"""Lane A (1.0.6): install Ajay-approved lane1-lane5 preview textures/models.

Previews: ~/workspace/your_files/atomic-forge-texture-previews-2026-12-24/lane{1..5}
GIFs there are isometric renders, not face frames, so animated face strips are
derived here from the approved 32x32 face textures (fan/rotor rotation redraw,
bubble rise, cyan pulse) and written as vertical frame strips + .png.mcmeta.
Pipe flow: a travelling pulse needs per-block phase (code overlay, like
CoilPulse); instead the pipe band gets a subtle global brightness pulse strip
(same frame on every block). See LANE-A-1.0.6.md.
No orange, no arrows. Registry IDs unchanged.
"""
import json, math, os, shutil
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PREV = os.path.expanduser("~/workspace/your_files/atomic-forge-texture-previews-2026-12-24")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/atomicforge")
TEX, MODELS = os.path.join(ASSETS, "textures"), os.path.join(ASSETS, "models")
changed = []

def put(src, dst_rel):
    dst = os.path.join(TEX, dst_rel)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    im = Image.open(src).convert("RGBA")
    im.save(dst)
    changed.append("textures/" + dst_rel)
    return im

def save_im(im, dst_rel):
    dst = os.path.join(TEX, dst_rel)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    im.convert("RGBA").save(dst)
    changed.append("textures/" + dst_rel)

def mcmeta(dst_rel, frametime, frames=None, interpolate=True):
    anim = {"frametime": frametime, "interpolate": interpolate}
    if frames:
        anim["frames"] = frames
    p = os.path.join(TEX, dst_rel + ".mcmeta")
    with open(p, "w") as f:
        json.dump({"animation": anim}, f, indent=2)
        f.write("\n")
    changed.append("textures/" + dst_rel + ".mcmeta")

def strip(frames):
    w, h = frames[0].size
    out = Image.new("RGBA", (w, h * len(frames)))
    for i, fr in enumerate(frames):
        out.paste(fr.convert("RGBA"), (0, i * h))
    return out

def pulse_frames(base, mask_fn, n=8, lo=0.72, hi=1.18):
    """Brightness-pulse only pixels mask_fn(r,g,b) accepts (cyan/glow areas)."""
    frames = []
    for i in range(n):
        f = lo + (hi - lo) * (0.5 + 0.5 * math.sin(2 * math.pi * i / n))
        im = base.convert("RGBA").copy()
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                r, g, b, a = px[x, y]
                if mask_fn(r, g, b):
                    px[x, y] = (min(255, int(r * f)), min(255, int(g * f)),
                                min(255, int(b * f)), a)
        frames.append(im)
    return frames

cyanish = lambda r, g, b: b > 90 and g > 90 and b >= r + 25

# ---------- lane1: diamond fragment + buckets (vanilla style, 32x32) ----------
put(f"{PREV}/lane1/diamond_fragment.png", "item/diamond_fragment.png")
for name in ("cold_water_bucket", "ice_water_bucket", "scalding_water_bucket"):
    put(f"{PREV}/lane1/{name}.png", f"item/{name}.png")

# ---------- lane5: pipe wrench + 5 pipe upgrades ----------
put(f"{PREV}/lane5/pipe_wrench.png", "item/pipe_wrench.png")
for name in ("basic", "improved", "advanced", "ultimate", "infinity"):
    put(f"{PREV}/lane5/{name}_pipe_upgrade.png", f"item/{name}_pipe_upgrade.png")

# ---------- lane4: pipes + per-type nozzles, subtle global band pulse ----------
for kind in ("item", "fluid", "energy", "universal"):
    base = put(f"{PREV}/lane4/textures/{kind}.png", f"block/pipe/{kind}.png")
    save_im(strip(pulse_frames(base, cyanish, n=8, lo=0.88, hi=1.12)),
            f"block/pipe/{kind}.png")
    mcmeta(f"block/pipe/{kind}.png", frametime=3)
    put(f"{PREV}/lane4/textures/{kind}_nozzle.png", f"block/pipe/{kind}_nozzle.png")
    # point the extract model at its per-type nozzle (was shared nozzle.png)
    p = os.path.join(MODELS, f"block/{kind}_pipe_extract.json")
    model = json.load(open(p))
    model["textures"]["n"] = f"atomicforge:block/pipe/{kind}_nozzle"
    with open(p, "w") as f:
        json.dump(model, f, indent=2)
        f.write("\n")
    changed.append(f"models/block/{kind}_pipe_extract.json")

# ---------- lane2: chiller (fan spin) + boiler (bubbles/gauge) ----------
def chiller_front_frames(base, n=8):
    # fan centre/radius from lane2 generator: ellipse [6,4,25,23], hub [13,11,18,16]
    frames = []
    for i in range(n):
        im = base.convert("RGBA").copy()
        d = ImageDraw.Draw(im)
        d.ellipse([7, 5, 24, 22], fill=(12, 16, 20, 255), outline=(20, 153, 179, 255))
        cx, cy = 15.5, 13.5
        for k in range(5):
            a = math.radians(k * 72 + 20 + i * 72 / n)  # one blade pitch per loop
            pts = []
            for r, da in [(2.2, -28), (7.6, -6), (7.8, 26), (3.0, 34)]:
                aa = a + math.radians(da)
                pts.append((cx + r * math.cos(aa), cy + r * math.sin(aa)))
            d.polygon(pts, fill=(74, 84, 96, 255), outline=(30, 33, 38, 255))
        d.ellipse([9, 7, 22, 20], outline=(90, 100, 112, 255))
        d.ellipse([13, 11, 18, 16], fill=(58, 64, 72, 255), outline=(53, 214, 230, 255))
        d.point((15, 13), fill=(235, 252, 255, 255))
        d.point((16, 13), fill=(235, 252, 255, 255))
        frames.append(im)
    return frames

def boiler_front_frames(base, n=8):
    # tank window liquid [11,18,20,25]; bubbles rise and loop inside it
    frames = []
    bubbles = [(13, 0.0, 1), (16, 0.35, 1), (18, 0.65, 1), (14, 0.5, 0), (18, 0.15, 0)]
    for i in range(n):
        im = base.convert("RGBA").copy()
        d = ImageDraw.Draw(im)
        d.rectangle([11, 14, 20, 17], fill=(10, 74, 99, 255))
        d.rectangle([11, 18, 20, 25], fill=(20, 153, 179, 255))
        d.line([11, 18, 20, 18], fill=(184, 244, 255, 255))
        for bx, phase, r in bubbles:
            frac = (i / n + phase) % 1.0
            by = 24 - frac * 5
            d.ellipse([bx - r, by - r, bx + r, by + r], outline=(184, 244, 255, 255))
        d.line([12, 24, 15, 19], fill=(184, 244, 255, 255))
        d.line([16, 17, 18, 15], fill=(184, 244, 255, 255))
        frames.append(im)
    return frames

chiller_front = put(f"{PREV}/lane2/chiller_front.png", "block/chiller_front.png")
save_im(strip(chiller_front_frames(chiller_front)), "block/chiller_front.png")
mcmeta("block/chiller_front.png", frametime=2, interpolate=False)
put(f"{PREV}/lane2/chiller_side.png", "block/chiller_side.png")
put(f"{PREV}/lane2/chiller_top.png", "block/chiller_top.png")

boiler_front = put(f"{PREV}/lane2/boiler_front.png", "block/boiler_front.png")
save_im(strip(boiler_front_frames(boiler_front)), "block/boiler_front.png")
mcmeta("block/boiler_front.png", frametime=3, interpolate=False)
put(f"{PREV}/lane2/boiler_side.png", "block/boiler_side.png")
put(f"{PREV}/lane2/boiler_top.png", "block/boiler_top.png")

# ---------- lane3: heat generator (cyan pulse) + water pump (rotor spin) ----------
heat_front = put(f"{PREV}/lane3/lava_heat_generator_front_32.png",
                 "block/lava_heat_generator_front.png")
save_im(strip(pulse_frames(heat_front, cyanish, n=8)), "block/lava_heat_generator_front.png")
mcmeta("block/lava_heat_generator_front.png", frametime=3)
heat_side = put(f"{PREV}/lane3/lava_heat_generator_side_32.png",
                "block/lava_heat_generator_side.png")
save_im(strip(pulse_frames(heat_side, cyanish, n=8)), "block/lava_heat_generator_side.png")
mcmeta("block/lava_heat_generator_side.png", frametime=3)
heat_top = put(f"{PREV}/lane3/lava_heat_generator_top_32.png",
               "block/lava_heat_generator_top.png")
save_im(strip(pulse_frames(heat_top, cyanish, n=8)), "block/lava_heat_generator_top.png")
mcmeta("block/lava_heat_generator_top.png", frametime=3)

def pump_front_frames(base, n=12):
    # rotor from lane3 generator: water disc [7,7,24,24], 6 blades, hub [13,13,18,18]
    frames = []
    for i in range(n):
        im = base.convert("RGBA").copy()
        d = ImageDraw.Draw(im)
        d.ellipse([7, 7, 24, 24], fill=(10, 84, 122, 255))
        for k in range(6):
            a = k * math.pi / 3 + 0.4 + i * (math.pi / 3) / n  # one blade pitch per loop
            pts = [(15.5 + 3 * math.cos(a + 0.1), 15.5 + 3 * math.sin(a + 0.1)),
                   (15.5 + 8 * math.cos(a + 0.38), 15.5 + 8 * math.sin(a + 0.38)),
                   (15.5 + 8.2 * math.cos(a + 0.05), 15.5 + 8.2 * math.sin(a + 0.05)),
                   (15.5 + 3.6 * math.cos(a - 0.28), 15.5 + 3.6 * math.sin(a - 0.28))]
            d.polygon(pts, fill=(168, 180, 190, 255), outline=(18, 22, 27, 255))
        d.ellipse([13, 13, 18, 18], fill=(82, 93, 104, 255), outline=(18, 22, 27, 255))
        d.ellipse([14, 14, 17, 17], fill=(24, 199, 226, 255))
        d.point((15, 15), fill=(235, 252, 255, 255))
        frames.append(im)
    return frames

pump_front = put(f"{PREV}/lane3/water_pump_front_32.png", "block/water_pump_front.png")
save_im(strip(pump_front_frames(pump_front)), "block/water_pump_front.png")
mcmeta("block/water_pump_front.png", frametime=2, interpolate=False)
put(f"{PREV}/lane3/water_pump_side_32.png", "block/water_pump_side.png")
put(f"{PREV}/lane3/water_pump_top_32.png", "block/water_pump_top.png")

# ---------- modelled block models (original, Mekanism-style chassis) ----------
# Faces omit UV where possible: Minecraft auto-UV maps the element's position
# in the block onto the 32x32 face texture, so protruding panels/bars stay
# aligned with the approved face art. Explicit UV only for port end caps.
def el(frm, to, faces, rotation=None):
    e = {"from": frm, "to": to, "faces": faces}
    if rotation:
        e["rotation"] = rotation
    return e

def all_faces(tex, uv=None):
    return {d: ({"texture": tex, "uv": uv} if uv else {"texture": tex})
            for d in ("north", "south", "east", "west", "up", "down")}

def chassis():
    els = [
        el([0, 0, 0], [16, 1.6, 16], {  # plinth
            "north": {"texture": "#side"}, "south": {"texture": "#side"},
            "east": {"texture": "#side"}, "west": {"texture": "#side"},
            "up": {"texture": "#casing"}, "down": {"texture": "#casing"}}),
        el([0.8, 1.6, 0.8], [15.2, 13.8, 15.2], {  # inset body
            "north": {"texture": "#front"}, "south": {"texture": "#side"},
            "east": {"texture": "#side"}, "west": {"texture": "#side"},
            "up": {"texture": "#top"}, "down": {"texture": "#casing"}}),
        el([0.4, 13.8, 0.4], [15.6, 14.6, 15.6], {  # top rim slab
            "north": {"texture": "#front"}, "south": {"texture": "#side"},
            "east": {"texture": "#side"}, "west": {"texture": "#side"},
            "up": {"texture": "#top"}, "down": {"texture": "#casing"}}),
    ]
    for x0 in (0.4, 13.6):  # corner pillars
        for z0 in (0.4, 13.6):
            els.append(el([x0, 1.6, z0], [x0 + 2, 14.6, z0 + 2], {
                "north": {"texture": "#front"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
                "up": {"texture": "#top"}, "down": {"texture": "#casing"}}))
    return els

def front_panel(x0, y0, x1, y1, depth=0.6):
    return el([x0, y0, 0.8 - depth], [x1, y1, 0.8], {
        "north": {"texture": "#front"}, "south": {"texture": "#casing"},
        "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
        "up": {"texture": "#casing"}, "down": {"texture": "#casing"}})

def write_model(name, textures, elements):
    model = {"parent": "minecraft:block/block", "textures": textures,
             "elements": elements}
    p = os.path.join(MODELS, f"block/{name}.json")
    with open(p, "w") as f:
        json.dump(model, f, indent=2)
        f.write("\n")
    changed.append(f"models/block/{name}.json")

def machine_textures(name):
    return {"particle": f"atomicforge:block/{name}_front",
            "front": f"atomicforge:block/{name}_front",
            "side": f"atomicforge:block/{name}_side",
            "top": f"atomicforge:block/{name}_top",
            "casing": "atomicforge:block/machine_casing"}

# chiller: raised fan panel, side coil rails, 4 top port cubes
els = chassis() + [front_panel(2.6, 4.2, 13.4, 13.4)]
for row_y in (12.2, 10.2, 8.2, 6.2):  # frost-coil rows on east/west
    for x0, x1 in ((15.2, 15.9), (0.1, 0.8)):
        els.append(el([x0, row_y, 3.4], [x1, row_y + 0.7, 12.6],
                      all_faces("#side")))
for cx in (2.6, 13.4):
    for cz in (2.6, 13.4):
        els.append(el([cx - 0.9, 14.6, cz - 0.9], [cx + 0.9, 15.7, cz + 0.9], {
            "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
            "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
            "up": {"texture": "#top", "uv": [1.2, 1.2, 3.8, 3.8]},
            "down": {"texture": "#casing"}}))
write_model("chiller", machine_textures("chiller"), els)

# boiler: raised tank panel, side pipes + valve wheel, chimney + 2 top ports
els = chassis() + [front_panel(4.2, 4.6, 11.8, 13.2)]
for x0, x1 in ((15.2, 15.8), (0.2, 0.8)):
    for z0 in (3.8, 10.8):  # vertical side pipes
        els.append(el([x0, 2.4, z0], [x1, 13.4, z0 + 1.6], all_faces("#side")))
    els.append(el([x0, 6.2, 6.2], [x1, 9.8, 9.8], all_faces("#side")))  # valve wheel
els.append(el([5.6, 14.6, 5.6], [10.4, 15.1, 10.4], {  # chimney flange
    "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
    "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
    "up": {"texture": "#top", "uv": [4.4, 4.4, 11.6, 11.6]},
    "down": {"texture": "#casing"}}))
els.append(el([6.2, 15.1, 6.2], [9.8, 16, 9.8], {  # chimney stack (flush with block top)
    "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
    "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
    "up": {"texture": "#top", "uv": [5.8, 5.8, 10.2, 10.2]},
    "down": {"texture": "#casing"}}))
for cx, cz in ((2.6, 13.4), (13.4, 2.6)):
    els.append(el([cx - 0.9, 14.6, cz - 0.9], [cx + 0.9, 15.7, cz + 0.9], {
        "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
        "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
        "up": {"texture": "#top", "uv": [1.2, 1.2, 3.8, 3.8]},
        "down": {"texture": "#casing"}}))
write_model("boiler", machine_textures("boiler"), els)

# heat generator: front grate bars, recessed top core + cross grate
els = chassis() + [front_panel(2.4, 4.8, 13.6, 13.2, depth=0.4)]
for gx in (4.9, 7.4, 9.9):  # vertical grate bars over the window
    els.append(el([gx, 5.4, 0.1], [gx + 1, 12.6, 0.45], {
        "north": {"texture": "#front"}, "south": {"texture": "#casing"},
        "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
        "up": {"texture": "#casing"}, "down": {"texture": "#casing"}}))
for gy in (7.4, 9.9):  # horizontal grate bars
    els.append(el([2.8, gy, 0.1], [13.2, gy + 1, 0.45], {
        "north": {"texture": "#front"}, "south": {"texture": "#casing"},
        "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
        "up": {"texture": "#casing"}, "down": {"texture": "#casing"}}))
# top rim frame + cross bars (core panel is the chassis top face at y=14.6)
for frm, to in [([0.4, 14.6, 0.4], [15.6, 15.5, 1.8]), ([0.4, 14.6, 14.2], [15.6, 15.5, 15.6]),
                ([0.4, 14.6, 1.8], [1.8, 15.5, 14.2]), ([14.2, 14.6, 1.8], [15.6, 15.5, 14.2]),
                ([7.5, 14.6, 1.8], [8.5, 15.2, 14.2]), ([1.8, 14.6, 7.5], [14.2, 15.2, 8.5])]:
    els.append(el(frm, to, {
        "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
        "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
        "up": {"texture": "#top"}, "down": {"texture": "#casing"}}))
write_model("lava_heat_generator", machine_textures("lava_heat_generator"), els)

# water pump: raised rotor panel, east pipe port (flush), top port (flush)
els = chassis() + [front_panel(2.2, 2.6, 13.8, 13.8)]
# east port: box + 45-degree rotated box = octagonal flange/neck, ends at x=16
for frm, to, rot in [([14.9, 4.6, 4.6], [15.6, 11.4, 11.4], None),
                     ([14.9, 4.6, 4.6], [15.6, 11.4, 11.4],
                      {"origin": [15.25, 8, 8], "axis": "x", "angle": 45}),
                     ([15.6, 5.4, 5.4], [16, 10.6, 10.6], None),
                     ([15.6, 5.4, 5.4], [16, 10.6, 10.6],
                      {"origin": [15.8, 8, 8], "axis": "x", "angle": 45})]:
    els.append(el(frm, to, {
        "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
        "east": {"texture": "#side", "uv": [6, 3, 14, 11]},
        "west": {"texture": "#casing"},
        "up": {"texture": "#casing"}, "down": {"texture": "#casing"}}, rot))
# top port: flange + neck, octagonal, ends at y=16
for frm, to, rot in [([4.6, 14.6, 4.6], [11.4, 15.2, 11.4], None),
                     ([4.6, 14.6, 4.6], [11.4, 15.2, 11.4],
                      {"origin": [8, 14.9, 8], "axis": "y", "angle": 45}),
                     ([5.4, 15.2, 5.4], [10.6, 16, 10.6], None),
                     ([5.4, 15.2, 5.4], [10.6, 16, 10.6],
                      {"origin": [8, 15.6, 8], "axis": "y", "angle": 45})]:
    els.append(el(frm, to, {
        "north": {"texture": "#casing"}, "south": {"texture": "#casing"},
        "east": {"texture": "#casing"}, "west": {"texture": "#casing"},
        "up": {"texture": "#top", "uv": [4.6, 4.6, 11.4, 11.4]},
        "down": {"texture": "#casing"}}, rot))
write_model("water_pump", machine_textures("water_pump"), els)

print("\n".join(sorted(set(changed))))

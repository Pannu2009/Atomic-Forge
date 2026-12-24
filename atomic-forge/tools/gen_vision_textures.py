#!/usr/bin/env python3
"""Atomic Forge vision textures (0.6.1).

One unified set matching the accepted hologram vision image
(docs/design/atomic-forge-vision.png in the repo root):
near-black blue-graphite casing, bright cyan energy inlay / crystal,
small orange accents, riveted heavy frame, waveform controller screen.

Every block + item texture is generated here at 32x32 (animated coil
strips are 32x128, 4 frames). Run from atomic-forge/:
    python3 tools/gen_vision_textures.py
Writes textures, .mcmeta animation files and a labelled preview sheet
to docs/textures-preview.png.
"""
import json
import math
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BLOCK = os.path.join(ROOT, "src/main/resources/assets/atomicforge/textures/block")
ITEM = os.path.join(ROOT, "src/main/resources/assets/atomicforge/textures/item")
os.makedirs(BLOCK, exist_ok=True)
os.makedirs(ITEM, exist_ok=True)

# --- vision palette -------------------------------------------------------
INK    = (9, 15, 21)        # deepest graphite-blue
GRAPH  = (18, 27, 36)       # casing body
PLATE  = (28, 40, 52)       # raised plate
PLATE2 = (36, 51, 66)       # plate highlight
EDGE   = (74, 102, 124)     # bevel light
EDGE_D = (5, 9, 13)         # bevel shadow
RIVET  = (120, 152, 175)
CY     = (34, 211, 238)     # cyan energy
CY_B   = (165, 243, 252)    # bright cyan core
CY_M   = (14, 140, 175)     # mid cyan
CY_D   = (10, 74, 99)       # dim cyan (unformed)
GLASS  = (8, 34, 50)        # coil crystal glass
GLASS2 = (12, 52, 74)
OR     = (249, 115, 22)     # orange accent
OR_D   = (154, 62, 10)
WHITE  = (240, 253, 255)


def casing(plate=PLATE):
    """Shared graphite casing: brushed body, bevel, rivets."""
    im = Image.new("RGB", (32, 32), GRAPH)
    d = ImageDraw.Draw(im)
    # brushed vertical streaks (deterministic)
    for x in range(32):
        if x % 4 == 1:
            d.line([(x, 0), (x, 31)], fill=(21, 31, 41))
        if x % 7 == 3:
            d.line([(x, 0), (x, 31)], fill=(15, 23, 31))
    # bevel: light top/left, shadow bottom/right
    d.line([(0, 0), (31, 0)], fill=EDGE)
    d.line([(0, 0), (0, 31)], fill=EDGE)
    d.line([(0, 31), (31, 31)], fill=EDGE_D)
    d.line([(31, 0), (31, 31)], fill=EDGE_D)
    d.rectangle([1, 1, 30, 30], outline=(44, 62, 78))
    d.rectangle([2, 2, 29, 29], outline=INK)
    # inner plate
    d.rectangle([4, 4, 27, 27], fill=plate, outline=(52, 72, 90))
    d.line([(4, 4), (27, 4)], fill=PLATE2)
    d.line([(4, 4), (4, 27)], fill=PLATE2)
    # corner rivets
    for x, y in [(2, 2), (28, 2), (2, 28), (28, 28)]:
        d.rectangle([x, y, x + 1, y + 1], fill=RIVET)
        d.point((x, y), fill=WHITE)
    return im, d


def hazard(d, y=29):
    for x in range(5, 27, 6):
        d.rectangle([x, y, x + 3, y + 1], fill=OR)
        d.rectangle([x, y + 1, x + 3, y + 1], fill=OR_D)


def cyan_channel(d, formed, horizontal=True):
    col = CY if formed else CY_D
    glow = CY_B if formed else CY_M
    if horizontal:
        d.rectangle([0, 15, 3, 16], fill=col)
        d.rectangle([28, 15, 31, 16], fill=col)
        if formed:
            d.point((1, 15), fill=glow); d.point((30, 15), fill=glow)
    else:
        d.rectangle([15, 0, 16, 3], fill=col)
        d.rectangle([15, 28, 16, 31], fill=col)


# --- structural frame: heavy base / top ring / corner pillars -------------
def frame(formed):
    im, d = casing()
    # thick heavy rim
    d.rectangle([0, 0, 31, 31], outline=EDGE_D, width=2)
    d.rectangle([2, 2, 29, 29], outline=EDGE, width=1)
    d.rectangle([5, 5, 26, 26], outline=INK, width=2)
    # recessed inner field with diagonal braces
    d.rectangle([8, 8, 23, 23], fill=GRAPH, outline=(52, 72, 90))
    d.line([(8, 8), (23, 23)], fill=INK, width=3)
    d.line([(23, 8), (8, 23)], fill=INK, width=3)
    d.line([(8, 8), (23, 23)], fill=PLATE2, width=1)
    d.line([(23, 8), (8, 23)], fill=PLATE2, width=1)
    # centre hub
    d.rectangle([12, 12, 19, 19], fill=PLATE, outline=EDGE)
    d.rectangle([14, 14, 17, 17], fill=CY if formed else CY_D)
    if formed:
        d.rectangle([15, 15, 16, 16], fill=WHITE)
    # cyan inlay channels to all four edges (vision strip lighting)
    cyan_channel(d, formed, True)
    cyan_channel(d, formed, False)
    # edge rivets mid-side
    for x, y in [(15, 2), (15, 28), (2, 15), (28, 15)]:
        d.rectangle([x, y, x + 1, y + 1], fill=RIVET)
    hazard(d)
    return im


# --- accelerator coil: cyan crystal with glowing core ---------------------
def coil_front(phase, formed):
    im, d = casing(plate=GLASS)
    # crystal glass field with facet shading
    d.rectangle([4, 4, 27, 27], fill=GLASS, outline=CY_M if formed else CY_D)
    d.polygon([(4, 4), (18, 4), (4, 18)], fill=GLASS2)
    d.polygon([(27, 13), (27, 27), (13, 27)], fill=(6, 26, 40))
    # lattice grid (vision coil crystal)
    grid = CY_D if formed else (8, 52, 72)
    for i in range(8, 28, 5):
        d.line([(i, 5), (i, 26)], fill=grid)
        d.line([(5, i), (26, i)], fill=grid)
    # concentric energy rings
    ring = CY if formed else CY_M
    for r, col, w in [(11, ring, 2), (8, CY_D, 2), (5, ring, 1)]:
        d.ellipse([16 - r, 16 - r, 15 + r, 15 + r], outline=col, width=w)
    # rotating energy nodes (animation)
    for k in range(4):
        a = math.radians(phase * 30 + k * 90)
        x, y = 16 + 11 * math.cos(a), 16 + 11 * math.sin(a)
        d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=CY_B if formed else CY_M)
        if formed:
            d.point((x, y), fill=WHITE)
    # pulsing core orb
    rr = 3 + (phase % 2 if formed else 0)
    d.ellipse([16 - rr - 1, 16 - rr - 1, 15 + rr + 1, 15 + rr + 1],
              fill=CY_M if formed else CY_D)
    d.ellipse([16 - rr, 16 - rr, 15 + rr, 15 + rr], fill=CY if formed else CY_M)
    d.rectangle([15, 15, 16, 16], fill=WHITE if formed else CY_B)
    # corner brackets + orange tick
    for x, y in [(4, 4), (25, 4), (4, 25), (25, 25)]:
        d.rectangle([x, y, x + 2, y + 2], outline=EDGE)
    d.rectangle([14, 29, 17, 30], fill=OR)
    cyan_channel(d, formed, True)
    return im


def coil_side(phase, formed):
    im, d = casing(plate=GLASS)
    d.rectangle([4, 4, 27, 27], fill=GLASS, outline=CY_M if formed else CY_D)
    # vertical crystal columns
    for x in range(6, 28, 5):
        d.rectangle([x, 5, x + 2, 26], fill=GLASS2)
        d.line([(x + 1, 5), (x + 1, 26)], fill=CY_M if formed else CY_D)
    # horizontal conduit bands top/bottom
    for y in (5, 24):
        d.rectangle([4, y, 27, y + 2], fill=PLATE, outline=EDGE)
        d.line([(5, y + 1), (26, y + 1)], fill=CY if formed else CY_D)
    # travelling energy pulse (animation)
    px = 5 + ((phase * 6) % 20)
    d.rectangle([px, 10, px + 3, 21], fill=CY if formed else CY_M)
    d.rectangle([px + 1, 12, px + 2, 19], fill=CY_B if formed else CY)
    if formed:
        d.point((px + 1, 15), fill=WHITE)
    # centre core glow
    d.ellipse([13, 13, 18, 18], outline=CY if formed else CY_M)
    d.rectangle([15, 15, 16, 16], fill=WHITE if formed else CY_B)
    d.rectangle([14, 29, 17, 30], fill=OR)
    cyan_channel(d, formed, True)
    return im


# --- controller: waveform screen + orange buttons (vision) ----------------
def controller(formed):
    im, d = casing()
    # screen
    d.rectangle([5, 4, 26, 19], fill=(4, 18, 28), outline=EDGE)
    d.rectangle([6, 5, 25, 18], outline=CY_D)
    # screen grid dots
    for x in range(8, 25, 4):
        for y in range(7, 18, 4):
            d.point((x, y), fill=(10, 60, 84))
    # waveform
    pts = []
    for x in range(7, 25):
        y = 12 + int(round(4 * math.sin((x - 7) / 17 * math.pi * 2.2)))
        pts.append((x, y))
    d.line(pts, fill=CY if formed else CY_M, width=1)
    if formed:
        d.line([(x, y - 1) for x, y in pts[6:12]], fill=CY_B)
    # orb icon top-right of screen
    d.ellipse([21, 6, 24, 9], outline=CY if formed else CY_M)
    d.point((22, 7), fill=WHITE if formed else CY)
    # status bar under screen
    d.rectangle([5, 21, 26, 22], fill=INK, outline=(52, 72, 90))
    fill_w = 20 if formed else 6
    d.rectangle([6, 21, 6 + fill_w, 22], fill=CY if formed else CY_D)
    # orange buttons + cyan lights row
    for i, x in enumerate((6, 12, 18)):
        d.rectangle([x, 25, x + 4, 28], fill=OR if (formed and i == 0) else OR_D,
                    outline=EDGE_D)
        d.line([(x, 25), (x + 4, 25)], fill=(253, 186, 116))
    d.ellipse([24, 25, 27, 28], fill=CY if formed else CY_D, outline=EDGE_D)
    if formed:
        d.point((25, 26), fill=WHITE)
    hazard(d, y=30)
    return im


def machine_casing(formed):
    im, d = casing()
    # vent slits
    for y in range(9, 22, 4):
        d.rectangle([8, y, 23, y + 1], fill=INK)
        d.line([(8, y + 2), (23, y + 2)], fill=PLATE2)
    # cyan strip light (vision inlay)
    d.rectangle([5, 24, 26, 25], fill=CY if formed else CY_D)
    if formed:
        d.rectangle([5, 24, 26, 24], fill=CY_B)
    d.rectangle([14, 5, 17, 6], fill=OR if formed else OR_D)
    cyan_channel(d, formed, True)
    return im


def port_side(formed):
    im, d = casing()
    # conduit channel running across
    d.rectangle([4, 13, 27, 18], fill=INK, outline=(52, 72, 90))
    d.rectangle([0, 15, 31, 16], fill=CY if formed else CY_D)
    if formed:
        d.line([(0, 15), (31, 15)], fill=CY_B)
    for x in (8, 15, 22):
        d.rectangle([x, 12, x + 1, 19], fill=PLATE2, outline=EDGE_D)
    for y in (7, 23):
        d.rectangle([8, y, 23, y + 1], fill=INK)
    d.rectangle([14, 28, 17, 29], fill=OR if formed else OR_D)
    return im


# --- ports ------------------------------------------------------------------
def bolt(d, cx, cy, col, hi):
    pts = [(cx + 2, cy - 8), (cx - 5, cy + 2), (cx - 1, cy + 2),
           (cx - 2, cy + 8), (cx + 5, cy - 2), (cx + 1, cy - 2)]
    d.polygon(pts, fill=col)
    d.line([pts[0], pts[1]], fill=hi)


def droplet(d, cx, cy, col, hi):
    d.polygon([(cx, cy - 8), (cx - 4, cy + 1), (cx + 4, cy + 1)], fill=col)
    d.ellipse([cx - 4, cy - 1, cx + 3, cy + 7], fill=col)
    d.ellipse([cx - 3, cy + 1, cx - 1, cy + 4], fill=hi)


def arrow(d, cx, cy, col, hi, pointing_right=True):
    s = 1 if pointing_right else -1
    d.rectangle([cx - 7 * s if s > 0 else cx, cy - 2,
                 cx if s > 0 else cx + 7, cy + 2], fill=col)
    d.polygon([(cx + 8 * s, cy), (cx + 1 * s, cy - 6), (cx + 1 * s, cy + 6)], fill=col)
    d.line([(cx - 6 * s, cy - 2), (cx + 1 * s, cy - 2)], fill=hi)


def port(kind, formed):
    im, d = casing()
    # recessed socket ring
    d.ellipse([6, 6, 25, 25], fill=INK, outline=EDGE, width=2)
    d.ellipse([8, 8, 23, 23], outline=CY if formed else CY_D, width=1)
    if formed:
        for a in range(0, 360, 45):
            x = 16 + 9.5 * math.cos(math.radians(a))
            y = 16 + 9.5 * math.sin(math.radians(a))
            d.point((x, y), fill=CY_B)
    if kind == "energy":
        bolt(d, 16, 16, CY if formed else CY_M, CY_B)
    elif kind == "fluid_in":
        droplet(d, 16, 15, CY if formed else CY_M, CY_B)
        d.polygon([(13, 27), (19, 27), (16, 30)], fill=CY if formed else CY_D)
    elif kind == "fluid_out":
        droplet(d, 16, 15, OR if formed else OR_D, (253, 186, 116))
        d.polygon([(13, 30), (19, 30), (16, 27)], fill=OR if formed else OR_D)
    elif kind == "item_in":
        arrow(d, 15, 16, CY if formed else CY_M, CY_B, True)
        d.rectangle([23, 11, 25, 21], outline=CY if formed else CY_D)
    elif kind == "item_out":
        arrow(d, 17, 16, OR if formed else OR_D, (253, 186, 116), False)
        d.rectangle([6, 11, 8, 21], outline=OR if formed else OR_D)
    # corner status lights
    d.point((5, 5), fill=CY if formed else CY_D)
    d.point((26, 5), fill=OR if formed else OR_D)
    hazard(d)
    cyan_channel(d, formed, True)
    return im


# --- creative energy injector ----------------------------------------------
def injector_front(active):
    im, d = casing()
    d.ellipse([5, 4, 26, 25], fill=INK, outline=EDGE, width=2)
    d.ellipse([7, 6, 24, 23], outline=CY if active else CY_D)
    if active:
        for a in range(0, 360, 30):
            x = 16 + 10 * math.cos(math.radians(a))
            y = 15 + 10 * math.sin(math.radians(a))
            d.point((x, y), fill=CY_B)
    bolt(d, 16, 15, CY if active else (71, 96, 112), CY_B if active else EDGE)
    # switch + status light
    d.rectangle([6, 27, 13, 29], fill=OR if active else OR_D, outline=EDGE_D)
    d.ellipse([24, 26, 28, 30], fill=CY if active else CY_D, outline=EDGE_D)
    if active:
        d.point((25, 27), fill=WHITE)
    hazard(d, y=30)
    return im


def injector_side(active):
    im, d = casing()
    for y in (8, 13, 18):
        d.rectangle([6, y, 25, y + 2], fill=INK)
        d.line([(6, y + 1), (25, y + 1)], fill=CY if active else CY_D)
    d.rectangle([6, 24, 25, 25], fill=OR if active else OR_D)
    d.point((26, 5), fill=CY if active else CY_D)
    cyan_channel(d, active, True)
    return im


def injector_top(active):
    im, d = casing()
    d.ellipse([6, 6, 25, 25], fill=GLASS, outline=EDGE, width=2)
    d.ellipse([9, 9, 22, 22], outline=CY if active else CY_D, width=2)
    d.ellipse([13, 13, 18, 18], fill=CY if active else CY_M)
    d.rectangle([15, 15, 16, 16], fill=WHITE if active else CY_B)
    d.rectangle([14, 2, 17, 5], fill=OR if active else OR_D)
    for a in range(0, 360, 90):
        x = 16 + 11 * math.cos(math.radians(a))
        y = 16 + 11 * math.sin(math.radians(a))
        d.point((x, y), fill=CY_B if active else CY_D)
    return im


def injector_bottom():
    im, d = casing()
    d.rectangle([8, 8, 23, 23], fill=INK, outline=(52, 72, 90))
    d.rectangle([13, 13, 18, 18], outline=CY_D)
    hazard(d)
    return im


# --- diamond fragment item ---------------------------------------------------
def fragment():
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # faceted crystal shard, cyan like the vision orb
    d.polygon([(16, 2), (26, 12), (20, 29), (11, 24), (6, 12)],
              fill=(103, 232, 249, 255), outline=(14, 116, 144, 255))
    d.polygon([(16, 2), (26, 12), (6, 12)], fill=(224, 242, 254, 255))
    d.polygon([(16, 2), (20, 29), (11, 24)], fill=(165, 243, 252, 255))
    d.polygon([(26, 12), (20, 29), (16, 12)], fill=(34, 211, 238, 255))
    d.line([(6, 12), (26, 12)], fill=(14, 116, 144, 255), width=1)
    d.line([(16, 2), (16, 12)], fill=(255, 255, 255, 255))
    d.point((13, 7), fill=(255, 255, 255, 255))
    d.point((27, 6), fill=(249, 115, 22, 255))   # tiny orange spark
    d.point((4, 20), fill=(165, 243, 252, 255))
    return im


def save(im, name, folder=BLOCK):
    im.save(os.path.join(folder, name + ".png"))


def strip(fn, name):
    im = Image.new("RGB", (32, 128))
    for f in range(4):
        im.paste(fn(f, True), (0, f * 32))
    im.save(os.path.join(BLOCK, name + ".png"))
    with open(os.path.join(BLOCK, name + ".png.mcmeta"), "w") as fh:
        json.dump({"animation": {"frametime": 3, "interpolate": False}}, fh, indent=2)


def main():
    save(frame(False), "structural_frame")
    save(frame(True), "structural_frame_formed")
    save(coil_front(0, False), "accelerator_coil")
    save(coil_side(0, False), "accelerator_coil_side")
    strip(coil_front, "accelerator_coil_formed")
    strip(coil_side, "accelerator_coil_side_formed")
    save(controller(False), "accelerator_controller_front")
    save(controller(True), "accelerator_controller_front_formed")
    save(machine_casing(False), "machine_casing")
    save(machine_casing(True), "machine_casing_formed")
    save(port_side(False), "port_side")
    save(port_side(True), "port_side_formed")
    save(port("energy", False), "energy_port")
    save(port("energy", True), "energy_port_formed")
    for kind, name in [("fluid_in", "fluid_input_port_front"),
                       ("fluid_out", "fluid_output_port_front"),
                       ("item_in", "item_input_port_front"),
                       ("item_out", "item_output_port_front")]:
        save(port(kind, False), name)
        save(port(kind, True), name + "_formed")
    save(injector_front(False), "creative_energy_injector_front")
    save(injector_front(True), "creative_energy_injector_front_active")
    save(injector_side(False), "creative_energy_injector_side")
    save(injector_side(True), "creative_energy_injector_side_active")
    save(injector_top(False), "creative_energy_injector_top")
    save(injector_top(True), "creative_energy_injector_top_active")
    save(injector_bottom(), "creative_energy_injector_bottom")
    save(fragment(), "diamond_fragment", ITEM)
    preview()
    print("vision textures written")


def preview():
    names = [
        "structural_frame", "structural_frame_formed",
        "accelerator_coil", "accelerator_coil_formed",
        "accelerator_coil_side", "accelerator_coil_side_formed",
        "accelerator_controller_front", "accelerator_controller_front_formed",
        "machine_casing", "machine_casing_formed",
        "port_side", "port_side_formed",
        "energy_port", "energy_port_formed",
        "fluid_input_port_front", "fluid_input_port_front_formed",
        "fluid_output_port_front", "fluid_output_port_front_formed",
        "item_input_port_front", "item_input_port_front_formed",
        "item_output_port_front", "item_output_port_front_formed",
        "creative_energy_injector_front", "creative_energy_injector_front_active",
        "creative_energy_injector_side", "creative_energy_injector_side_active",
        "creative_energy_injector_top", "creative_energy_injector_top_active",
        "creative_energy_injector_bottom",
    ]
    cols, cell, label_h = 6, 128, 34
    rows = (len(names) + 1 + cols - 1) // cols
    sheet = Image.new("RGB", (cols * cell, rows * (cell + label_h) + 46), (7, 13, 20))
    d = ImageDraw.Draw(sheet)
    d.text((16, 14), "ATOMIC FORGE 0.6.1 - VISION TEXTURES  graphite / cyan / orange",
           fill=CY_B)
    items = [(n, os.path.join(BLOCK, n + ".png")) for n in names]
    items.append(("diamond_fragment (item)", os.path.join(ITEM, "diamond_fragment.png")))
    for i, (name, path) in enumerate(items):
        x = (i % cols) * cell + 16
        y = 46 + (i // cols) * (cell + label_h) + 8
        im = Image.open(path).convert("RGBA").crop((0, 0, 32, 32))
        im = im.resize((96, 96), Image.NEAREST)
        sheet.paste(im, (x, y), im)
        d.rectangle([x, y, x + 95, y + 95], outline=(30, 58, 76))
        label = name.replace("_", " ")
        d.text((x, y + 100), label[:24], fill=(180, 220, 235))
        if len(label) > 24:
            d.text((x, y + 112), label[24:48], fill=(120, 160, 180))
    out = os.path.join(ROOT, "docs", "textures-preview.png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    sheet.save(out)
    print("preview:", out)


if __name__ == "__main__":
    main()

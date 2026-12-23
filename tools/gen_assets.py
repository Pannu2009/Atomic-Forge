#!/usr/bin/env python3
import json, random
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/atomicforge"
DATA = RES / "data"
random.seed(7)

def tex(name, base, accent, style="metal"):
    img = Image.new("RGBA", (32, 32), base + (255,))
    d = ImageDraw.Draw(img)
    for _ in range(260):
        x, y = random.randrange(32), random.randrange(32)
        c = tuple(max(0, min(255, v + random.randint(-14, 14))) for v in base)
        d.point((x, y), fill=c + (255,))
    d.rectangle([0, 0, 31, 31], outline=tuple(max(0, v - 35) for v in base) + (255,), width=2)
    for x, y in [(3, 3), (28, 3), (3, 28), (28, 28)]:
        d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=accent + (255,))
    if style == "glow":
        for i in range(4, 29, 6):
            d.line([(i, 4), (i, 27)], fill=accent + (255,), width=2)
        d.ellipse([11, 11, 20, 20], outline=(220, 255, 250, 255), width=2)
    elif style == "screen":
        d.rectangle([4, 4, 27, 27], fill=(8, 32, 38, 255), outline=accent + (255,), width=2)
        for i, h in enumerate([8, 14, 10, 18, 12]):
            d.rectangle([7 + i * 4, 24 - h, 9 + i * 4, 24], fill=accent + (255,))
        d.line([(6, 8), (25, 8)], fill=(220, 255, 250, 255), width=1)
    elif style == "hazard":
        for i in range(-32, 32, 10):
            d.polygon([(i, 32), (i + 5, 32), (i + 32, 5), (i + 32, 0), (i + 27, 0)], fill=accent + (255,))
        d.ellipse([11, 11, 20, 20], fill=(20, 20, 20, 255), outline=(255, 230, 60, 255), width=2)
    elif style == "coil":
        for y in range(3, 30, 6):
            d.line([(2, y), (29, y)], fill=accent + (255,), width=3)
            d.line([(2, y + 2), (29, y + 2)], fill=(90, 45, 20, 255), width=1)
    elif style == "ice":
        for _ in range(18):
            x, y = random.randrange(28), random.randrange(28)
            d.line([(x, y), (x + 4, y + 3)], fill=(235, 250, 255, 255), width=1)
    elif style == "gauge":
        d.ellipse([7, 5, 24, 22], fill=(235, 240, 235, 255), outline=accent + (255,), width=2)
        d.line([(16, 14), (21, 8)], fill=(200, 40, 40, 255), width=2)
        d.rectangle([5, 25, 26, 28], fill=accent + (255,))
    p = ASSETS / "textures/block" / f"{name}.png"
    p.parent.mkdir(parents=True, exist_ok=True)
    img.save(p)

TEXTURES = {
    "metal_dark": ((42, 52, 64), (46, 230, 200), "metal"),
    "metal_light": ((96, 110, 124), (46, 230, 200), "metal"),
    "copper": ((150, 84, 48), (255, 180, 110), "coil"),
    "teal_glow": ((16, 70, 76), (46, 230, 200), "glow"),
    "screen": ((30, 44, 54), (46, 230, 200), "screen"),
    "hazard": ((52, 52, 46), (245, 200, 40), "hazard"),
    "ice_blue": ((110, 190, 225), (235, 250, 255), "ice"),
    "waste_green": ((54, 92, 44), (150, 255, 90), "glow"),
    "pipe_metal": ((110, 122, 134), (255, 160, 80), "metal"),
    "boiler_front": ((64, 58, 54), (255, 140, 60), "gauge"),
    "controller_front": ((34, 48, 62), (46, 230, 200), "screen"),
    "chiller_front": ((70, 110, 130), (170, 235, 255), "ice"),
    "bin_front": ((58, 66, 52), (245, 200, 40), "hazard"),
    "port_front": ((52, 64, 78), (255, 190, 80), "glow"),
    "coil": ((120, 66, 36), (255, 170, 90), "coil"),
}
for n, (b, a, s) in TEXTURES.items():
    tex(n, b, a, s)

# item textures + logo
def item_tex(name, draw_fn):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(img))
    p = ASSETS / "textures/item" / f"{name}.png"
    p.parent.mkdir(parents=True, exist_ok=True)
    img.save(p)

item_tex("wrench", lambda d: (d.line([(8, 24), (20, 12)], fill=(180, 190, 200, 255), width=5),
                              d.ellipse([18, 4, 28, 14], outline=(255, 170, 90, 255), width=4),
                              d.rectangle([5, 22, 11, 28], fill=(46, 230, 200, 255))))
item_tex("radioactive_waste", lambda d: (d.rectangle([9, 7, 22, 27], fill=(70, 110, 50, 255), outline=(30, 50, 25, 255), width=2),
                                         d.ellipse([12, 13, 19, 20], fill=(190, 255, 110, 255)),
                                         d.line([(9, 10), (22, 10)], fill=(245, 200, 40, 255), width=2)))
item_tex("cold_water_bucket", lambda d: (d.polygon([(8, 10), (24, 10), (21, 27), (11, 27)], fill=(150, 165, 180, 255), outline=(80, 95, 110, 255)),
                                         d.rectangle([9, 11, 23, 16], fill=(120, 210, 245, 255)),
                                         d.line([(10, 10), (16, 4), (22, 10)], fill=(200, 215, 230, 255), width=2)))
logo = Image.new("RGBA", (128, 128), (14, 24, 34, 255))
d = ImageDraw.Draw(logo)
d.ellipse([18, 18, 110, 110], outline=(46, 230, 200, 255), width=8)
d.ellipse([48, 48, 80, 80], fill=(255, 170, 90, 255))
for a in range(0, 360, 45):
    import math
    x, y = 64 + 46 * math.cos(math.radians(a)), 64 + 46 * math.sin(math.radians(a))
    d.ellipse([x - 7, y - 7, x + 7, y + 7], fill=(46, 230, 200, 255))
logo.save(RES / "logo.png")

def el(x1, y1, z1, x2, y2, z2, t, front=None):
    faces = {f: {"texture": f"#{front if f == 'north' and front else t}"}
             for f in ["north", "south", "east", "west", "up", "down"]}
    return {"from": [x1, y1, z1], "to": [x2, y2, z2], "faces": faces}

def model(name, elements, textures):
    p = ASSETS / "models/block" / f"{name}.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({"parent": "minecraft:block/block", "textures": textures,
                             "elements": elements}, indent=2))

T = lambda n: f"atomicforge:block/{n}"
model("steam_boiler", [
    el(2, 0, 2, 5, 3, 5, "metal_dark"), el(11, 0, 2, 14, 3, 5, "metal_dark"),
    el(2, 0, 11, 5, 3, 14, "metal_dark"), el(11, 0, 11, 14, 3, 14, "metal_dark"),
    el(1, 3, 1, 15, 13, 15, "metal_dark", "boiler_front"),
    el(3, 13, 3, 13, 15, 13, "metal_light"),
    el(10, 15, 10, 14, 20, 14, "copper"),
    el(9, 20, 9, 15, 21, 15, "metal_dark"),
    el(0, 7, 6, 2, 10, 10, "copper"), el(14, 7, 6, 16, 10, 10, "copper"),
    el(5, 5, 0, 11, 11, 1, "boiler_front"),
], {"metal_dark": T("metal_dark"), "metal_light": T("metal_light"), "copper": T("copper"),
    "boiler_front": T("boiler_front"), "particle": T("metal_dark")})

model("steam_pipe", [
    el(5, 5, 5, 11, 11, 11, "pipe_metal"),
    el(5, 5, 0, 11, 11, 5, "pipe_metal"), el(5, 5, 11, 11, 11, 16, "pipe_metal"),
    el(0, 5, 5, 5, 11, 11, "pipe_metal"), el(11, 5, 5, 16, 11, 11, "pipe_metal"),
    el(5, 0, 5, 11, 5, 11, "pipe_metal"), el(5, 11, 5, 11, 16, 11, "pipe_metal"),
    el(4, 4, 3, 12, 12, 5, "copper"), el(4, 4, 11, 12, 12, 13, "copper"),
    el(3, 4, 4, 5, 12, 12, "copper"), el(11, 4, 4, 13, 12, 12, "copper"),
], {"pipe_metal": T("pipe_metal"), "copper": T("copper"), "particle": T("pipe_metal")})

model("accelerator_controller", [
    el(1, 0, 1, 15, 3, 15, "metal_dark"),
    el(4, 3, 4, 12, 9, 12, "metal_light", "controller_front"),
    el(3, 9, 5, 13, 14, 11, "metal_dark", "screen"),
    el(4, 14, 6, 12, 15, 10, "screen"),
    el(6, 15, 6, 10, 19, 10, "teal_glow"),
    el(0, 4, 6, 3, 8, 10, "copper"), el(13, 4, 6, 16, 8, 10, "copper"),
    el(6, 4, 0, 10, 8, 3, "teal_glow"),
], {"metal_dark": T("metal_dark"), "metal_light": T("metal_light"), "copper": T("copper"),
    "screen": T("screen"), "teal_glow": T("teal_glow"),
    "controller_front": T("controller_front"), "particle": T("metal_dark")})

model("accelerator_coil", [
    el(1, 0, 1, 15, 3, 15, "metal_dark"),
    el(1, 12, 1, 15, 15, 15, "metal_dark"),
    el(1, 3, 1, 5, 12, 5, "coil"), el(11, 3, 1, 15, 12, 5, "coil"),
    el(1, 3, 11, 5, 12, 15, "coil"), el(11, 3, 11, 15, 12, 15, "coil"),
    el(5, 6, 5, 11, 9, 11, "teal_glow"),
], {"metal_dark": T("metal_dark"), "coil": T("coil"), "teal_glow": T("teal_glow"),
    "particle": T("coil")})

model("chiller", [
    el(1, 0, 1, 15, 12, 15, "metal_light", "chiller_front"),
    el(3, 12, 3, 13, 14, 13, "ice_blue"),
    el(5, 14, 5, 11, 18, 11, "ice_blue"),
    el(0, 4, 5, 2, 9, 11, "copper"), el(14, 4, 5, 16, 9, 11, "copper"),
    el(0, 8, 5, 2, 10, 11, "copper"), el(14, 8, 5, 16, 10, 11, "copper"),
    el(5, 4, 0, 11, 10, 1, "chiller_front"),
], {"metal_light": T("metal_light"), "ice_blue": T("ice_blue"), "copper": T("copper"),
    "chiller_front": T("chiller_front"), "particle": T("ice_blue")})

model("waste_bin", [
    el(3, 0, 3, 13, 4, 13, "metal_dark", "bin_front"),
    el(2, 4, 2, 14, 10, 14, "waste_green", "bin_front"),
    el(1, 10, 1, 15, 13, 15, "metal_dark"),
    el(2, 13, 2, 14, 15, 14, "hazard"),
    el(6, 15, 6, 10, 17, 10, "metal_light"),
], {"metal_dark": T("metal_dark"), "metal_light": T("metal_light"),
    "waste_green": T("waste_green"), "hazard": T("hazard"),
    "bin_front": T("bin_front"), "particle": T("waste_green")})

for port in ["input_port", "output_port"]:
    model(port, [
        el(1, 0, 1, 15, 4, 15, "metal_dark", "port_front"),
        el(3, 4, 3, 13, 10, 13, "metal_light", "port_front"),
        el(2, 10, 2, 14, 12, 14, "copper"),
        el(4, 12, 4, 12, 14, 12, "metal_dark"),
        el(6, 14, 6, 10, 16, 10, "teal_glow" if port == "input_port" else "hazard"),
        el(5, 5, 0, 11, 9, 2, "port_front"),
    ], {"metal_dark": T("metal_dark"), "metal_light": T("metal_light"), "copper": T("copper"),
        "teal_glow": T("teal_glow"), "hazard": T("hazard"),
        "port_front": T("port_front"), "particle": T("metal_dark")})

BLOCKS = ["steam_boiler", "steam_pipe", "accelerator_controller", "accelerator_coil",
          "chiller", "waste_bin", "input_port", "output_port"]
for b in BLOCKS:
    p = ASSETS / "blockstates" / f"{b}.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    if b in ("steam_pipe", "accelerator_coil"):
        variants = {"": {"model": f"atomicforge:block/{b}"}}
    else:
        variants = {f"facing={d}": {"model": f"atomicforge:block/{b}", "y": y}
                    for d, y in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}
    p.write_text(json.dumps({"variants": variants}, indent=2))
    p = ASSETS / "models/item" / f"{b}.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({"parent": f"atomicforge:block/{b}"}, indent=2))
    p = DATA / "atomicforge/loot_table/blocks" / f"{b}.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"atomicforge:{b}"}],
        "conditions": [{"type": "minecraft:survives_explosion"}]}]}, indent=2))

for item in ["wrench", "radioactive_waste", "cold_water_bucket"]:
    p = ASSETS / "models/item" / f"{item}.json"
    p.write_text(json.dumps({"parent": "minecraft:item/generated",
                             "textures": {"layer0": f"atomicforge:item/{item}"}}, indent=2))

def recipe(name, pattern, key, result, count=1):
    p = DATA / "atomicforge/recipe" / f"{name}.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({"type": "minecraft:crafting_shaped", "pattern": pattern,
                             "key": {k: {"item": v} for k, v in key.items()},
                             "result": {"id": result, "count": count}}, indent=2))

I, C, G, R, D = ("minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:gold_ingot",
                 "minecraft:redstone", "minecraft:diamond")
recipe("steam_boiler", ["III", "IFI", "CCC"], {"I": I, "F": "minecraft:furnace", "C": C}, "atomicforge:steam_boiler")
recipe("steam_pipe", ["CCC", "III", "CCC"], {"I": I, "C": C}, "atomicforge:steam_pipe", 4)
recipe("accelerator_coil", ["CGC", "GRG", "CGC"], {"C": C, "G": G, "R": R}, "atomicforge:accelerator_coil", 2)
recipe("accelerator_controller", ["IRI", "CDC", "III"], {"I": I, "R": R, "C": C, "D": D}, "atomicforge:accelerator_controller")
recipe("chiller", ["CIC", "IWI", "CIC"], {"C": C, "I": I, "W": "minecraft:water_bucket"}, "atomicforge:chiller")
recipe("waste_bin", ["III", "IWI", "III"], {"I": I, "W": "minecraft:lime_dye"}, "atomicforge:waste_bin")
recipe("input_port", ["IHI", "ICI", "III"], {"I": I, "H": "minecraft:hopper", "C": "minecraft:chest"}, "atomicforge:input_port")
recipe("output_port", ["III", "ICI", "IHI"], {"I": I, "H": "minecraft:hopper", "C": "minecraft:chest"}, "atomicforge:output_port")
recipe("wrench", ["C C", " I ", " I "], {"C": C, "I": I}, "atomicforge:wrench")

p = DATA / "atomicforge/recipe/cold_water_bucket.json"
p.write_text(json.dumps({"type": "minecraft:crafting_shapeless",
                         "ingredients": [{"item": "minecraft:water_bucket"}, {"item": "minecraft:ice"}],
                         "result": {"id": "atomicforge:cold_water_bucket", "count": 1}}, indent=2))

lang = {
    "itemGroup.atomicforge": "Atomic Forge",
    "block.atomicforge.steam_boiler": "Steam Boiler",
    "block.atomicforge.steam_pipe": "Steam Pipe",
    "block.atomicforge.accelerator_controller": "Accelerator Controller",
    "block.atomicforge.accelerator_coil": "Accelerator Coil",
    "block.atomicforge.chiller": "Chiller",
    "block.atomicforge.waste_bin": "Radioactive Waste Bin",
    "block.atomicforge.input_port": "Input Port",
    "block.atomicforge.output_port": "Output Port",
    "item.atomicforge.wrench": "Atomic Wrench",
    "item.atomicforge.radioactive_waste": "Radioactive Waste",
    "item.atomicforge.cold_water_bucket": "Cold Water Bucket",
}
p = ASSETS / "lang/en_us.json"
p.parent.mkdir(parents=True, exist_ok=True)
p.write_text(json.dumps(lang, indent=2))

p = DATA / "minecraft/tags/block/mineable/pickaxe.json"
p.parent.mkdir(parents=True, exist_ok=True)
p.write_text(json.dumps({"replace": False,
                         "values": [f"atomicforge:{b}" for b in BLOCKS]}, indent=2))
print("assets done")

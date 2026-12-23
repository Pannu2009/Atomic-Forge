#!/usr/bin/env python3
"""Generate Atomic Forge bucket item icons (16x16, transparent).

Proper bucket silhouette: grey metal walls, rim, handle arc, coloured
liquid surface. Cold = blue, ice = pale cyan with chunks,
scalding = orange with bubbles.
"""
from PIL import Image, ImageDraw
import pathlib

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/atomicforge/textures/item"

DARK = (52, 58, 66, 255)
MID = (128, 138, 150, 255)
LIGHT = (196, 206, 216, 255)
SHADOW = (86, 94, 104, 255)


def bucket(liquid, liquid_light, liquid_dark, extras):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Handle arc
    d.arc([2, 0, 13, 7], start=180, end=360, fill=SHADOW, width=1)
    d.point([(2, 4), (13, 4)], fill=MID)
    # Body: trapezoid walls
    d.polygon([(3, 5), (12, 5), (11, 15), (4, 15)], fill=MID)
    d.polygon([(3, 5), (5, 5), (5, 15), (4, 15)], fill=LIGHT)
    d.polygon([(10, 5), (12, 5), (11, 15), (10, 15)], fill=SHADOW)
    # Outline
    d.line([(3, 5), (4, 15), (11, 15), (12, 5)], fill=DARK)
    # Rim + liquid surface
    d.rectangle([2, 4, 13, 6], fill=DARK)
    d.rectangle([3, 5, 12, 6], fill=liquid)
    d.rectangle([3, 5, 7, 5], fill=liquid_light)
    d.rectangle([9, 6, 12, 6], fill=liquid_dark)
    # Liquid level visible through front band
    d.rectangle([5, 8, 10, 13], fill=liquid_dark)
    d.rectangle([5, 8, 10, 9], fill=liquid)
    d.rectangle([6, 10, 7, 12], fill=liquid_light)
    extras(d)
    return img


def ice_chunks(d):
    pale = (240, 252, 255, 255)
    for x, y in [(5, 5), (9, 5), (7, 11), (9, 9)]:
        d.rectangle([x, y, x + 1, y], fill=pale)


def bubbles(d):
    hot = (255, 214, 120, 255)
    for x, y in [(6, 5), (10, 5), (8, 10), (6, 12)]:
        d.point((x, y), fill=hot)
    # steam wisps above rim (inside handle)
    steam = (255, 240, 220, 200)
    d.point([(6, 3), (6, 2), (9, 3), (10, 2)], fill=steam)


def cold_drops(d):
    drop = (170, 225, 255, 255)
    d.point([(6, 11), (9, 12)], fill=drop)


ICONS = {
    "cold_water_bucket.png": bucket((40, 130, 230, 255), (130, 205, 255, 255),
                                    (22, 84, 170, 255), cold_drops),
    "ice_water_bucket.png": bucket((165, 225, 245, 255), (225, 250, 255, 255),
                                   (105, 180, 220, 255), ice_chunks),
    "scalding_water_bucket.png": bucket((245, 130, 30, 255), (255, 190, 80, 255),
                                        (190, 80, 15, 255), bubbles),
}

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name, img in ICONS.items():
        img.save(OUT / name)
        print("wrote", name)

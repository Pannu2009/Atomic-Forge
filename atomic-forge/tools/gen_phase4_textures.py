"""Original Atomic Forge Phase 4 textures: graphite/cyan/orange, 32x32
to match existing block assets. Run: python3 tools/gen_phase4_textures.py"""
from PIL import Image, ImageDraw
import os
OUT = "src/main/resources/assets/atomicforge/textures"
GRAPHITE=(38,44,54,255); DARK=(22,27,35,255); EDGE=(88,102,120,255)
CYAN=(34,211,238,255); BLUE=(37,99,235,255); ORANGE=(249,115,22,255)
GREEN=(74,222,128,255); GREY=(100,116,139,255)
def base():
    im=Image.new("RGBA",(32,32),GRAPHITE); d=ImageDraw.Draw(im)
    d.rectangle([0,0,31,31],outline=EDGE,width=2)
    d.rectangle([3,3,28,28],outline=DARK,width=1)
    for x,y in [(4,4),(27,4),(4,27),(27,27)]: d.point((x,y),fill=EDGE)
    return im,d
def bolt(d,color):
    pts=[(17,5),(10,17),(15,17),(13,27),(23,13),(17,13)]
    d.polygon(pts,fill=color)
def front(active):
    im,d=base()
    d.rectangle([6,6,25,25],fill=DARK,outline=CYAN if active else GREY,width=1)
    bolt(d,CYAN if active else (71,85,105,255))
    d.rectangle([6,27,25,28],fill=ORANGE)
    d.ellipse([24,4,28,8],fill=GREEN if active else GREY)
    return im
def side():
    im,d=base()
    for y in (9,15,21): d.line([(6,y),(25,y)],fill=CYAN,width=2)
    d.rectangle([6,27,25,28],fill=ORANGE)
    return im
def top():
    im,d=base()
    d.ellipse([8,8,23,23],outline=CYAN,width=2)
    d.ellipse([13,13,18,18],fill=BLUE)
    d.rectangle([14,3,17,7],fill=ORANGE)
    return im
def bottom():
    im,d=base(); d.rectangle([8,8,23,23],fill=DARK,outline=GREY); return im
def fragment():
    im=Image.new("RGBA",(32,32),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.polygon([(16,3),(27,13),(16,29),(5,13)],fill=(165,243,252,255),outline=CYAN)
    d.polygon([(16,3),(27,13),(5,13)],fill=(224,242,254,255))
    d.line([(5,13),(27,13)],fill=CYAN,width=2)
    d.line([(16,3),(16,29)],fill=(103,232,249,255),width=1)
    return im
os.makedirs(f"{OUT}/block",exist_ok=True); os.makedirs(f"{OUT}/item",exist_ok=True)
front(False).save(f"{OUT}/block/creative_energy_injector_front.png")
front(True).save(f"{OUT}/block/creative_energy_injector_front_active.png")
side().save(f"{OUT}/block/creative_energy_injector_side.png")
top().save(f"{OUT}/block/creative_energy_injector_top.png")
bottom().save(f"{OUT}/block/creative_energy_injector_bottom.png")
fragment().save(f"{OUT}/item/diamond_fragment.png")
print("phase4 textures written")

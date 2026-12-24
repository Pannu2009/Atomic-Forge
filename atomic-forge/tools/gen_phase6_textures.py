# Phase 6 textures: heavy graphite frame + detailed animated coils.
# Vision: dark graphite casing, cyan energy channels, orange accents.
from PIL import Image, ImageDraw
import json, os
T='src/main/resources/assets/atomicforge/textures/block/'
G=(38,46,54); G2=(52,63,72); G3=(24,30,36); EDGE=(96,112,124)
CY=(34,211,238); CYD=(14,116,144); OR=(249,115,22); COP=(184,115,51)
def base():
    im=Image.new('RGB',(32,32),G); d=ImageDraw.Draw(im)
    for i in range(0,32,4): d.line([(i,0),(i,31)],fill=(34,42,50))
    return im,d
def frame(formed):
    im,d=base()
    # heavy bevel: thick outer rim + inner plate
    d.rectangle([0,0,31,31],outline=EDGE,width=3)
    d.rectangle([3,3,28,28],outline=G3,width=2)
    d.rectangle([6,6,25,25],fill=G2,outline=EDGE,width=1)
    d.rectangle([9,9,22,22],fill=G,outline=G3,width=1)
    # corner rivets
    for x,y in [(2,2),(27,2),(2,27),(27,27),(14,2),(14,27),(2,14),(27,14)]:
        d.rectangle([x,y,x+2,y+2],fill=EDGE); d.point((x+1,y+1),fill=(200,215,225))
    # cross brace
    d.line([(7,7),(24,24)],fill=G3,width=3); d.line([(24,7),(7,24)],fill=G3,width=3)
    d.rectangle([13,13,18,18],fill=G2,outline=EDGE)
    # orange hazard ticks + cyan channel
    for x in range(5,28,6): d.rectangle([x,29,x+3,30],fill=OR)
    ch=CY if formed else CYD
    d.rectangle([0,15,5,16],fill=ch); d.rectangle([26,15,31,16],fill=ch)
    d.rectangle([15,0,16,5],fill=ch); d.rectangle([15,26,16,31],fill=ch)
    if formed: d.rectangle([14,14,17,17],fill=CY)
    return im
def coil_front(phase,formed):
    im,d=base()
    d.rectangle([0,0,31,31],outline=EDGE,width=2)
    d.rectangle([3,3,28,28],outline=G3,width=2)
    # concentric coil rings (copper + cyan)
    for r,col,w in [(12,COP,3),(9,CYD,3),(6,COP,2)]:
        d.ellipse([16-r,16-r,15+r,15+r],outline=col,width=w)
    # rotating energy arcs by phase
    import math
    for k in range(4):
        a=math.radians(phase*30+k*90)
        x,y=16+11*math.cos(a),16+11*math.sin(a)
        d.ellipse([x-2,y-2,x+2,y+2],fill=CY if formed else CYD)
    core=CY if formed else CYD
    rr=3+(phase%2 if formed else 0)
    d.ellipse([16-rr,16-rr,15+rr,15+rr],fill=core)
    d.point((15,15),fill=(255,255,255))
    for x,y in [(2,2),(27,2),(2,27),(27,27)]: d.rectangle([x,y,x+2,y+2],fill=EDGE)
    d.rectangle([14,29,17,30],fill=OR)
    return im
def coil_side(phase,formed):
    im,d=base()
    d.rectangle([0,0,31,31],outline=EDGE,width=2)
    # horizontal coil bands with moving energy pulse
    for i,y in enumerate(range(4,29,6)):
        d.rectangle([3,y,28,y+3],fill=COP)
        d.rectangle([3,y+1,28,y+2],fill=(214,144,74))
        px=3+((phase*7+i*9)%24)
        d.rectangle([px,y,px+3,y+3],fill=CY if formed else CYD)
    d.rectangle([0,15,2,16],fill=CY if formed else CYD)
    d.rectangle([29,15,31,16],fill=CY if formed else CYD)
    for x in (2,27):
        for y in (2,27): d.rectangle([x,y,x+2,y+2],fill=EDGE)
    return im
def strip(fn,name):
    im=Image.new('RGB',(32,128))
    for f in range(4): im.paste(fn(f,True),(0,f*32))
    im.save(T+name+'.png')
    json.dump({"animation":{"frametime":4,"interpolate":False}},
              open(T+name+'.png.mcmeta','w'),indent=2)
frame(False).save(T+'structural_frame.png')
frame(True).save(T+'structural_frame_formed.png')
coil_front(0,False).save(T+'accelerator_coil.png')
coil_side(0,False).save(T+'accelerator_coil_side.png')
strip(coil_front,'accelerator_coil_formed')
strip(coil_side,'accelerator_coil_side_formed')
# preview montage (first frames)
prev=Image.new('RGB',(32*5,32),(13,22,26))
for i,n in enumerate(['structural_frame','structural_frame_formed','accelerator_coil','accelerator_coil_formed','accelerator_coil_side_formed']):
    prev.paste(Image.open(T+n+'.png').crop((0,0,32,32)),(i*32,0))
prev.resize((640,128),Image.NEAREST).save('/home/hatch/workspace/your_files/atomicforge-0.6.0-textures-preview.png')
print('textures done')

# Atomic Forge 3D structure (1.0.1, current)

Vision layout approved by Ajay: frame floor, coil ring layer(s) directly
on the floor, frame corner pillars rising to a frame top ring, tinted-glass sides
above the coils + tinted-glass roof, empty central chamber with hologram orb when formed.
Controller front-centre in the first coil layer. Ports replace any
non-corner perimeter cell of a coil layer.

| Tier | Bounds | Coil layers | Frame | Coil/Port cells | Tinted Glass | Controller | Total blocks |
|---|---|---|---|---|---|---|---|
| Experimental | 7x7x5 | 1 | 85 | 19 | 65 | 1 | 170 |
| Industrial | 11x11x7 | 2 | 181 | 71 | 189 | 1 | 442 |
| Advanced | 16x16x9 | 3 | 344 | 167 | 420 | 1 | 932 |

7x7 layer by layer (y=0 floor):
- y0: full Structural Frame floor (7x7)
- y1: ONE coil ring: frame corners, coils/ports on sides, controller front-centre, empty chamber
- y2-y3: frame corner pillars, tinted-glass sides
- y4: frame top ring, tinted-glass roof

11x11: y0 frame floor, y1-y2 coil rings (controller y1), y3-y5 pillars + tinted-glass sides, y6 top ring + tinted-glass roof.
16x16: y0 frame floor, y1-y3 coil rings (controller y1, either centre cell), y4-y7 pillars + tinted-glass sides, y8 top ring + tinted-glass roof.

Flat-ring and 0.6.0 multi-coil-wall builds no longer form; rebuild to this layout.

---
# Atomic Forge Phase 6 — 3D Accelerator Diagrams (PROPOSAL — approval gate)

Status: APPROVED (Ajay accepted 7x7x5 hologram direction) and IMPLEMENTED in 0.6.0 for all tiers.

Legend: `F` Structural Frame, `C` Accelerator Coil (any port may replace a non-corner `C` on middle layers), `@` Controller (front/south centre, middle layer; 16x16 either centre cell), `.` empty chamber air (must stay empty). Front = bottom row of each map. Controller faces outward (south), ring/chamber behind it — same placement as today, matching the vision image (docs/design/atomic-forge-vision.png in repo root): graphite frame pillars/corners, cyan coil ring walls, orange controller accent, open central chamber for the future hologram orb.

Rules proposed:
- Layer 1: full Structural Frame floor.
- Middle layers: frame corners (pillars), coil/port perimeter walls, empty chamber.
- Top layer: frame perimeter only, chamber open at top for orb/beam.
- Ports: any non-corner perimeter cell on any middle layer, multiple allowed (scales with tier: more wall cells).
- Whole 3D bounds validated server-side; smaller structure can never qualify as a larger tier (exact size match, largest-first check kept).
- Component removal invalidates; explicit linking and claim protection carried over from Phase 2/3.

## Experimental 7x7x5

Blocks: 85 Structural Frame + 59 Coil/Port cells + 1 Controller = 145 blocks. Bounds 7x7x5.

Layer 1 (floor):
```
FFFFFFF
FFFFFFF
FFFFFFF
FFFFFFF
FFFFFFF
FFFFFFF
FFFFFFF
```

Layers 2-4 (walls; layer 3 shown with controller, other middle layers have C where @ is):
```
FCCCCCF
C.....C
C.....C
C.....C
C.....C
C.....C
FCC@CCF
```

Layer 5 (top frame ring):
```
FFFFFFF
F.....F
F.....F
F.....F
F.....F
F.....F
FFFFFFF
```

## Industrial 11x11x7

Blocks: 181 Structural Frame + 179 Coil/Port cells + 1 Controller = 361 blocks. Bounds 11x11x7.

Layer 1 (floor):
```
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
FFFFFFFFFFF
```

Layers 2-6 (walls; layer 4 shown with controller, other middle layers have C where @ is):
```
FCCCCCCCCCF
C.........C
C.........C
C.........C
C.........C
C.........C
C.........C
C.........C
C.........C
C.........C
FCCCC@CCCCF
```

Layer 7 (top frame ring):
```
FFFFFFFFFFF
F.........F
F.........F
F.........F
F.........F
F.........F
F.........F
F.........F
F.........F
F.........F
FFFFFFFFFFF
```

## Advanced 16x16x9

Blocks: 344 Structural Frame + 391 Coil/Port cells + 1 Controller = 736 blocks. Bounds 16x16x9.

Layer 1 (floor):
```
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
FFFFFFFFFFFFFFFF
```

Layers 2-8 (walls; layer 5 shown with controller, other middle layers have C where @ is):
```
FCCCCCCCCCCCCCCF
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
C..............C
FCCCCCCC@CCCCCCF
```

Layer 9 (top frame ring):
```
FFFFFFFFFFFFFFFF
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
F..............F
FFFFFFFFFFFFFFFF
```

## Approval questions
1. Full frame floor on layer 1, or perimeter-only floor (cheaper, chamber open below)?
2. Top open (perimeter ring) or full frame roof?
3. Controller only on middle layer front centre — good?
4. Ports on any middle layer, or only the controller layer?
5. Block counts (145 / 361 / 736) acceptable for progression?

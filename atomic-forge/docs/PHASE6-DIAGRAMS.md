# Atomic Forge Phase 6 — 3D Accelerator Diagrams (PROPOSAL — approval gate)

Status: NOT implemented. 0.5.1 keeps the flat ring. 3D build starts only after Ajay/Charger approve these layouts.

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

#!/usr/bin/env python3
"""Render a mock of the v0.0.6 MachineScreen layout (controller + chiller)
plus a top-down formed-ring diagram, mirroring the Java coordinates."""
from PIL import Image, ImageDraw, ImageFont
import pathlib

S = 3
PANEL = (35, 43, 54); DARK = (23, 30, 40); HEADER = (44, 55, 70)
BORDER = (63, 210, 192); DIM = (70, 88, 107); SLOT = (16, 22, 30)
TEXT = (232, 244, 242); MUTED = (159, 180, 196)
try:
    FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 8 * S // 2)
    FONTB = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 9 * S // 2)
except OSError:
    FONT = FONTB = ImageFont.load_default()


def gui(title, status, hint, left, right, slots, labels, items, pct):
    img = Image.new("RGB", (196 * S, 202 * S), PANEL)
    d = ImageDraw.Draw(img)
    def R(x, y, w, h, c): d.rectangle([x * S, y * S, (x + w) * S - 1, (y + h) * S - 1], fill=c)
    def O(x, y, w, h, c): d.rectangle([x * S, y * S, (x + w) * S - 1, (y + h) * S - 1], outline=c, width=S // 2)
    def T(x, y, s, c=MUTED, f=FONT, anchor=None): d.text((x * S, y * S), s, fill=c, font=f, anchor=anchor)
    R(0, 0, 196, 16, HEADER); R(0, 16, 196, 1, BORDER); O(0, 0, 196, 202, DIM)
    R(8, 106, 180, 1, DIM)
    T(8, 3, title, TEXT, FONTB)
    T(98, 19, status, MUTED, FONT, "ma")
    if hint: T(98, 89, hint, MUTED, FONT, "ma")
    for gx, g in [(8, left), (172, right)]:
        R(gx, 34, 16, 62, DARK); O(gx, 34, 16, 62, DIM)
        label, frac, color = g
        fh = int(60 * frac)
        R(gx + 1, 95 - fh, 14, fh, color)
        for i in (1, 2, 3):
            R(gx + 1, 34 + 62 * i // 4, 4, 1, (10, 15, 20))
            R(gx + 11, 34 + 62 * i // 4, 4, 1, (10, 15, 20))
        T(gx + 8, 97, label, MUTED, FONT, "ma")
    for (sx, sy), lab, item in zip(slots, labels, items):
        R(sx - 1, sy - 1, 18, 18, SLOT); O(sx - 1, sy - 1, 18, 18, DIM)
        T(sx + 8, sy - 12, lab, MUTED, FONT, "ma")
        if item: T(sx + 8, sy + 3, item, TEXT, FONTB, "ma")
    # arrow
    R(82, 63, 22, 5, SLOT)
    for i in range(6): R(104 + i, 60 + i, 1, 11 - 2 * i, SLOT)
    fw = int(32 * pct)
    R(82, 63, min(22, fw), 5, BORDER)
    if pct > 0: T(98, 75, f"{int(pct * 100)}%", BORDER, FONT, "ma")
    R(40, 101, 116, 4, SLOT); R(40, 101, 70, 4, (216, 230, 238)); O(40, 101, 116, 4, DIM)
    T(17, 109, "Inventory")
    for row in range(3):
        for col in range(9):
            R(16 + col * 18, 121 + row * 18, 18, 18, SLOT); O(16 + col * 18, 121 + row * 18, 18, 18, DIM)
    for col in range(9):
        R(16 + col * 18, 179, 18, 18, SLOT); O(16 + col * 18, 179, 18, 18, DIM)
    return img


def ring():
    n, cell = 9, 17
    img = Image.new("RGB", (196 * S, 202 * S), (24, 32, 40))
    d = ImageDraw.Draw(img)
    d.text((98 * S, 8 * S), "Formed 7x7 ring (top view)", fill=TEXT, font=FONTB, anchor="ma")
    ox, oy = (196 - n * cell) // 2, 26
    for r in range(n):
        for c in range(n):
            x, y = ox + c * cell, oy + r * cell
            perim = r in (1, 7) or c in (1, 7)
            inside = 1 <= r <= 7 and 1 <= c <= 7
            if r == 4 and c == 4:
                d.rectangle([x * S, y * S, (x + cell) * S, (y + cell) * S], fill=(30, 90, 100), outline=BORDER, width=3)
                d.ellipse([(x + 6) * S, (y + 6) * S, (x + cell - 6) * S, (y + cell - 6) * S], fill=BORDER)
                d.text(((x + cell // 2) * S, (y + cell + 2) * S), "CORE", fill=BORDER, font=FONT, anchor="ma")
            elif inside and perim:
                port = (r == 4 and c in (1, 7))
                col = (90, 70, 30) if port else (52, 62, 74)
                d.rectangle([x * S, y * S, (x + cell) * S, (y + cell) * S], fill=col, outline=DIM, width=2)
                # beam strip toward ring neighbours
                if r in (1, 7): d.rectangle([x * S, (y + 9) * S, (x + cell) * S, (y + 13) * S], fill=BORDER)
                if c in (1, 7): d.rectangle([(x + 9) * S, y * S, (x + 13) * S, (y + cell) * S], fill=BORDER)
                if port:
                    d.text(((x + cell // 2) * S, (y + 5) * S), "I" if c == 1 else "O",
                           fill=(255, 210, 120), font=FONTB, anchor="ma")
            elif r == 8 and c == 4:
                d.rectangle([x * S, y * S, (x + cell) * S, (y + cell) * S], fill=(44, 55, 70), outline=BORDER, width=3)
                d.text(((x + cell // 2) * S, (y + 5) * S), "CTRL", fill=TEXT, font=FONT, anchor="ma")
    d.text((98 * S, 186 * S), "controller outside - ports in ring sides", fill=MUTED, font=FONT, anchor="ma")
    return img


def controller_info():
    img = Image.new("RGB", (196 * S, 202 * S), PANEL)
    d = ImageDraw.Draw(img)
    def R(x, y, w, h, c): d.rectangle([x * S, y * S, (x + w) * S - 1, (y + h) * S - 1], fill=c)
    def O(x, y, w, h, c): d.rectangle([x * S, y * S, (x + w) * S - 1, (y + h) * S - 1], outline=c, width=S // 2)
    def T(x, y, s, c=MUTED, f=FONT, a=None): d.text((x * S, y * S), s, fill=c, font=f, anchor=a)
    R(0, 0, 196, 16, HEADER); R(0, 16, 196, 1, BORDER); O(0, 0, 196, 202, DIM)
    T(8, 3, "Accelerator Controller", TEXT, FONTB)
    T(98, 19, "Ring 7x7 formed", MUTED, FONT, "ma")
    for gx, (lab, frac, col, amt) in [(8, ("Cold", .7, (127,212,255), "7000mb")),
                                      (172, ("Hot", .25, (255,154,60), "2500mb"))]:
        R(gx, 34, 16, 62, DARK); O(gx, 34, 16, 62, DIM)
        fh = int(60 * frac); R(gx + 1, 95 - fh, 14, fh, col)
        T(gx + 8, 97, lab, MUTED, FONT, "ma"); T(gx + 8, 107, amt, MUTED, FONT, "ma")
    rx, ry, rs = 58, 32, 80
    R(rx, ry, rs, 4, BORDER); R(rx, ry + rs - 4, rs, 4, BORDER)
    R(rx, ry, 4, rs, BORDER); R(rx + rs - 4, ry, 4, rs, BORDER)
    cx, cy = rx + rs // 2, ry + rs // 2
    R(cx - 7, cy - 7, 14, 14, DARK); O(cx - 7, cy - 7, 14, 14, BORDER); R(cx - 2, cy - 2, 5, 5, BORDER)
    R(cx - 5, ry + rs + 6, 10, 8, HEADER); O(cx - 5, ry + rs + 6, 10, 8, BORDER)
    T(98, 125, "Cold water 4C is enough", MUTED, FONT, "ma")
    T(20, 131, "Steam 3200 / 8000")
    R(20, 142, 156, 6, SLOT); R(20, 142, 62, 6, (216, 230, 238)); O(20, 142, 156, 6, DIM)
    T(20, 151, "Working 45%", BORDER)
    T(176, 151, "Max ring ports: 2", MUTED, FONT, "ra")
    R(20, 162, 156, 8, SLOT); R(20, 162, 70, 8, BORDER); O(20, 162, 156, 8, DIM)
    T(98, 181, "Feed via ring ports / pipes", MUTED, FONT, "ma")
    return img

ctrl = controller_info()
chil = gui("Chiller", "Steam 800  Charge 3", "Snow / ice makes cold water",
           ("Water", 0.5, (60, 123, 212)), ("Cold", 0.8, (127, 212, 255)),
           [(52, 42), (52, 70), (126, 42), (126, 70)],
           ["Catalyst", "Water", "Empty", "Out"], ["Ice", "B", "", "B"], 0.6)
sheet = Image.new("RGB", (196 * S * 3 + 24, 202 * S + 12), (16, 20, 26))
for i, im in enumerate([ctrl, chil, ring()]):
    sheet.paste(im, (6 + i * (196 * S + 6), 6))
out = pathlib.Path.home() / "workspace/your_files/atomic-forge-0.0.6-gui-preview.png"
sheet.save(out)
print(out)

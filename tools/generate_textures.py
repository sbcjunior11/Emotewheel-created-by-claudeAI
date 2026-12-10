#!/usr/bin/env python3
"""
CoconutMC resource-pack generator.
Draws every texture procedurally (original pixel art, no third-party assets) and writes all JSON
(item models, item definitions, font, particles, pack.mcmeta) into ../resourcepack.

Usage:  python3 tools/generate_textures.py        (needs Pillow)
Then:   python3 tools/build_pack.py              (zips the pack and prints its SHA-1)
"""
import json, math, os, shutil
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "resourcepack")
NS = os.path.join(ROOT, "assets", "coconutmc")
MC = os.path.join(ROOT, "assets", "minecraft")

# ── brand palette ────────────────────────────────────────────────────────────
CYAN, TURQ, GREEN, BLUE = (0, 229, 255), (29, 233, 182), (52, 232, 160), (61, 123, 255)
PURPLE, GOLD, WHITE, PINK = (176, 77, 255), (255, 201, 51), (240, 252, 255), (255, 122, 184)
BROWN, BROWN_L, BROWN_D = (139, 90, 43), (197, 138, 74), (74, 42, 18)
NAVY, NAVY_D, CHAR = (8, 28, 44), (5, 14, 22), (14, 18, 24)
SKIN, MAGENTA, RED = (242, 194, 139), (255, 61, 203), (255, 77, 109)
RARITY = {"common": CYAN, "rare": BLUE, "epic": PURPLE, "legendary": GOLD}
EMOTES = ["coconut_wave", "coconut_dance", "island_vibes", "coconut_flex", "tropical_spin", "surfs_up",
          "coconut_laugh", "island_king", "neon_shuffle", "hologram_pose", "coconut_drop", "cyber_wave",
          "paradise_aura", "victory_burst", "moonwalk", "legendary_coconut"]


def rgba(c, a=255): return (c[0], c[1], c[2], a)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
def path(*p):
    f = os.path.join(*p); os.makedirs(os.path.dirname(f), exist_ok=True); return f
def save(img, *p): img.save(path(*p))
def jwrite(obj, *p):
    with open(path(*p), "w") as f: json.dump(obj, f, indent=2)


class Pix:
    """Tiny pixel-art canvas."""
    def __init__(self, w, h=None, bg=(0, 0, 0, 0)):
        self.img = Image.new("RGBA", (w, h or w), bg); self.px = self.img.load(); self.w, self.h = self.img.size
    def p(self, x, y, c, a=255):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h:
            c = rgba(c, a) if len(c) == 3 else c
            if c[3] == 255 or self.px[x, y][3] == 0: self.px[x, y] = c
            else:  # alpha blend
                o = self.px[x, y]; al = c[3] / 255.0
                self.px[x, y] = tuple(int(o[i] * (1 - al) + c[i] * al) for i in range(3)) + (max(o[3], c[3]),)
    def r(self, x0, y0, x1, y1, c, a=255):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1): self.p(x, y, c, a)
    def l(self, x0, y0, x1, y1, c, a=255):
        dx, dy = abs(x1 - x0), -abs(y1 - y0); sx = 1 if x0 < x1 else -1; sy = 1 if y0 < y1 else -1; err = dx + dy
        while True:
            self.p(x0, y0, c, a)
            if x0 == x1 and y0 == y1: break
            e2 = 2 * err
            if e2 >= dy: err += dy; x0 += sx
            if e2 <= dx: err += dx; y0 += sy
    def c(self, cx, cy, rad, c, fill=True, a=255):
        for y in range(int(cy - rad - 1), int(cy + rad + 2)):
            for x in range(int(cx - rad - 1), int(cx + rad + 2)):
                d = math.hypot(x - cx, y - cy)
                if (fill and d <= rad + 0.2) or (not fill and rad - 0.7 <= d <= rad + 0.3): self.p(x, y, c, a)
    def rr(self, x0, y0, x1, y1, fill=None, outline=None, fa=255, oa=255):
        """rounded rectangle with 1px cut corners"""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                corner = (x in (x0, x1)) and (y in (y0, y1))
                if corner: continue
                edge = x in (x0, x1) or y in (y0, y1)
                if edge and outline: self.p(x, y, outline, oa)
                elif not edge and fill: self.p(x, y, fill, fa)
    def paste(self, other, x, y, alpha=1.0):
        o = other.img.copy()
        if alpha < 1: o.putalpha(o.getchannel("A").point(lambda v: int(v * alpha)))
        self.img.alpha_composite(o, (x, y))


# ══════════════════════════════════════════════════════════════════════════════
# Emblem – futuristic coconut + tropical leaf inside a technological ring
# ══════════════════════════════════════════════════════════════════════════════
def emblem(size=64, phase=0.0, bg=True):
    s = size; k = s / 64.0
    im = Pix(s)
    cx = cy = s / 2 - 0.5
    R = s * 0.47
    if bg: im.c(cx, cy, R, NAVY_D, True)
    if bg: im.c(cx, cy, R * 0.86, mix(NAVY, NAVY_D, 0.4), True)
    # ring + tech ticks
    thick = max(1, round(1.6 * k))
    for t in range(thick):
        im.c(cx, cy, R - t, CYAN, False, 255 if t == 0 else 170)
    for i in range(16):
        a = i * math.pi / 8 + phase * math.pi / 8
        lit = (i % 4 == 0)
        r0, r1 = R - thick - (2 * k if lit else 1 * k), R - thick
        for t in range(int(max(1, (r1 - r0)))):
            rr_ = r1 - t
            im.p(cx + math.cos(a) * rr_, cy + math.sin(a) * rr_, WHITE if lit else TURQ, 255 if lit else 150)
    # soft glow
    for g in range(1, max(2, int(3 * k))):
        im.c(cx, cy, R + g, CYAN, False, max(10, 70 - g * 25))
    # coconut
    ccx, ccy, cr = cx - 1 * k, cy + 3 * k, s * 0.27
    im.c(ccx, ccy, cr + max(1, k * 1.2), CYAN, True, 255)       # neon outline
    im.c(ccx, ccy, cr, BROWN, True)
    im.c(ccx - cr * 0.25, ccy - cr * 0.3, cr * 0.55, BROWN_L, True, 160)   # highlight
    im.c(ccx + cr * 0.4, ccy + cr * 0.45, cr * 0.5, BROWN_D, True, 120)    # shade
    for dx, dy in ((-0.28, 0.05), (0.28, 0.05), (0.0, 0.42)):                 # the three "eyes"
        im.c(ccx + dx * cr * 1.4, ccy + dy * cr * 1.4 - 0.1 * cr, max(1, cr * 0.13), BROWN_D, True)
    # circuit traces on the coconut
    im.l(round(ccx - cr * 0.9), round(ccy + cr * 0.25), round(ccx - cr * 0.45), round(ccy + cr * 0.25), TURQ)
    im.l(round(ccx + cr * 0.45), round(ccy + cr * 0.55), round(ccx + cr * 0.9), round(ccy + cr * 0.55), TURQ)
    # leaf (polygon)
    d = ImageDraw.Draw(im.img)
    lx, ly = cx + 2 * k, cy - 7 * k
    leaf = [(lx, ly), (lx + 9 * k, ly - 12 * k), (lx + 19 * k, ly - 12 * k), (lx + 14 * k, ly - 2 * k), (lx + 5 * k, ly + 2 * k)]
    d.polygon(leaf, fill=rgba(GREEN), outline=rgba(WHITE if s >= 32 else GREEN))
    d.line([(lx, ly), (lx + 17 * k, ly - 10 * k)], fill=rgba(mix(GREEN, NAVY_D, 0.5)), width=1)
    return im


# ══════════════════════════════════════════════════════════════════════════════
# 16x16 emote icons (drawn on a navy tile; the rarity frame is a separate overlay)
# ══════════════════════════════════════════════════════════════════════════════
def tile():
    t = Pix(16)
    for y in range(16):
        for x in range(16):
            if (x in (0, 15)) and (y in (0, 15)): continue
            t.p(x, y, mix(NAVY, NAVY_D, y / 15.0))
    return t


def shape_outline(shape, col):
    """adds a 1px outline around the opaque pixels of a transparent-background Pix"""
    src = shape.img.copy(); sp = src.load()
    for y in range(shape.h):
        for x in range(shape.w):
            if sp[x, y][3] == 0 and any(0 <= x + dx < shape.w and 0 <= y + dy < shape.h and sp[x + dx, y + dy][3] > 0
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                shape.px[x, y] = rgba(col)


def ic_wave(t):
    h = Pix(16); dark = mix(SKIN, BROWN, 0.55)
    h.r(4, 8, 11, 12, SKIN)                                           # palm
    for x0 in (4, 7, 10): h.r(x0, 3 if x0 == 7 else 4, x0 + 1, 7, SKIN)   # three fingers with gaps
    h.r(2, 9, 3, 10, SKIN); h.p(3, 8, SKIN)                           # thumb
    shape_outline(h, dark)
    h.l(5, 12, 10, 12, mix(SKIN, BROWN, 0.35))
    t.img.alpha_composite(h.img)
    for (x, y) in ((13, 5), (14, 6), (14, 7), (14, 8), (12, 2), (13, 2), (14, 3)): t.p(x, y, CYAN)
    t.p(1, 4, CYAN); t.p(1, 5, CYAN); t.p(1, 6, CYAN)

def ic_dance(t):
    t.c(8, 3.5, 1.5, CYAN); t.l(8, 5, 8, 9, CYAN); t.l(8, 6, 4, 4, CYAN); t.l(8, 6, 12, 8, CYAN)
    t.l(8, 9, 5, 13, CYAN); t.l(8, 9, 11, 12, CYAN)
    for (x, y) in ((12, 2), (12, 3), (12, 4), (13, 2), (14, 3)): t.p(x, y, GREEN)
    t.p(11, 5, GREEN); t.p(3, 11, GREEN); t.p(2, 10, TURQ)

def ic_vibes(t):
    for (x, y) in ((8, 12), (8, 11), (7, 10), (7, 9), (8, 8), (8, 7)): t.p(x, y, BROWN_L)
    for (x, y) in ((8, 12), (7, 10), (8, 8)): t.p(x + 1, y, BROWN)
    for (x1, y1) in ((2, 7), (4, 4), (8, 2), (12, 4), (14, 7)): t.l(8, 7, x1, y1, GREEN)
    for (x1, y1) in ((3, 8), (13, 8)): t.l(8, 7, x1, y1, mix(GREEN, NAVY, 0.4))
    t.p(7, 8, BROWN); t.p(9, 8, BROWN); t.c(12, 11, 1, GOLD)
    for x in range(2, 14):
        t.p(x, 13 if x % 2 == 0 else 14, CYAN)

def ic_flex(t):
    h = Pix(16); dark = mix(SKIN, BROWN, 0.55)
    h.r(3, 9, 10, 12, SKIN); h.r(9, 4, 11, 9, SKIN); h.r(8, 2, 12, 5, SKIN); h.c(6.5, 7, 2.8, SKIN)
    shape_outline(h, dark)
    h.p(6, 6, mix(SKIN, WHITE, 0.6)); h.p(5, 7, mix(SKIN, WHITE, 0.4)); h.l(9, 3, 11, 3, dark); h.l(4, 12, 10, 12, dark)
    t.img.alpha_composite(h.img)
    for (x, y) in ((13, 6), (12, 7), (14, 7), (13, 8)): t.p(x, y, GOLD)
    t.p(13, 7, WHITE); t.p(2, 4, GOLD); t.p(2, 3, GOLD, 160)

def ic_spin(t):
    for a in range(0, 360, 12):
        if 290 <= a <= 340: continue
        t.p(8 + math.cos(math.radians(a)) * 5.2, 8 + math.sin(math.radians(a)) * 5.2, CYAN)
    t.l(12, 3, 14, 4, CYAN); t.l(13, 2, 14, 4, CYAN); t.l(14, 4, 12, 5, CYAN)
    t.c(8, 8, 1.6, BROWN); t.p(8, 8, BROWN_L); t.p(3, 4, GREEN); t.p(12, 12, GREEN)

def ic_surf(t):
    for a in range(180, 360, 6):
        t.p(7 + math.cos(math.radians(a)) * 5.5, 10 + math.sin(math.radians(a)) * 6, CYAN)
    for a in range(200, 330, 6):
        t.p(7 + math.cos(math.radians(a)) * 3.8, 10 + math.sin(math.radians(a)) * 4.5, BLUE)
    t.p(12, 6, WHITE); t.p(12, 5, WHITE); t.p(11, 4, WHITE)
    t.l(2, 12, 13, 13, GOLD); t.l(2, 13, 13, 14, mix(GOLD, BROWN, 0.5))
    t.p(5, 11, WHITE); t.p(9, 10, WHITE)

def ic_laugh(t):
    t.c(8, 8, 5.3, BROWN); t.c(6, 6, 2.5, BROWN_L, True, 150)
    for (x, y) in ((5, 7), (6, 6), (7, 7), (9, 7), (10, 6), (11, 7)): t.p(x, y, BROWN_D)
    t.r(6, 9, 10, 10, (42, 15, 5)); t.r(7, 11, 9, 11, (42, 15, 5)); t.p(8, 10, PINK); t.r(6, 9, 10, 9, WHITE)
    t.p(4, 8, CYAN); t.p(12, 8, CYAN); t.p(3, 9, CYAN); t.p(13, 9, CYAN)

def ic_king(t):
    t.r(3, 9, 12, 12, GOLD); t.r(3, 5, 4, 9, GOLD); t.r(7, 4, 8, 9, GOLD); t.r(11, 5, 12, 9, GOLD)
    t.r(5, 8, 6, 9, GOLD); t.r(9, 8, 10, 9, GOLD); t.r(3, 12, 12, 12, mix(GOLD, BROWN, 0.45))
    t.p(4, 5, WHITE); t.p(8, 4, WHITE); t.p(12, 5, WHITE)
    t.p(4, 10, RED); t.p(7, 10, CYAN); t.p(8, 10, CYAN); t.p(11, 10, PURPLE)
    t.p(2, 3, WHITE, 160); t.p(13, 2, WHITE, 160)

def ic_shuffle(t):
    t.r(3, 7, 5, 11, CYAN); t.r(3, 11, 8, 12, CYAN); t.r(3, 12, 8, 12, mix(CYAN, NAVY, 0.4))
    t.r(10, 3, 12, 7, MAGENTA); t.r(10, 7, 14, 8, MAGENTA); t.r(10, 8, 14, 8, mix(MAGENTA, NAVY, 0.4))
    t.l(1, 8, 2, 8, WHITE, 150); t.l(1, 10, 2, 10, WHITE, 100); t.l(8, 4, 9, 4, WHITE, 150); t.l(7, 6, 8, 6, WHITE, 100)
    t.p(6, 4, GOLD); t.p(7, 3, GOLD); t.p(6, 5, GOLD)

def ic_holo(t):
    t.c(8, 6, 3, CYAN, False); t.c(8, 6, 2.4, CYAN, True, 50)
    t.l(3, 13, 3, 11, CYAN); t.l(3, 11, 5, 9, CYAN); t.l(11, 9, 13, 11, CYAN); t.l(13, 11, 13, 13, CYAN); t.l(5, 9, 11, 9, CYAN, 140)
    for y in (4, 6, 8):
        for x in range(5, 12):
            if math.hypot(x - 8, y - 6) <= 2.4: t.p(x, y, CYAN, 190)
    for y in (10, 12):
        for x in range(4, 13): t.p(x, y, CYAN, 120)
    t.l(2, 14, 14, 14, BLUE, 200); t.p(8, 6, WHITE); t.p(7, 5, WHITE, 140)

def ic_drop(t):
    t.c(8, 10, 3.6, BROWN); t.c(7, 9, 1.8, BROWN_L, True, 150)
    for (x, y) in ((7, 9), (9, 9), (8, 11)): t.p(x, y, BROWN_D)
    for x in (6, 8, 10): t.l(x, 1, x, 4 if x == 8 else 3, WHITE, 200)
    for (x, y) in ((3, 13), (13, 13), (4, 12), (12, 12), (2, 11), (14, 11)): t.p(x, y, GOLD)
    t.p(8, 6, GREEN); t.p(9, 5, GREEN)

def ic_cyber(t):
    pts = [(x, 8 + round(3 * math.sin((x - 2) * 0.75))) for x in range(2, 14)]
    for (x, y) in pts: t.p(x, y, CYAN); t.p(x, y + 1, BLUE, 150)
    for (x, y) in pts[1::3]: t.p(x, y, WHITE); t.p(x, y - 1, CYAN, 120)
    for (x, y) in ((2, 3), (3, 3), (13, 13), (12, 13), (2, 13), (13, 3)): t.p(x, y, TURQ, 200)

def ic_aura(t):
    for k in range(5):
        a = math.radians(-90 + k * 72)
        t.c(8 + math.cos(a) * 3.4, 8 + math.sin(a) * 3.4, 2.1, PINK)
    t.c(8, 8, 1.6, GOLD); t.p(8, 8, WHITE)
    for (x, y) in ((3, 3), (12, 3), (13, 12), (2, 12)):
        t.p(x, y, GREEN); t.p(x - 1, y, GREEN, 150); t.p(x + 1, y, GREEN, 150); t.p(x, y - 1, GREEN, 150); t.p(x, y + 1, GREEN, 150)

def ic_burst(t):
    cols = [GOLD, WHITE, PINK, CYAN]
    for i in range(8):
        a = i * math.pi / 4; c = cols[i % 4]; ln = 6 if i % 2 == 0 else 4.5
        for r_ in range(2, int(ln) + 1): t.p(8 + math.cos(a) * r_, 8 + math.sin(a) * r_, c)
    t.r(7, 7, 8, 8, WHITE)
    for (x, y) in ((2, 2), (13, 3), (3, 13), (13, 13)): t.p(x, y, mix(GOLD, WHITE, 0.5))

def ic_moon(t):
    t.c(7, 7, 5, mix(WHITE, BLUE, 0.15), True)
    t.c(9.5, 6, 4.2, mix(NAVY, NAVY_D, 0.5), True)
    t.l(8, 13, 13, 13, CYAN); t.l(9, 12, 12, 12, CYAN, 120); t.p(7, 13, CYAN); t.p(8, 12, CYAN)
    t.p(12, 3, WHITE); t.p(13, 5, WHITE, 180); t.p(3, 12, WHITE, 140)

def ic_legend(t):
    for i in range(8):
        a = i * math.pi / 4
        for r_ in (6, 7): t.p(8 + math.cos(a) * r_, 8 + math.sin(a) * r_, mix(GOLD, WHITE, 0.4 if i % 2 else 0))
    t.c(8, 8, 4.3, GOLD); t.c(8, 8, 4.3, mix(GOLD, WHITE, 0.5), False)
    t.c(7, 7, 2, mix(GOLD, WHITE, 0.6), True, 190); t.c(9.5, 9.5, 2.5, mix(GOLD, BROWN, 0.5), True, 120)
    for (x, y) in ((7, 8), (9, 8), (8, 10)): t.p(x, y, BROWN_D)

ICONS = dict(zip(EMOTES, [ic_wave, ic_dance, ic_vibes, ic_flex, ic_spin, ic_surf, ic_laugh, ic_king,
                          ic_shuffle, ic_holo, ic_drop, ic_cyber, ic_aura, ic_burst, ic_moon, ic_legend]))


def frame_strip(color, rarity, n=8):
    """Animated 16x16 rarity border: a soft shimmer travelling around the edge."""
    out = Image.new("RGBA", (16, 16 * n), (0, 0, 0, 0))
    per = [(x, 0) for x in range(16)] + [(15, y) for y in range(1, 16)] + [(x, 15) for x in range(14, -1, -1)] + [(0, y) for y in range(14, 0, -1)]
    for f in range(n):
        fr = Pix(16)
        for i, (x, y) in enumerate(per):
            if (x in (0, 15)) and (y in (0, 15)): continue
            ph = (i / len(per) - f / n) % 1.0
            b = 0.55 + 0.45 * (0.5 + 0.5 * math.cos(ph * 2 * math.pi * (2 if rarity in ("epic", "legendary") else 1)))
            fr.p(x, y, mix((0, 0, 0), color, b))
        for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):       # tech corner accents
            fr.p(x, y, mix(color, WHITE, 0.35))
        for (x, y) in ((2, 1), (1, 2), (13, 1), (14, 2), (1, 13), (2, 14), (14, 13), (13, 14)): fr.p(x, y, color, 150)
        for i in range(1, 15):                                     # faint inner glow
            for (x, y) in ((i, 1), (i, 14), (1, i), (14, i)): fr.p(x, y, color, 30)
        if rarity == "legendary":                                  # travelling sparkle
            sx, sy = per[(f * len(per) // n) % len(per)]
            fr.p(min(14, max(1, sx)), min(14, max(1, sy)), WHITE)
        out.paste(fr.img, (0, 16 * f))
    return out


def locked_overlay():
    t = Pix(16)
    for y in range(1, 15):
        for x in range(1, 15): t.p(x, y, (4, 8, 14), 150)
    t.r(5, 8, 10, 12, (176, 188, 198)); t.r(6, 9, 9, 11, (140, 152, 164))
    for (x, y) in ((6, 5), (6, 6), (6, 7), (9, 5), (9, 6), (9, 7), (7, 4), (8, 4)): t.p(x, y, (176, 188, 198))
    t.p(7, 10, (30, 36, 44)); t.p(8, 10, (30, 36, 44)); t.p(7, 11, (30, 36, 44)); t.p(8, 11, (30, 36, 44))
    return t.img


# ── 16x16 UI icons ───────────────────────────────────────────────────────────
def ui_base():
    t = Pix(16); t.rr(0, 0, 15, 15, mix(NAVY, NAVY_D, 0.5), mix(CYAN, NAVY, 0.55)); return t

def ui_empty():
    t = Pix(16)
    for i in range(2, 14, 2):
        t.p(i, 2, CYAN, 140); t.p(i, 13, CYAN, 140); t.p(2, i, CYAN, 140); t.p(13, i, CYAN, 140)
    t.l(6, 8, 10, 8, CYAN, 190); t.l(8, 6, 8, 10, CYAN, 190); return t

def ui_collection():
    t = ui_base()
    for (x, y) in ((3, 3), (9, 3), (3, 9), (9, 9)): t.r(x, y, x + 3, y + 3, CYAN, 220); t.p(x + 1, y + 1, WHITE)
    return t

def ui_stop():
    t = ui_base(); t.c(8, 8, 5, RED, False); t.l(5, 5, 10, 10, RED); t.l(5, 10, 10, 5, RED); return t

def ui_star(on):
    t = ui_base(); col = CYAN if on else (90, 105, 115)
    t.l(8, 2, 8, 13, col); t.l(2, 8, 13, 8, col); t.l(4, 4, 11, 11, col, 160); t.l(4, 11, 11, 4, col, 160); t.p(8, 8, WHITE if on else col)
    if not on: t.l(3, 3, 12, 12, RED); t.l(3, 4, 11, 12, RED)
    return t

def ui_sound(on):
    t = ui_base(); col = CYAN if on else (90, 105, 115)
    t.r(3, 6, 5, 9, col); t.l(6, 5, 6, 10, col); t.l(7, 4, 7, 11, col); t.l(8, 3, 8, 12, col)
    if on:
        for (x, y) in ((10, 6), (10, 9), (11, 5), (11, 10), (12, 4), (12, 11), (11, 7), (11, 8)): t.p(x, y, TURQ)
    else: t.l(3, 3, 12, 12, RED); t.l(3, 4, 11, 12, RED)
    return t

def ui_slot():
    t = ui_base(); t.c(8, 8, 4.5, CYAN, False, 160); return t

def ui_arrow(direction):
    t = ui_base()
    if direction == "prev": t.l(10, 4, 5, 8, CYAN); t.l(5, 8, 10, 12, CYAN); t.l(11, 4, 6, 8, CYAN); t.l(6, 8, 11, 12, CYAN)
    elif direction == "next": t.l(5, 4, 10, 8, CYAN); t.l(10, 8, 5, 12, CYAN); t.l(4, 4, 9, 8, CYAN); t.l(9, 8, 4, 12, CYAN)
    else:  # back: arrow left + bar
        t.l(4, 8, 12, 8, CYAN); t.l(4, 8, 7, 5, CYAN); t.l(4, 8, 7, 11, CYAN); t.p(5, 8, WHITE)
    return t

def fx_coconut():
    t = Pix(16)
    t.c(8, 9, 6, BROWN); t.c(8, 9, 6, BROWN_D, False); t.c(6, 7, 3, BROWN_L, True, 150); t.c(10.5, 11.5, 3, BROWN_D, True, 120)
    for (x, y) in ((6, 8), (10, 8), (8, 11)): t.c(x, y, 0.8, (30, 14, 5), True)
    for (x, y) in ((8, 3), (9, 2), (10, 2), (11, 3), (10, 3), (9, 3)): t.p(x, y, GREEN)
    t.p(7, 3, TURQ)
    return t

def fx_crown():
    t = Pix(16)
    t.r(2, 9, 13, 12, GOLD); t.r(2, 4, 3, 9, GOLD); t.r(7, 3, 8, 9, GOLD); t.r(12, 4, 13, 9, GOLD)
    t.r(4, 7, 6, 9, GOLD); t.r(9, 7, 11, 9, GOLD); t.r(2, 12, 13, 12, mix(GOLD, BROWN, 0.45)); t.r(2, 9, 13, 9, mix(GOLD, WHITE, 0.35))
    for (x, y) in ((2, 3), (7, 2), (12, 3)): t.p(x, y, WHITE); t.p(x + 1, y, WHITE)
    t.p(4, 10, RED); t.p(7, 10, CYAN); t.p(8, 10, CYAN); t.p(11, 10, PURPLE)
    return t

def fx_board():
    t = Pix(16)
    for y in range(1, 15):
        hw = round(3.2 * math.sqrt(max(0.0, 1 - ((y - 7.5) / 7.2) ** 2)))
        for x in range(8 - hw - 1, 8 + hw):
            edge = x in (8 - hw - 1, 8 + hw - 1)
            t.p(x, y, mix(CYAN, WHITE, 0.55) if edge else CYAN)
    t.l(7, 2, 7, 13, WHITE); t.l(8, 3, 8, 12, mix(BLUE, WHITE, 0.2))
    t.r(6, 12, 9, 13, GOLD); t.p(7, 6, PINK); t.p(8, 9, PINK)
    return t


# ══════════════════════════════════════════════════════════════════════════════
# GUI backgrounds (256x256 bitmap-font glyphs; panel is 176 wide)
# ══════════════════════════════════════════════════════════════════════════════
def try_font(size):
    try: return ImageFont.load_default(size=size)
    except Exception: return ImageFont.load_default()

def panel_base(w, h):
    g = Pix(256)
    for y in range(h):
        for x in range(w):
            g.px[x, y] = rgba(mix((9, 30, 48), (11, 15, 22), y / h))
    for y in range(4, h - 4, 8):                         # faint dot grid
        for x in range(4, w - 4, 8): g.p(x, y, CYAN, 16)
    # outer neon border + inner shadow
    for x in range(w):
        g.p(x, 0, CYAN, 220); g.p(x, h - 1, CYAN, 220)
    for y in range(h): g.p(0, y, CYAN, 220); g.p(w - 1, y, CYAN, 220)
    for x in range(1, w - 1): g.p(x, 1, (3, 8, 14), 255); g.p(x, h - 2, (3, 8, 14), 255)
    for y in range(1, h - 1): g.p(1, y, (3, 8, 14), 255); g.p(w - 2, y, (3, 8, 14), 255)
    for (ax, ay, dx, dy) in ((3, 3, 1, 1), (w - 4, 3, -1, 1), (3, h - 4, 1, -1), (w - 4, h - 4, -1, -1)):  # tech corners
        for i in range(7): g.p(ax + dx * i, ay, TURQ); g.p(ax, ay + dy * i, TURQ)
        g.p(ax + dx, ay + dy, WHITE)
    for (x, y) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)): g.px[x, y] = rgba(NAVY_D)  # opaque corners
    return g

def plate(g, cx, cy, half=9, accent=CYAN, strong=140):
    g.rr(cx - half, cy - half, cx + half - 1, cy + half - 1, (7, 22, 36), accent, 255, strong)
    g.rr(cx - half + 1, cy - half + 1, cx + half - 2, cy + half - 2, None, accent, 255, 28)

def inventory_tray(g, w, h, label_y, first_row_y, hotbar_y):
    g.r(4, label_y - 3, w - 5, label_y + 9, (150, 175, 195)); g.r(4, label_y - 3, w - 5, label_y - 3, WHITE, 120)
    g.r(4, label_y + 10, w - 5, h - 5, (11, 22, 33), 255)
    for r in range(3):
        for c in range(9): g.rr(8 + c * 18 - 1, first_row_y + r * 18 - 1, 8 + c * 18 + 16, first_row_y + r * 18 + 16, (5, 13, 21), (30, 70, 95), 255, 200)
    for c in range(9): g.rr(8 + c * 18 - 1, hotbar_y - 1, 8 + c * 18 + 16, hotbar_y + 16, (5, 13, 21), (30, 70, 95), 255, 200)

FONT5 = {
 "C": [".###.", "#....", "#....", "#....", ".###."], "O": [".###.", "#...#", "#...#", "#...#", ".###."],
 "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#"], "U": ["#...#", "#...#", "#...#", "#...#", ".###."],
 "T": ["#####", "..#..", "..#..", "..#..", "..#.."], "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
 "E": ["#####", "#....", "####.", "#....", "#####"], "W": ["#...#", "#...#", "#.#.#", "##.##", "#...#"],
 "H": ["#...#", "#...#", "#####", "#...#", "#...#"], "L": ["#....", "#....", "#....", "#....", "#####"],
 "I": ["###", ".#.", ".#.", ".#.", "###"], " ": ["..", "..", "..", "..", ".."],
}

def pixel_text(g, text, cx, y, col=CYAN, a=235):
    widths = [len(FONT5[ch][0]) for ch in text]
    x = cx - (sum(widths) + len(text) - 1) // 2
    for ch, wd in zip(text, widths):
        for ry, row in enumerate(FONT5[ch]):
            for rx, v in enumerate(row):
                if v == "#": g.p(x + rx, y + ry, col, a)
        x += wd + 1

def header(g, w, text):
    pixel_text(g, text, w // 2, 5)
    for x in range(8, w - 8): g.p(x, 14, CYAN, 60)

def wheel_bg():
    W, H = 176, 204
    g = panel_base(W, H)
    slots = [4, 15, 25, 33, 40, 29, 19, 11]
    ctr = lambda s: (8 + (s % 9) * 18 + 8, 18 + (s // 9) * 18 + 8)
    cx, cy = ctr(22)
    # emblem watermark behind the hub
    g.paste(emblem(64, 0, bg=False), cx - 32, cy - 32, 0.22)
    # ring (octagon through slot centres) + spokes
    pts = [ctr(s) for s in slots]
    for i in range(8):
        g.l(*pts[i], *pts[(i + 1) % 8], CYAN, 70)
    for p in pts:
        g.l(cx, cy, *p, TURQ, 40)
    g.c(cx, cy, 22, CYAN, False, 90); g.c(cx, cy, 15, CYAN, False, 160)
    for a in range(0, 360, 15):
        r0, r1 = 24, 26 if a % 45 else 28
        for r_ in range(r0, r1): g.p(cx + math.cos(math.radians(a)) * r_, cy + math.sin(math.radians(a)) * r_, WHITE if a % 45 == 0 else TURQ, 140)
    g.c(cx, cy, 14, (6, 20, 32), True)
    for p in pts: plate(g, *p, accent=CYAN, strong=170)
    plate(g, cx, cy, 10, TURQ, 220)
    for s in (0, 8, 36, 44): plate(g, *ctr(s), accent=BLUE, strong=130)
    header(g, W, "COCONUTMC  EMOTE WHEEL")
    inventory_tray(g, W, H, 110, 122, 180)
    return g.img

def menu_bg():
    W, H = 176, 222
    g = panel_base(W, H)
    ctr = lambda s: (8 + (s % 9) * 18 + 8, 18 + (s // 9) * 18 + 8)
    g.paste(emblem(64, 0, bg=False), 56, 27, 0.10)
    for r in range(1, 4):
        for c in range(1, 8): plate(g, *ctr(r * 9 + c), 9, CYAN, 90)
    for c in range(8): plate(g, *ctr(36 + c), 9, TURQ, 110)
    for s in (44, 45, 49, 53): plate(g, *ctr(s), 9, BLUE, 120)
    for x in range(8, W - 8): g.p(x, 88, CYAN, 50); g.p(x, 107, CYAN, 50)
    header(g, W, "COCONUTMC  EMOTE COLLECTION")
    inventory_tray(g, W, H, 128, 140, 198)
    return g.img

def rarity_font():
    im = Pix(32, 8)
    for i, c in enumerate([CYAN, BLUE, PURPLE, GOLD]):
        ox = i * 8
        for y in range(8):
            for x in range(8):
                d = abs(x - 3.5) + abs(y - 3.5)
                if d <= 2.5: im.p(ox + x, y, mix(c, WHITE, 0.55) if d <= 1 else c)
                elif d <= 3.6: im.p(ox + x, y, c, 110)
    return im.img

def spark(frame, n=8):
    im = Pix(8)
    L = max(0, 3 - frame * 3 // n); col = mix(WHITE, CYAN, frame / (n - 1)); a = int(255 - frame * 22)
    im.p(3, 3, col, a); im.p(4, 3, col, a); im.p(3, 4, col, a); im.p(4, 4, col, a)
    for i in range(1, L + 1):
        for (x, y) in ((3 - i, 3), (4 + i, 4), (3, 3 - i), (4, 4 + i)): im.p(x, y, col, max(60, a - i * 50))
    return im.img


# ══════════════════════════════════════════════════════════════════════════════
def model_json(name, textures):
    return {"parent": "minecraft:item/generated", "textures": {f"layer{i}": t for i, t in enumerate(textures)}}

def item_def(model): return {"model": {"type": "minecraft:model", "model": model}}

def write_model(model_path, textures):
    jwrite(model_json(model_path, textures), NS, "models", "item", model_path + ".json")
    jwrite(item_def("coconutmc:item/" + model_path), NS, "items", model_path + ".json")

def anim_mcmeta(file, frametime, interpolate=True):
    jwrite({"animation": {"frametime": frametime, "interpolate": interpolate}}, file + ".mcmeta")

def main():
    if os.path.isdir(ROOT): shutil.rmtree(ROOT)
    tex = lambda *p: os.path.join(NS, "textures", *p)

    # pack meta + icon
    jwrite({"pack": {"min_format": [75, 0], "max_format": 200,
                     "description": [{"text": "CoconutMC ", "color": "#00E5FF", "bold": True},
                                     {"text": "Emote Wheel\n", "color": "#34E8A0", "bold": False},
                                     {"text": "Tropical Soul. Futuristic Style.", "color": "gray", "bold": False}]}},
           ROOT, "pack.mcmeta")
    pk = Pix(64, 64, rgba(NAVY_D)); pk.paste(emblem(64, 0, bg=True), 0, 0); save(pk.img, ROOT, "pack.png")
    save(emblem(256 // 2 * 2 // 2, 0).img.resize((256, 256), Image.NEAREST), ROOT, "..", "docs", "coconutmc_emblem.png")

    # emote icons + rarity frames + models
    for e in EMOTES:
        t = tile(); ICONS[e](t); save(t.img, *[tex("item", "emote", e + ".png")])
    for rar, col in RARITY.items():
        fp = tex("item", "frame", rar + ".png"); save(frame_strip(col, rar), fp); anim_mcmeta(fp, 3)
    save(locked_overlay(), tex("item", "frame", "locked.png"))
    for rar in RARITY:
        for e in EMOTES:
            write_model(f"emote/{rar}/{e}", [f"coconutmc:item/emote/{e}", f"coconutmc:item/frame/{rar}"])
            write_model(f"emote/{rar}/{e}_locked", [f"coconutmc:item/emote/{e}", f"coconutmc:item/frame/{rar}", "coconutmc:item/frame/locked"])

    # UI icons
    ui = {"empty_slot": ui_empty(), "collection": ui_collection(), "stop": ui_stop(), "fx_on": ui_star(True), "fx_off": ui_star(False),
          "sound_on": ui_sound(True), "sound_off": ui_sound(False), "slot": ui_slot(), "prev": ui_arrow("prev"),
          "next": ui_arrow("next"), "back": ui_arrow("back")}
    for n, t in ui.items():
        save(t.img, tex("item", "ui", n + ".png")); write_model("ui/" + n, ["coconutmc:item/ui/" + n])
    # animated logo (8 frames, pulsing ring)
    strip = Image.new("RGBA", (16, 16 * 8))
    for f in range(8):
        e = emblem(64, f, True).img.resize((16, 16), Image.LANCZOS); strip.paste(e, (0, 16 * f))
    lp = tex("item", "ui", "logo.png"); save(strip, lp); anim_mcmeta(lp, 4, False)
    write_model("ui/logo", ["coconutmc:item/ui/logo"])

    # world FX models (shown by Display entities)
    for n, t in {"coconut": fx_coconut(), "crown": fx_crown(), "surfboard": fx_board()}.items():
        save(t.img, tex("item", "fx", n + ".png")); write_model("fx/" + n, ["coconutmc:item/fx/" + n])

    # GUI font: backgrounds, rarity glyphs, negative-space helper
    save(wheel_bg(), tex("font", "wheel.png")); save(menu_bg(), tex("font", "menu.png")); save(rarity_font(), tex("font", "rarity.png"))
    jwrite({"providers": [
        {"type": "bitmap", "file": "coconutmc:font/wheel.png", "ascent": 13, "height": 256, "chars": ["\ue000"]},
        {"type": "bitmap", "file": "coconutmc:font/menu.png", "ascent": 13, "height": 256, "chars": ["\ue001"]},
        {"type": "bitmap", "file": "coconutmc:font/rarity.png", "ascent": 7, "height": 8, "chars": ["\ue010\ue011\ue012\ue013"]},
        {"type": "space", "advances": {"\ue0f0": -8}}]}, NS, "font", "gui.json")

    # custom particle sprites – replaces the end_rod particle look (delete this folder to keep vanilla)
    for i in range(8): save(spark(i), tex("particle", f"spark_{i}.png"))
    jwrite({"textures": [f"coconutmc:spark_{i}" for i in range(8)]}, MC, "particles", "end_rod.json")
    print("Pack written to", os.path.abspath(ROOT))

if __name__ == "__main__":
    main()

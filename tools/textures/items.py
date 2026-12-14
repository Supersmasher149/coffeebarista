"""Cherries, the drying rack bed, the roasting pan and the roast colour ramp.

Shapes are placed by hand (cherry centres, bean centres and angles, the
positions of cherries on the rack), and lit from the top left like vanilla
items: each pixel's shade comes from its place on the round or oval it
belongs to, edge pixels take the outline colour.

Each state carries a mark of its own besides its colour, so it reads in
greyscale too (check with `sheet.py --grey`):
  rack      drying: plump cherries, fresh ones with a glint; ready: shrunk to
            small raisins with more mat between; mouldy: fuzzy cross-shaped tufts.
  pan       drying: plain beans; browning: pale chaff flakes between them;
            first crack: every bean split open along its cut; developing:
            plain and darker; second crack: oil glints on every other bean;
            smoking: glints on all and scorched black beans.
  roasted   light: pale silverskin left in the cut; medium: a dark cut; dark:
            bright oil glints; defective: scorched and pale patches.
  ground    light: pale chaff flecks; medium: plain; dark: oil glints;
            defective: scorched and pale grains.
"""
import math

CLEAR = None


def blank():
    return [[CLEAR] * 16 for _ in range(16)]


def put(img, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16 and c is not None:
        img[y][x] = c


def rgba(img):
    return [[(0, 0, 0, 0) if c is None else c if len(c) == 4 else (*c, 255) for c in row] for row in img]


def h(x, y, salt):
    """A fixed pseudo-random number from a pixel's position: the same art every run."""
    v = ((x + 1) * 73856093) ^ ((y + 1) * 19349663) ^ (salt * 83492791)
    v = (v * 2654435761) & 0xFFFFFFFF
    return (v >> 16) % 100


LIGHT = (-0.55, -0.7, 0.45)  # from the top left, a little in front


def _lit(nx, ny):
    nz = math.sqrt(max(0.0, 1 - nx * nx - ny * ny))
    return nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]


def _shade(level, palette):
    """palette: outline, shadow, mid, light, highlight."""
    if level > 0.88:
        return palette[4]
    if level > 0.6:
        return palette[3]
    if level > 0.0:
        return palette[2]
    return palette[1]


def sphere(img, cx, cy, r, palette, outline=True):
    """A round fruit centred on (cx, cy), radius r in pixels."""
    pts = []
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - cx) / r, (y + 0.5 - cy) / r
            if dx * dx + dy * dy <= 1.0:
                pts.append((x, y, dx, dy))
    inside = {(x, y) for x, y, _, _ in pts}
    for x, y, dx, dy in pts:
        edge = any((x + a, y + b) not in inside for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge and outline:
            put(img, x, y, palette[0])
        else:
            put(img, x, y, _shade(_lit(dx, dy), palette))
    return inside


def bean(img, cx, cy, angle, palette, crease, a=2.9, b=4.1, mottle=None):
    """A coffee bean seen from its flat side: an oval with the centre cut.

    angle in degrees turns the long axis from vertical. mottle(x, y) may
    return a colour to put over a pixel (roast defects, oil)."""
    t = math.radians(angle)
    ct, st = math.cos(t), math.sin(t)
    pts = {}
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - cx, y + 0.5 - cy
            u = px * ct + py * st  # across the bean
            v = -px * st + py * ct  # along it
            if (u / a) ** 2 + (v / b) ** 2 <= 1.0:
                pts[(x, y)] = (u / a, v / b, px / a, py / b)
    for (x, y), (u, v, nx, ny) in pts.items():
        edge = any((x + p, y + q) not in pts for p, q in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            c = palette[0] if nx + ny > -0.5 else palette[1]
        else:
            c = _shade(_lit(nx * 0.9, ny * 0.9), palette)
            # the centre cut: a gentle S along the long axis
            if abs(u - 0.2 * math.sin(v * 2.6)) < 0.24 and abs(v) < 0.75:
                c = crease
        if mottle:
            c = mottle(x, y) or c
        put(img, x, y, c)


# --- Cherries --------------------------------------------------------------------

STALK = (96, 70, 42)
STALK_DARK = (66, 46, 28)
LEAF = [(98, 158, 66), (54, 112, 44), (34, 80, 36), (22, 52, 28)]  # the plant's own greens
ROBUSTA_LEAF = [(130, 176, 74), (80, 136, 50), (52, 98, 36), (32, 64, 26)]
RED = [(112, 16, 28), (160, 24, 36), (200, 36, 44), (234, 84, 72), (254, 178, 160)]
CRIMSON = [(96, 12, 30), (140, 20, 44), (178, 30, 54), (214, 66, 80), (246, 160, 160)]
DRIED = [(40, 22, 18), (66, 36, 26), (92, 52, 34), (118, 72, 46), (150, 104, 70)]


def _sprig(img, leaf, pixels):
    """A short branch with a pair of leaves, placed by hand."""
    for x, y, c in pixels:
        put(img, x, y, {"s": STALK, "k": STALK_DARK, "H": leaf[0], "L": leaf[1], "D": leaf[2], "S": leaf[3]}[c])


def arabica_cherries():
    img = blank()
    _sprig(img, LEAF, [
        (12, 1, "H"), (13, 1, "L"), (11, 2, "H"), (12, 2, "L"), (13, 2, "D"), (14, 2, "L"), (12, 3, "D"),
        (14, 3, "S"), (8, 2, "L"), (9, 2, "H"), (8, 3, "D"), (9, 3, "L"), (10, 3, "L"), (9, 4, "S"),
        (11, 3, "s"), (11, 4, "s"), (10, 4, "k"), (10, 5, "s"), (9, 5, "k"), (7, 5, "s"), (8, 5, "s"),
        (6, 6, "s"), (11, 5, "s"), (12, 6, "s"),
    ])
    sphere(img, 4.8, 9.2, 3.3, RED)
    sphere(img, 11.6, 9.0, 3.2, RED)
    sphere(img, 8.2, 12.6, 3.4, RED)
    return img


def robusta_cherries():
    img = blank()
    _sprig(img, ROBUSTA_LEAF, [
        (11, 0, "H"), (12, 0, "H"), (13, 0, "L"), (10, 1, "H"), (11, 1, "L"), (12, 1, "L"), (13, 1, "D"),
        (14, 1, "L"), (11, 2, "D"), (12, 2, "D"), (14, 2, "S"), (6, 1, "H"), (7, 1, "L"), (5, 2, "L"),
        (6, 2, "L"), (7, 2, "D"), (8, 2, "L"), (6, 3, "S"), (7, 3, "D"),
        (9, 2, "s"), (9, 3, "s"), (10, 3, "k"), (8, 4, "s"), (9, 4, "k"), (10, 4, "s"),
    ])
    # tighter, more cherries: Robusta clusters are dense
    for cx, cy, r in [(4.5, 7.0, 2.5), (9.0, 6.6, 2.5), (13.2, 8.0, 2.5), (3.4, 11.6, 2.5),
                      (7.0, 10.6, 2.6), (11.4, 11.6, 2.6), (7.8, 14.0, 2.3)]:
        sphere(img, cx, cy, r, CRIMSON)
    return img


def _wrinkle(img, inside, salt):
    for x, y in inside:
        r = h(x, y, salt)
        if r < 16:
            put(img, x, y, DRIED[1])
        elif r < 24:
            put(img, x, y, DRIED[3])


def dried_cherries():
    img = blank()
    for cx, cy, r, salt in [(5.0, 6.0, 3.1, 1), (11.0, 6.5, 3.0, 2), (8.0, 11.0, 3.3, 3)]:
        inside = sphere(img, cx, cy, r, DRIED)
        _wrinkle(img, {p for p in inside if p != (int(cx - 1), int(cy - 1))}, salt)
        # the dried stalk scar on top
        put(img, int(cx), int(cy - r + 0.6), DRIED[0])
    return img


# --- Guide book ----------------------------------------------------------------------

# A leather field guide, seen from the front: spine on the left, page edges along the right and bottom, brass
# corners and a coffee bean on the cover. O outline, s spine, L/M/D leather, P/p pages, B/b brass, C/c the bean.
GUIDE_BOOK = [
    "................",
    "...OOOOOOOOOO...",
    "..OsLLLLLLLBBO..",
    "..OsLMMMMMMMbOP.",
    "..OsMMMCCCMMMOP.",
    "..OsMMCCCcCMMOp.",
    "..OsMMCCcCCMMOP.",
    "..OsMMCcCCCMMOp.",
    "..OsMMMCCCMMMOP.",
    "..OsMMMMMMMMMOp.",
    "..OsMDDDDDDDbOP.",
    "..OsDDDDDDDBBOp.",
    "..OOOOOOOOOOOOP.",
    "...OPpPpPpPpPPP.",
    "....OOOOOOOOOO..",
    "................",
]
GUIDE_COLOURS = {
    "O": (40, 24, 14), "s": (72, 44, 24), "L": (158, 104, 58), "M": (126, 78, 42), "D": (98, 60, 32),
    "P": (238, 229, 213), "p": (185, 171, 146), "B": (227, 197, 138), "b": (147, 113, 67),
    "C": (238, 229, 213), "c": (72, 44, 24),
}


def guide_book():
    return [[GUIDE_COLOURS.get(ch) for ch in row] for row in GUIDE_BOOK]


# --- Drying rack bed -----------------------------------------------------------------

MESH = [(122, 94, 58), (156, 124, 80), (186, 154, 104), (204, 176, 124)]
RACK_CHERRIES = [  # (x, y) top left of each 2x2 cherry, placed by hand across the bed
    (1, 1), (4, 2), (7, 1), (10, 2), (13, 1), (2, 4), (5, 5), (8, 4), (11, 5), (14, 4),
    (1, 7), (4, 8), (7, 7), (10, 8), (13, 7), (2, 10), (6, 11), (9, 10), (12, 11),
    (1, 13), (4, 14), (8, 13), (11, 14), (14, 13),
]
FRESH = [(236, 84, 72), (200, 36, 44), (134, 20, 32)]
TURNING = [(176, 70, 52), (138, 40, 36), (92, 26, 26)]
HALF_DRY = [(138, 84, 56), (104, 56, 38), (70, 36, 26)]
DRY = [(108, 70, 50), (72, 42, 30), (46, 26, 20)]
MOULD = [(210, 220, 196), (152, 172, 136), (104, 128, 98)]
FRESH_GLINT = (255, 206, 194)


def _mesh():
    """Slats of split cane running across, tied over two cross bars."""
    img = blank()
    for y in range(16):
        for x in range(16):
            if y % 3 == 2:
                c = MESH[0]  # the gap between slats
            else:
                c = MESH[3] if y % 3 == 0 else MESH[2]
                if h(x, y, 9) < 12:
                    c = MESH[1]
            if x in (4, 11) and y % 3 != 2:
                c = MESH[1]  # cross bars under the slats
            img[y][x] = c
    for x in range(16):  # the edge strip the bed's sides show
        img[0][x] = MESH[1] if x % 4 else MESH[0]
    return img


def _cherry_2x2(img, x, y, pal):
    put(img, x, y, pal[0])
    put(img, x + 1, y, pal[1])
    put(img, x, y + 1, pal[1])
    put(img, x + 1, y + 1, pal[2])
    put(img, x + 1, y + 2, MESH[0])  # its shadow on the mat
    put(img, x + 2, y + 1, MESH[0])


def _raisin(img, x, y, pal):
    """A dried cherry: shrunk to a flat raisin, the mat showing round it."""
    put(img, x, y + 1, pal[1])
    put(img, x + 1, y + 1, pal[2])
    put(img, x + 1, y + 2, MESH[0])


def rack(state):
    img = _mesh()
    if state == "empty":
        return img
    for i, (x, y) in enumerate(RACK_CHERRIES):
        r = h(x, y, 4)
        if state == "drying":
            pal = FRESH if r < 45 else TURNING if r < 80 else HALF_DRY
            _cherry_2x2(img, x, y, pal)
            if pal is FRESH:
                put(img, x, y, FRESH_GLINT)  # plump and glossy
        else:
            _raisin(img, x, y, DRY if state == "mouldy" or r < 75 else HALF_DRY)
    if state == "mouldy":
        # fuzzy tufts of mould on the cherries, each a pale cross, and spores on the mat
        for i, (x, y) in enumerate(RACK_CHERRIES):
            if i % 3 == 1:
                continue
            cx, cy = x + 1, y + 1
            put(img, cx, cy, MOULD[0])
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                put(img, cx + dx, cy + dy, MOULD[1] if (i + dx + dy) % 2 else MOULD[0])
        for y in range(1, 16):
            for x in range(16):
                if h(x, y, 11) < 5:
                    put(img, x, y, MOULD[2])
    return img


# --- Roasting pan ---------------------------------------------------------------------


def pan():
    """Seasoned cast iron, worn a little lighter at the edges."""
    img = blank()
    base = [(40, 40, 44), (54, 54, 58), (66, 66, 70), (84, 84, 88)]
    for y in range(16):
        for x in range(16):
            r = h(x, y, 21)
            c = base[1] if r < 30 else base[2] if r < 85 else base[0] if r < 93 else base[3]
            if x in (0, 15) or y in (0, 15):
                c = base[3] if r < 40 else base[2]
            img[y][x] = c
    return img


# --- Roast ramp ---------------------------------------------------------------------
# outline, shadow, mid, light, highlight; crease
RAMP = {
    "drying": ([(96, 104, 56), (138, 146, 82), (168, 172, 104), (192, 192, 128), (220, 216, 164)], (116, 122, 66)),
    "browning": ([(116, 86, 48), (160, 122, 72), (190, 152, 96), (210, 176, 118), (230, 204, 150)], (132, 98, 58)),
    "cinnamon": ([(96, 50, 26), (140, 78, 40), (170, 102, 54), (194, 126, 72), (218, 158, 102)], (106, 56, 30)),
    "chestnut": ([(56, 28, 16), (90, 48, 26), (118, 66, 36), (142, 84, 48), (172, 114, 72)], (62, 32, 18)),
    "dark": ([(28, 16, 10), (48, 28, 18), (66, 40, 26), (84, 54, 36), (116, 82, 58)], (30, 18, 12)),
    "oily": ([(10, 8, 6), (20, 14, 10), (32, 22, 16), (44, 32, 24), (120, 104, 90)], (12, 8, 6)),
}
SCORCH = [(14, 10, 8), (30, 20, 14)]
PALE = [(196, 160, 104), (168, 128, 78)]
CHAFF = (236, 218, 176)  # silverskin: flakes off while browning, stays in a light roast's cut
OIL_GLINT = (214, 200, 184)  # light caught on oil a dark roast sweats out

PHASE_RAMP = {"drying": "drying", "browning": "browning", "first_crack": "cinnamon",
              "developing": "chestnut", "second_crack": "dark", "smoking": "oily"}
ITEM_RAMP = {"light": "cinnamon", "medium": "chestnut", "dark": "dark", "defective": "chestnut"}


def _defects(salt):
    """Uneven, scorched roast: burnt patches and pale underdone spots."""
    def mottle(x, y):
        r = h(x, y, salt)
        if r < 22:
            return SCORCH[0] if r < 12 else SCORCH[1]
        if r > 86:
            return PALE[0] if r > 93 else PALE[1]
        return None
    return mottle


def _oil(salt):
    def mottle(x, y):
        return OIL_GLINT if h(x, y, salt) < 9 else None
    return mottle


def roasted_item(level):
    pal = RAMP[ITEM_RAMP[level]][0]
    crease = CHAFF if level == "light" else pal[0]
    img = blank()
    mottle = _defects(31) if level == "defective" else _oil(32) if level == "dark" else None
    bean(img, 5.4, 5.8, 28, pal, crease, a=3.3, b=4.9, mottle=mottle)
    mottle2 = _defects(33) if level == "defective" else _oil(34) if level == "dark" else None
    bean(img, 10.6, 10.4, 28, pal, crease, a=3.3, b=4.9, mottle=mottle2)
    return img


PILE = [
    "......0000......",
    ".....034320.....",
    "....03443210....",
    "...0344332110...",
    "..034433222110..",
    "..034333222110..",
    ".03433332221110.",
    "0344333322221110",
    "0000000000000000",
]


def ground_item(level):
    pal = RAMP[ITEM_RAMP[level]][0]
    img = blank()
    for row, line in enumerate(PILE):
        y = 7 + row
        for x, ch in enumerate(line):
            if ch == ".":
                continue
            n = int(ch)
            r = h(x, y, 41)
            if 1 <= n <= 3 and r < 22:  # grains catch the light unevenly
                n += 1 if r < 11 else -1
            c = pal[n]
            if n > 0:
                r = h(x, y, 42)
                if level == "defective":
                    c = SCORCH[0] if r < 20 else PALE[1] if r > 84 else c
                elif level == "light" and r < 12:
                    c = CHAFF  # flecks of silverskin
                elif level == "dark" and r < 9:
                    c = OIL_GLINT
            put(img, x, y, c)
    return img


# Small beans for the pan, seen from above: 4 = highlight .. 0 = outline, c = cut.
BEAN_ACROSS = [".43.", "3cc2", ".21."]
BEAN_DOWN = [".4.", "3c2", "3c1", ".1."]
BED_BEANS = [  # (x, y, which) placed by hand to pack a 16x16 tile
    (0, 0, BEAN_ACROSS), (4, 0, BEAN_DOWN), (7, 1, BEAN_ACROSS), (11, 0, BEAN_DOWN), (13, 2, BEAN_ACROSS),
    (1, 3, BEAN_DOWN), (4, 4, BEAN_ACROSS), (8, 4, BEAN_DOWN), (10, 4, BEAN_ACROSS), (14, 5, BEAN_DOWN),
    (0, 7, BEAN_ACROSS), (4, 7, BEAN_DOWN), (6, 8, BEAN_ACROSS), (10, 7, BEAN_DOWN), (12, 8, BEAN_ACROSS),
    (1, 10, BEAN_DOWN), (3, 11, BEAN_ACROSS), (7, 11, BEAN_DOWN), (9, 11, BEAN_ACROSS), (13, 11, BEAN_DOWN),
    (0, 13, BEAN_ACROSS), (4, 14, BEAN_ACROSS), (8, 14, BEAN_DOWN), (10, 14, BEAN_ACROSS), (14, 14, BEAN_DOWN),
]


def pan_beans(phase):
    pal, crease = RAMP[PHASE_RAMP[phase]]
    gap = tuple(int(v * 0.6) for v in pal[0])  # the shadow between beans
    img = [[gap] * 16 for _ in range(16)]
    for i, (bx, by, sprite) in enumerate(BED_BEANS):
        for dy, line in enumerate(sprite):
            for dx, ch in enumerate(line):
                if ch == ".":
                    continue
                c = crease if ch == "c" else pal[int(ch)]
                x, y = (bx + dx) % 16, (by + dy) % 16  # wraps, so the tile repeats cleanly
                if phase in ("second_crack", "smoking") and ch == "4" and (phase == "smoking" or i % 2):
                    c = OIL_GLINT  # oil on the surface
                if phase == "first_crack" and ch == "c":
                    c = pal[4]  # every bean split open along its cut
                if phase == "smoking" and ch in "23" and i % 3 == 1:
                    c = SCORCH[0]  # scorching
                img[y][x] = c
    if phase == "browning":
        # silverskin flaking off into the gaps between the beans
        for y in range(16):
            for x in range(16):
                if img[y][x] == gap and h(x, y, 51) < 75:
                    img[y][x] = CHAFF
    return img


def all_textures():
    out = {
        "item/arabica_cherries": arabica_cherries(),
        "item/robusta_cherries": robusta_cherries(),
        "item/dried_cherries": dried_cherries(),
        "item/guide_book": guide_book(),
        "block/roasting_pan": pan(),
    }
    for state in ("empty", "drying", "ready", "mouldy"):
        out[f"block/drying_rack_{state}"] = rack(state)
    for level in ("light", "medium", "dark", "defective"):
        out[f"item/roasted_coffee_{level}"] = roasted_item(level)
        out[f"item/ground_coffee_{level}"] = ground_item(level)
    for phase in PHASE_RAMP:
        out[f"block/roasting_pan_beans_{phase}"] = pan_beans(phase)
    import brewer
    out.update(brewer.all_textures())
    import guide
    out.update(guide.all_textures())
    return {k: rgba(v) for k, v in out.items()}

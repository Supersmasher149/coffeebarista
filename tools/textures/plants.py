"""Coffee shrub sprites, drawn pixel by pixel in the maps below.

Map characters:
  .  clear              t  stem            b  branch
  H  leaf gloss         L  leaf light      D  leaf dark       S  leaf shadow
  x  a node on a branch: drawn as branch until flowers or cherries sit there
  k m q  soil (dark, mid, light)   d  a dead leaf
A shrub has tiers of spreading, drooping branches with leaves in opposite
pairs. Flowers and cherries cluster at the nodes, on the branch itself.

Arabica: slender, small narrow dark glossy leaves, small clusters.
Robusta: broad, paler, wavier leaves and dense clusters.

Every state differs in shape or pattern as well as colour, so the art reads in
greyscale too (check with `sheet.py --grey`):
  wilting   the leaves yellow and droop: the further out a branch, the lower it
            hangs, so the crown slumps into an umbrella; a few tips dry brown.
            A wilting seed's sprout has flopped onto the soil.
  diseased  the leaves lose their gloss and carry coffee leaf rust: bright
            orange spots each with a dark dead rim, and holes where leaves fell.
            A diseased seed's sprout is a single dead stub.
  green     small, tight clusters.
  ripe      full clusters, each with a bright glint.
  overripe  heavy clusters hanging a pixel lower, every other one fallen to
            the ground at the foot of the shrub.
"""

SEED = [
    "......LH........",
    ".....kqqk.......",
    "...kmmmmmmk.....",
]
SEED_BY_CONDITION = {
    "healthy": SEED,
    "wilting": [
        "................",
        ".....kqqLH......",
        "...kmmmmmmk.....",
    ],
    "diseased": [
        "......d.........",
        ".....kqqk.......",
        "...kmmmmmmk.....",
    ],
}

ARABICA = {
    "seedling": [
        ".....HL..LH.....",
        "....SDLttLDS....",
        ".....S..t..S....",
        "........t.......",
        "........t.......",
        "......kmtmk.....",
    ],
    "juvenile": [
        ".......HL.......",
        ".....HLDtLH.....",
        "...HL.SDtDS.LH..",
        "..LDSDSxtxSDSDL.",
        "...S.SD.tL.DS.S.",
        ".HL.HL.HtL.LH.LH",
        "LDSDxSDStDSDxDSD",
        ".S.SD.SDtDS.DS.S",
        "........t.......",
        ".......tt.......",
    ],
    "mature": [
        "......HLH.......",
        "....HLLDLLH.....",
        "..HL.SDtDS.LH...",
        ".LDSDxSDtDbxSDL.",
        "..S.SD.DtD.DS.S.",
        "HL.HL.HLtL.LH.LH",
        "LDxSDbSDtDSbDxSD",
        "S.SD.SDxtL.DS.DS",
        ".HL.HL.HtL.LH.L.",
        "LDSxbDSDtDSDbxSD",
        "S.SD.SDLtDS.DS.S",
        ".HL.HL..tL.LH.LH",
        "LDSDSxbDtbxDSDSD",
        "S.S.S.D.tD.S.S.S",
        ".......tt.......",
        "......tttt......",
    ],
}

ROBUSTA = {
    "seedling": [
        "....HHL..LHH....",
        "...HLLDLtDLLH...",
        "....DDS.t.SDD...",
        "........t.......",
        "........t.......",
        "......kmtmk.....",
    ],
    "juvenile": [
        "......HHL.......",
        "....HHLLtLHH....",
        "..HLLDSDtDSDLLH.",
        ".LLDSx.DtD.xSDLL",
        "..SS.HHLtLHH.SS.",
        ".HHLLDSDtDSDLLHH",
        "LLDSxDSDtDSDxSDL",
        "DSS..SDDtDDS..SD",
        "........t.......",
        ".......tt.......",
        "......tttt......",
    ],
    "mature": [
        ".....HHLL.......",
        "...HHLLLtLLHH...",
        "..HLLDDStSDDLLH.",
        ".LLDSxDStSDDxSLL",
        ".DS.SDD.tLDDS.SD",
        "HHLL.HHLtLHH.HLL",
        "LLDxSDDbtbDDSDLL",
        "DS..SDD.txDS..SD",
        ".HHLL.HHtLL.HHL.",
        "LLDSDDxStDDxSDLL",
        "DS.SSDD.tDDSS.SD",
        "HHLL..HHtL..HHLL",
        "LDxSDDbbtbbDSDxD",
        "S..SS.D.tD.SS..S",
        ".......tt.......",
        "......tttt......",
    ],
}

# Where a cluster sits relative to its node, (dx, dy, shade 0 lit / 1 mid / 2 shadow).
CLUSTER = {
    "arabica": [(0, 0, 0), (1, 0, 1), (0, 1, 2)],
    "robusta": [(0, 0, 0), (1, 0, 1), (0, 1, 1), (1, 1, 2), (-1, 1, 2)],
}
GREEN_CLUSTER = {  # unripe cherries are small and tight
    "arabica": [(0, 0, 0), (0, 1, 1)],
    "robusta": [(0, 0, 0), (0, 1, 1), (1, 0, 1)],
}
BLOSSOM = {
    "arabica": [(0, 0, 0), (0, -1, 1)],
    "robusta": [(0, 0, 0), (1, 0, 1), (0, -1, 0), (-1, 0, 1)],
}
FALLEN = [(3, 15), (4, 15), (11, 15), (12, 14), (12, 15)]  # overripe cherries dropped at the shrub's foot

STEM = (86, 60, 38)
BRANCH = (104, 76, 46)
SOIL = {"k": (74, 52, 34), "m": (104, 74, 48), "q": (138, 104, 64)}

LEAVES = {  # gloss, light, dark, shadow
    "arabica": {"H": (98, 158, 66), "L": (54, 112, 44), "D": (34, 80, 36), "S": (22, 52, 28)},
    "robusta": {"H": (130, 176, 74), "L": (80, 136, 50), "D": (52, 98, 36), "S": (32, 64, 26)},
}
WILTED = {"H": (176, 164, 78), "L": (146, 134, 56), "D": (108, 100, 40), "S": (76, 70, 30)}
DRY_TIP = (132, 96, 52)
RUST = (236, 158, 48)  # a rust spot, brighter than any healthy leaf
RUST_RIM = (58, 38, 22)  # the dead tissue around it, darker than any healthy leaf
DEAD = (110, 78, 44)

FRUIT = {
    "flowering": [(252, 252, 244), (220, 222, 208), (190, 192, 176)],
    "green": [(204, 232, 122), (162, 204, 82), (104, 150, 46)],  # paler than any leaf
    "ripe": [(236, 86, 72), (198, 34, 42), (132, 20, 32)],
    "overripe": [(112, 54, 56), (78, 28, 38), (50, 18, 26)],
}
GLINT = (255, 214, 200)  # the shine on a ripe cherry


def _h(x, y, salt):
    """A fixed pseudo-random number from a pixel's position: the same art every run."""
    v = ((x + 1) * 73856093) ^ ((y + 1) * 19349663) ^ (salt * 83492791)
    v = (v * 2654435761) & 0xFFFFFFFF
    return (v >> 16) % 100


def _grid(species, stage, condition="healthy"):
    if stage == "seed":
        rows = SEED_BY_CONDITION[condition]
    else:
        maps = ARABICA if species == "arabica" else ROBUSTA
        rows = maps[stage if stage in ("seedling", "juvenile") else "mature"]
    assert all(len(r) == 16 for r in rows), (species, stage)
    return ["." * 16] * (16 - len(rows)) + rows


def _droop(x):
    """How many pixels a wilting branch hangs at column x: the further out, the lower."""
    d = abs(x - 7.5)
    return 2 if d > 5 else 1 if d > 2 else 0


def plant(species, stage, condition):
    grid = _grid(species, stage, condition)
    leaves = LEAVES[species]
    salt = 1 if species == "arabica" else 2
    img = [[None] * 16 for _ in range(16)]
    wilting, diseased = condition == "wilting", condition == "diseased"

    def drop(x, ch):
        # leaves and branches sag when wilting; the stem and soil hold
        return _droop(x) if wilting and stage != "seed" and (ch in leaves or ch in "bx") else 0

    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "t":
                c = STEM
            elif ch in "bx":
                c = BRANCH
            elif ch in SOIL:
                c = SOIL[ch]
            elif ch == "d":
                c = DEAD
            elif ch in leaves:
                c = leaves[ch]
                if wilting:
                    c = DRY_TIP if _h(x, y, salt) < 12 else WILTED["L" if ch == "H" else ch]
                elif diseased:
                    r = _h(x, y, salt + 5)
                    if r < 24:
                        continue  # rust strips the shrub: a hole where a leaf fell
                    # sick leaves are flat and dull, no gloss and little shading
                    c = DEAD if r < 32 else leaves[{"H": "L", "S": "D"}.get(ch, ch)]
            else:
                raise ValueError(f"unknown map character {ch!r}")
            py = y + drop(x, ch)
            if py < 16:
                img[py][x] = c

    if diseased:
        # rust spots: a bright pustule with a dark dead rim beside and below it
        for y, row in enumerate(grid):
            for x, ch in enumerate(row):
                if ch in leaves and img[y][x] is not None and _h(x, y, salt + 7) < 16:
                    img[y][x] = RUST
                    for rx, ry in ((x + 1, y), (x, y + 1)):
                        if rx < 16 and ry < 16 and img[ry][rx] is not None and grid[ry][rx] in leaves:
                            img[ry][rx] = RUST_RIM

    if stage in FRUIT:
        pattern = {"flowering": BLOSSOM, "green": GREEN_CLUSTER}.get(stage, CLUSTER)[species]
        colours = FRUIT[stage]
        nodes = [(x, y) for y, row in enumerate(grid) for x, ch in enumerate(row) if ch == "x"]
        for i, (x, y) in enumerate(nodes):
            y += drop(x, "x")
            if stage == "overripe":
                if i % 2:
                    continue  # this one has fallen
                y += 1  # heavy cherries hang lower
            side = -1 if x < 8 else 1  # clusters lean outwards
            for dx, dy, shade in pattern:
                px, py = x + dx * side, y + dy
                if 0 <= px < 16 and 0 <= py < 16:
                    img[py][px] = GLINT if stage == "ripe" and (dx, dy) == (0, 0) else colours[shade]
        if stage == "overripe":
            for n, (x, y) in enumerate(FALLEN):
                img[y][x] = colours[1 + n % 2]

    return [[(0, 0, 0, 0) if c is None else (*c, 255) for c in row] for row in img]


SPECIES = ["arabica", "robusta"]
STAGES = ["seed", "seedling", "juvenile", "mature", "flowering", "green", "ripe", "overripe"]
CONDITIONS = ["healthy", "wilting", "diseased"]


def all_textures():
    out = {}
    for s in SPECIES:
        for st in STAGES:
            for c in CONDITIONS:
                out[f"block/{s}_plant_{st}_{c}"] = plant(s, st, c)
    return out

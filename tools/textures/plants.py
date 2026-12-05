"""Coffee shrub sprites, drawn pixel by pixel in the maps below.

Map characters:
  .  clear              t  stem            b  branch
  H  leaf gloss         L  leaf light      D  leaf dark       S  leaf shadow
  x  a node on a branch: drawn as branch until flowers or cherries sit there
  k m q  soil (dark, mid, light)
A shrub has tiers of spreading, drooping branches with leaves in opposite
pairs. Flowers and cherries cluster at the nodes, on the branch itself.

Arabica: slender, small narrow dark glossy leaves, small clusters.
Robusta: broad, paler, wavier leaves and dense clusters.

Conditions repaint the same shape: wilting yellows the leaves, dries some tips
and drops a few leaves lower; diseased keeps the green but carries orange
coffee leaf rust and dead brown leaves.
"""

SEED = [
    "......LH........",
    ".....kqqk.......",
    "...kmmmmmmk.....",
]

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
BLOSSOM = {
    "arabica": [(0, 0, 0), (0, -1, 1)],
    "robusta": [(0, 0, 0), (1, 0, 1), (0, -1, 0), (-1, 0, 1)],
}

STEM = (86, 60, 38)
BRANCH = (104, 76, 46)
SOIL = {"k": (74, 52, 34), "m": (104, 74, 48), "q": (138, 104, 64)}

LEAVES = {  # gloss, light, dark, shadow
    "arabica": {"H": (98, 158, 66), "L": (54, 112, 44), "D": (34, 80, 36), "S": (22, 52, 28)},
    "robusta": {"H": (130, 176, 74), "L": (80, 136, 50), "D": (52, 98, 36), "S": (32, 64, 26)},
}
WILTED = {"H": (176, 164, 78), "L": (146, 134, 56), "D": (108, 100, 40), "S": (76, 70, 30)}
DRY_TIP = (132, 96, 52)
RUST = [(228, 146, 40), (186, 100, 30)]
DEAD = (110, 78, 44)

FRUIT = {
    "flowering": [(252, 252, 244), (220, 222, 208), (190, 192, 176)],
    "green": [(150, 194, 72), (104, 150, 46), (68, 110, 34)],
    "ripe": [(236, 86, 72), (198, 34, 42), (132, 20, 32)],
    "overripe": [(112, 54, 56), (78, 28, 38), (50, 18, 26)],
}


def _h(x, y, salt):
    """A fixed pseudo-random number from a pixel's position: the same art every run."""
    v = ((x + 1) * 73856093) ^ ((y + 1) * 19349663) ^ (salt * 83492791)
    v = (v * 2654435761) & 0xFFFFFFFF
    return (v >> 16) % 100


def _grid(species, stage):
    if stage == "seed":
        rows = SEED
    else:
        maps = ARABICA if species == "arabica" else ROBUSTA
        rows = maps[stage if stage in ("seedling", "juvenile") else "mature"]
    assert all(len(r) == 16 for r in rows), (species, stage)
    return ["." * 16] * (16 - len(rows)) + rows


def plant(species, stage, condition):
    grid = _grid(species, stage)
    leaves = LEAVES[species]
    salt = 1 if species == "arabica" else 2
    img = [[None] * 16 for _ in range(16)]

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
            elif ch in leaves:
                c = leaves[ch]
                r = _h(x, y, salt)
                if condition == "wilting":
                    c = WILTED["L" if ch == "H" else ch]
                    if r < 9:
                        c = DRY_TIP
                    elif r < 18 and ch in "HL" and y + 1 < 16 and grid[y + 1][x] == ".":
                        # a limp leaf hangs a pixel lower
                        img[y + 1][x] = WILTED["D"]
                        continue
                elif condition == "diseased":
                    r = _h(x, y, salt + 5)
                    c = RUST[0] if r < 8 else RUST[1] if r < 14 else DEAD if r < 26 else c
            else:
                raise ValueError(f"unknown map character {ch!r}")
            img[y][x] = c

    if stage in FRUIT:
        pattern = BLOSSOM[species] if stage == "flowering" else CLUSTER[species]
        colours = FRUIT[stage]
        for y, row in enumerate(grid):
            for x, ch in enumerate(row):
                if ch != "x":
                    continue
                side = -1 if x < 8 else 1  # clusters lean outwards
                for dx, dy, shade in pattern:
                    px, py = x + dx * side, y + dy
                    if 0 <= px < 16 and 0 <= py < 16:
                        img[py][px] = colours[shade]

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

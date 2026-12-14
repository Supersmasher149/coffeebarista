"""The guide book screen's own drawings: textures/gui/guide/*.png, 16x16.

Items, blocks, shrubs and effects on its pages are drawn by the game from their own models; these are only the things
with no model: the arrow between steps, the weather over a drying rack, and coarse and fine grounds.
"""
COLOURS = {
    # arrow and outlines: the deep brass of design/crimson-foundry.md
    "O": (83, 59, 35), "b": (147, 113, 67), "B": (207, 172, 112), "Y": (243, 221, 176),
    # weather
    "y": (235, 176, 52), "o": (196, 126, 30), "c": (158, 166, 170), "C": (196, 204, 208), "d": (112, 118, 122),
    "r": (74, 120, 190),
    # grounds
    "1": (58, 32, 18), "2": (100, 58, 32), "3": (142, 88, 52),
}

ARROW = [
    "................",
    "................",
    "................",
    "................",
    "........O.......",
    "........OO......",
    "..OOOOOOObO.....",
    "..ObbbbbbbbO....",
    "..ObbbbbbbbbO...",
    "..ObbbbbbbbO....",
    "..OOOOOOObO.....",
    "........OO......",
    "........O.......",
    "................",
    "................",
    "................",
]

SUN = [
    ".......o........",
    "..o....o....o...",
    "...o...o...o....",
    "....o.....o.....",
    ".......ooo......",
    ".....ooyyyoo....",
    "....oyyYYyyyo...",
    "oooooyYYyyyyoooo",
    "....oyYyyyyyo...",
    "....oyyyyyyyo...",
    ".....ooyyyoo....",
    ".......ooo......",
    "....o.....o.....",
    "...o...o...o....",
    "..o....o....o...",
    ".......o........",
]

RAIN = [
    "................",
    "......ddd.......",
    ".....dCCCd......",
    "...ddCCCCcddd...",
    "..dCCCCCccCCCd..",
    ".dCCCccccccccCd.",
    ".dccccccccccccd.",
    ".dccccccccccccd.",
    "..dddddddddddd..",
    "................",
    "...r....r....r..",
    "..r....r....r...",
    "................",
    ".....r....r.....",
    "....r....r......",
    "................",
]

# Coarse: a few big grains. Fine: many small ones, heaped.
GRIND_COARSE = [
    "................",
    "................",
    "................",
    "................",
    "......111.......",
    ".....13321......",
    ".....13221......",
    "......111.......",
    "..111......111..",
    ".13321....13321.",
    ".13221.11113221.",
    "..11113321.1111.",
    ".....13221......",
    "......111.......",
    "................",
    "................",
]

GRIND_FINE = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".......32.......",
    "......3231......",
    ".....232123.....",
    "....31232312....",
    "...2323123231...",
    "..312312312323..",
    ".23231232123212.",
    "1212121212121211",
    "................",
    "................",
]

DRAWINGS = {"arrow": ARROW, "sun": SUN, "rain": RAIN, "grind_coarse": GRIND_COARSE, "grind_fine": GRIND_FINE}


def all_textures():
    return {f"gui/guide/{name}": [[COLOURS.get(ch) for ch in row] for row in art] for name, art in DRAWINGS.items()}

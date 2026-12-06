"""The carafe brewer: glass, wooden collar, leather tie, paper filter and dry grounds.

The carafe's glass is drawn once as a front view and laid on the model's side faces by
position, like a map, so its outline lands on the model's stepped edges at one texel to a
pixel. PROFILE is the half-width in pixels of each row of the glass from the base up, and the
model script in tools/models reads the same list.
"""
from items import blank, put, h

# Half-width of the carafe at each row from the base (y 0) to the rim (y 14): a flared foot, a narrow waist the
# collar sits on, and the cone the filter rests in
PROFILE = [5, 5, 4, 4, 3, 3, 2, 2, 2, 3, 3, 4, 4, 5, 5]

EDGE = (190, 222, 234)
SHINE = (246, 252, 255)
TINT = (150, 196, 214)
RIM = (214, 238, 246)


FILL = (206, 234, 244, 58)  # the glass itself, mostly clear


def glass():
    """The one translucent texture: a faint fill inside the outline, so the carafe reads as glass and not a frame."""
    img = blank()
    for y, half in enumerate(PROFILE):
        for x in range(8 - half, 8 + half):
            put(img, x, 15 - y, FILL)
    for y, half in enumerate(PROFILE):
        row = 15 - y
        left, right = 8 - half, 7 + half
        put(img, left, row, EDGE)
        put(img, right, row, TINT)
        if y in (0, len(PROFILE) - 1):  # the foot and the rim, seen edge on
            for x in range(left, right + 1):
                put(img, x, row, RIM if y else EDGE)
        elif half >= 3 and y % 2 == 0:
            put(img, left + 1, row, SHINE)
        elif half >= 3 and y % 2 == 1 and y in (3, 11, 12):
            put(img, right - 1, row, TINT)
    # A glint down the left of the bulb and of the cone
    for y in (3, 4, 11, 12):
        put(img, 8 - PROFILE[y] + 1, 15 - y, SHINE)
    return img


# The cone is frosted and drawn in three wide steps, so it reads as one calm shape around the paper
CONE_STEPS = [(9, 11, 3), (11, 13, 4), (13, 15, 5)]  # (from y, to y, half-width)
FROST = (222, 240, 246, 150)
FROST_EDGE = (200, 228, 238, 235)


def frost():
    img = blank()
    for lo, hi, half in CONE_STEPS:
        for y in range(lo, hi):
            for x in range(8 - half, 8 + half):
                put(img, x, 15 - y, FROST if h(x, y, 5) > 12 else (236, 248, 252, 170))
            put(img, 8 - half, 15 - y, FROST_EDGE)
            put(img, 7 + half, 15 - y, FROST_EDGE)
    for x in range(3, 13):  # the rim
        put(img, x, 1, FROST_EDGE)
    return img


WOOD = [(150, 112, 68), (176, 138, 88), (196, 160, 106), (118, 84, 50)]


def wood():
    img = blank()
    for y in range(16):
        for x in range(16):
            n = h(x // 3 + y * 5, y, 11)
            c = WOOD[1] if n < 45 else WOOD[2] if n < 75 else WOOD[0] if n < 92 else WOOD[3]
            if y % 4 == 3:
                c = WOOD[3] if (x + y) % 3 else WOOD[0]
            put(img, x, y, c)
    return img


LEATHER = [(70, 40, 24), (88, 52, 30), (54, 30, 18), (176, 140, 96)]


def leather():
    img = blank()
    for y in range(16):
        for x in range(16):
            n = h(x, y, 23)
            put(img, x, y, LEATHER[1] if n < 50 else LEATHER[0] if n < 85 else LEATHER[2])
    for x in range(0, 16, 3):  # stitches
        put(img, x, 7, LEATHER[3])
        put(img, x + 1, 7, LEATHER[3])
    return img


PAPER = [(248, 246, 238), (236, 232, 220), (214, 208, 192), (255, 255, 252)]


def paper():
    img = blank()
    for y in range(16):
        for x in range(16):
            n = h(x, y, 31)
            c = PAPER[3] if n < 18 else PAPER[0] if n < 70 else PAPER[1]
            if (x + y) % 8 == 0 or (x - y) % 8 == 0:  # the folds
                c = PAPER[2] if (x + y) % 2 else PAPER[1]
            put(img, x, y, c)
    return img


GROUNDS = [(78, 52, 30), (104, 72, 42), (126, 90, 54), (58, 38, 22), (150, 112, 70)]


def dry_grounds():
    img = blank()
    for y in range(16):
        for x in range(16):
            n = h(x, y, 41)
            put(img, x, y, GROUNDS[4] if n < 8 else GROUNDS[2] if n < 30 else GROUNDS[1] if n < 70 else GROUNDS[0] if n < 90 else GROUNDS[3])
    return img


def all_textures():
    return {
        "block/carafe_glass": glass(),
        "block/carafe_frost": frost(),
        "block/carafe_wood": wood(),
        "block/carafe_leather": leather(),
        "block/brew_filter": paper(),
        "block/dry_coffee_grounds": dry_grounds(),
    }

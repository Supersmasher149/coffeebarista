"""Contact sheet: scale 16x16 textures up (nearest neighbour) onto a grid.

    python3 tools/textures/sheet.py [--grey] OUT.png SCALE COLUMNS file.png [file.png ...]
A file named "-" leaves an empty cell. Pairs of before/after can be laid out
by passing COLUMNS=2 and alternating the files. --grey draws every texture by
luminance only, to check that states which differ in colour also differ in
shape or pattern (a state must never be told only by its hue).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import png  # noqa: E402

BG_A, BG_B = (198, 198, 198, 255), (171, 171, 171, 255)  # checker for transparency
GAP = 4


def grey(r, g, b):
    y = round(0.2126 * r + 0.7152 * g + 0.0722 * b)
    return y, y, y


def sheet(out, scale, cols, files, greyscale=False):
    cell = 16 * scale
    rows_n = (len(files) + cols - 1) // cols
    w = cols * cell + (cols + 1) * GAP
    h = rows_n * cell + (rows_n + 1) * GAP
    img = [[(40, 40, 40, 255)] * w for _ in range(h)]
    for n, f in enumerate(files):
        if f == "-":
            continue
        src = png.read(f)
        ox = GAP + (n % cols) * (cell + GAP)
        oy = GAP + (n // cols) * (cell + GAP)
        sh, sw = len(src), len(src[0])
        for y in range(cell):
            for x in range(cell):
                sy, sx = y * sh // cell, x * sw // cell
                r, g, b, a = src[sy][sx]
                if greyscale:
                    r, g, b = grey(r, g, b)
                bg = BG_A if ((x // max(1, scale)) + (y // max(1, scale))) % 2 == 0 else BG_B
                t = a / 255
                img[oy + y][ox + x] = (round(r * t + bg[0] * (1 - t)), round(g * t + bg[1] * (1 - t)),
                                       round(b * t + bg[2] * (1 - t)), 255)
    png.write(out, img)


if __name__ == "__main__":
    args = sys.argv[1:]
    greyscale = args[:1] == ["--grey"]
    if greyscale:
        args = args[1:]
    sheet(args[0], int(args[1]), int(args[2]), args[3:], greyscale)

"""Write the hero textures into the mod's assets.

    python3 tools/textures/generate.py [OUT_DIR]

OUT_DIR defaults to src/main/resources/assets/coffeebarista/textures. Every
texture is 16x16 RGBA with only fully opaque or fully clear pixels, so blocks
render as cutout, except the carafe's glass (TRANSLUCENT). Standard library only.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import png  # noqa: E402
import plants  # noqa: E402

DEFAULT_OUT = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "coffeebarista", "textures")


# Drawn with partial transparency; the game puts a block with such a texture in its translucent layer
TRANSLUCENT = {"block/carafe_glass", "block/carafe_frost"}


def textures():
    out = {}
    out.update(plants.all_textures())
    try:
        import items  # noqa: E402
        out.update(items.all_textures())
    except ImportError:
        pass
    return out


def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_OUT
    for name, img in sorted(textures().items()):
        assert len(img) == 16 and all(len(r) == 16 for r in img), name
        assert name in TRANSLUCENT or all(p[3] in (0, 255) for r in img for p in r), name
        path = os.path.join(out_dir, name + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        png.write(path, img)
        print(name)


if __name__ == "__main__":
    main()

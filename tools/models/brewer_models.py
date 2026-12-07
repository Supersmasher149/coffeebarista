"""Writes the carafe brewer's block models.

    python3 tools/models/brewer_models.py [MODELS_DIR]

MODELS_DIR defaults to src/main/resources/assets/coffeebarista/models/block. The carafe is a stack of
one-pixel rows of glass whose widths come from brewer.PROFILE in tools/textures (the glass texture is
laid on them by position), a wooden collar tied with leather at the waist, and in the top cone a
folded paper filter with one flap standing up over the spout. Everything stays inside one block.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "textures"))
from brewer import PROFILE, CONE_STEPS  # noqa: E402

DEFAULT_OUT = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "coffeebarista", "models", "block")
SIDES = ("north", "south", "east", "west")
ALL = SIDES + ("up", "down")
NS = "coffeebarista:block/"


def box(x0, y0, z0, x1, y1, z1, tex, faces=ALL, rotation=None, uv=None):
    element = {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {f: {"texture": "#" + tex} for f in faces}}
    for face, region in (uv or {}).items():
        element["faces"][face]["uv"] = region
    if rotation:
        element["rotation"] = rotation
    return element


def centred(half, y0, y1, tex, faces=ALL, depth=None):
    d = half if depth is None else depth
    return box(8 - half, y0, 8 - d, 8 + half, y1, 8 + d, tex, faces)


def model(textures, elements, particle):
    return {"textures": dict(textures, particle=particle), "elements": elements}


def carafe():
    elements = [centred(half, y, y + 1, "glass", SIDES) for y, half in enumerate(PROFILE[:CONE_STEPS[0][0]])]
    # The cone: three wide frosted steps, with no rows of outline to look through
    elements += [centred(half, lo, hi, "frost", SIDES) for lo, hi, half in CONE_STEPS]
    # The wooden collar at the waist in two halves with a leather tie between them, and the tie's loose end
    elements.append(centred(2.5, 6, 7, "wood"))
    elements.append(centred(2.75, 7, 8, "leather"))
    elements.append(centred(2.5, 8, 9, "wood"))
    elements.append(box(7.25, 5.5, 10.75, 8.75, 7.75, 11.0, "leather", ("north", "south", "east", "west", "up")))
    # The pouring spout: a small beak of rim glass on the north side of the cone
    elements.append(box(6.5, 14, 2.5, 9.5, 15, 3, "glass", ("north", "east", "west", "up"), uv={"north": [6.5, 1, 9.5, 2], "up": [6.5, 1, 9.5, 1.5]}))
    # 1.21.1 takes the render layer from the model: the glass is translucent
    return {"parent": "minecraft:block/block", "render_type": "minecraft:translucent", **model({"glass": NS + "carafe_glass", "frost": NS + "carafe_frost", "wood": NS + "carafe_wood", "leather": NS + "carafe_leather"},
                                                         elements, NS + "carafe_wood")}


def filter_paper():
    elements = [centred(1.5, 9.4, 9.8, "paper")]  # where the folds meet, in the point of the cone
    # Three steps that fill the cone, a hair inside the frosted glass
    for lo, hi, half in CONE_STEPS:
        lo = max(lo, 9.8)
        hi = min(hi, 14.9)
        half -= 0.25
        elements.append(box(8 - half, lo, 8 - half, 8 + half, hi, 8 - half + 0.5, "paper"))
        elements.append(box(8 - half, lo, 8 + half - 0.5, 8 + half, hi, 8 + half, "paper"))
        elements.append(box(8 - half, lo, 8 - half + 0.5, 8 - half + 0.5, hi, 8 + half - 0.5, "paper"))
        elements.append(box(8 + half - 0.5, lo, 8 - half + 0.5, 8 + half, hi, 8 + half - 0.5, "paper"))
    # The flap on the spout side, standing up a little and leaning out over the spout
    elements.append(box(6, 14.2, 3.4, 10, 15.9, 3.9, "paper", rotation={"origin": [8, 14.2, 3.6], "axis": "x", "angle": -22.5}))
    return model({"paper": NS + "brew_filter"}, elements, NS + "brew_filter")


def dry_grounds():
    elements = [
        box(6.1, 10.4, 6.1, 9.9, 10.9, 9.9, "grounds", ("up",)),
        box(5.1, 11, 5.1, 10.9, 12.2, 10.9, "grounds", ("up",)),
        box(6.5, 12.2, 6.5, 9.5, 12.8, 9.5, "grounds", ("up", "north", "south", "east", "west")),
    ]
    return model({"grounds": NS + "dry_coffee_grounds"}, elements, NS + "dry_coffee_grounds")


def wet_grounds():
    elements = [
        box(6.1, 10.4, 6.1, 9.9, 10.9, 9.9, "grounds", ("up",)),
        box(5.1, 11, 5.1, 10.9, 11.7, 10.9, "grounds", ("up",)),
    ]
    return model({"grounds": NS + "wet_coffee_grounds"}, elements, NS + "wet_coffee_grounds")


# Coffee in the bulb, stepped inside the glass; level is how high it stands
def coffee(top, strand):
    elements = []
    for y in range(0, 6):
        if y >= top:
            break
        half = PROFILE[y] - 0.5
        lo = 0.4 if y == 0 else y
        hi = min(y + 1, top)
        faces = SIDES + (("up",) if hi == top else ())
        elements.append(centred(half, lo, hi, "coffee", faces))
    if strand:
        elements.append(centred(0.25, top, 6, "coffee", SIDES))
    return model({"coffee": NS + "brewed_coffee"}, elements, NS + "brewed_coffee")


def item_model():
    """The inventory icon: the carafe with a filter in it."""
    base, paper = carafe(), filter_paper()
    textures = dict(base["textures"], **paper["textures"])
    return {"parent": "minecraft:block/block", "render_type": "minecraft:translucent", "textures": textures, "elements": base["elements"] + paper["elements"]}


def write(out_dir, name, data):
    with open(os.path.join(out_dir, name + ".json"), "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def all_models():
    models = {
        "pour_over_brewer": carafe(),
        "pour_over_brewer_filter": filter_paper(),
        "pour_over_brewer_grounds": dry_grounds(),
        "pour_over_brewer_wet_grounds": wet_grounds(),
        "pour_over_brewer_item": item_model(),
        "pour_over_brewer_coffee_ready": coffee(5, False),
    }
    for level, top in enumerate((1, 2, 3)):
        models[f"pour_over_brewer_coffee_brewing_{level}"] = coffee(top, True)
    return models


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_OUT
    os.makedirs(out, exist_ok=True)
    for n, m in all_models().items():
        write(out, n, m)
        print(n)

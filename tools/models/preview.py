"""Renders block models to a PNG so they can be looked at without the game (standard library only).

    python3 tools/models/preview.py OUT.png MODELS_DIR TEXTURES_DIR SCALE YAW PITCH model [model ...]

Each model is drawn from the given yaw and pitch (degrees) side by side, sharing one depth buffer per
cell. A model name may be several joined with "+" to layer them, as the blockstate does. Faces are drawn
double sided and cut out where the texture is clear, shaded like the game's block faces. Translucent
pixels are not simulated, which matches how these textures are drawn (clear or opaque only).
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "textures"))
import png  # noqa: E402

SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
# For each face: its corners as (x or z choice...) built from the box, plus how u and v run
def face_quad(f, t):
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {
        "north": ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)]),
        "south": ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)]),
        "west": ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)]),
        "east": ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)]),
        "up": ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)]),
        "down": ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]),
    }


def default_uv(face, f, t):
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {
        "down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1),
        "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0),
        "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0),
    }[face]


def rotate_point(p, rot):
    o, axis, angle = rot["origin"], rot["axis"], math.radians(rot["angle"])
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(angle), math.sin(angle)
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def load(models_dir, name):
    with open(os.path.join(models_dir, name + ".json")) as f:
        return json.load(f)


def resolve(tex, textures):
    while tex.startswith("#"):
        tex = textures[tex[1:]]
    return tex


def quads(model, tex_dir, cache):
    out = []
    textures = model.get("textures", {})
    for e in model["elements"]:
        f, t = e["from"], e["to"]
        for face, data in e["faces"].items():
            path = resolve(data["texture"], textures).split(":")[-1]
            if path not in cache:
                cache[path] = png.read(os.path.join(tex_dir, path + ".png"))
            corners = face_quad(f, t)[face]
            if "rotation" in e:
                corners = [rotate_point(c, e["rotation"]) for c in corners]
            u0, v0, u1, v1 = data.get("uv", default_uv(face, f, t))
            if "uv" in data:
                uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            else:
                uvs = None
            out.append((face, corners, (u0, v0, u1, v1), cache[path], f, t))
    return out


def project(p, yaw, pitch):
    x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
    a = math.radians(yaw)
    x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
    b = math.radians(pitch)
    y, z = y * math.cos(b) + z * math.sin(b), -y * math.sin(b) + z * math.cos(b)
    return x, y, z


def render_cell(img, ox, oy, size, scale, parts, yaw, pitch):
    zbuf = {}
    cache = {}
    allquads = [q for model, tex_dir in parts for q in quads(model, tex_dir, cache)]
    # Opaque pixels first with a depth test, then translucent quads far to near over them
    for translucent in (False, True):
        ordered = allquads
        if translucent:
            ordered = sorted(allquads, key=lambda q: sum(project(c, yaw, pitch)[2] for c in q[1]))
        for face, corners, uv, tex, f, t in ordered:
            # a quad is two triangles over its corners 0,1,2,3 with u running 0->1 and v 0->3
            P = [project(c, yaw, pitch) for c in corners]
            u0, v0, u1, v1 = uv
            texcoords = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            if "down" == face or True:
                pass
            for tri in ((0, 1, 2), (0, 2, 3)):
                pts = [(ox + size / 2 + P[i][0] * scale, oy + size / 2 - P[i][1] * scale, P[i][2]) for i in tri]
                tcs = [texcoords[i] for i in tri]
                minx, maxx = int(min(p[0] for p in pts)), int(max(p[0] for p in pts)) + 1
                miny, maxy = int(min(p[1] for p in pts)), int(max(p[1] for p in pts)) + 1
                (ax, ay, az), (bx, by, bz), (cx, cy, cz) = pts
                den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
                if abs(den) < 1e-9:
                    continue
                for y in range(max(miny, oy), min(maxy, oy + size)):
                    for x in range(max(minx, ox), min(maxx, ox + size)):
                        px, py = x + 0.5, y + 0.5
                        w0 = ((by - cy) * (px - cx) + (cx - bx) * (py - cy)) / den
                        w1 = ((cy - ay) * (px - cx) + (ax - cx) * (py - cy)) / den
                        w2 = 1 - w0 - w1
                        if w0 < -1e-6 or w1 < -1e-6 or w2 < -1e-6:
                            continue
                        z = w0 * az + w1 * bz + w2 * cz
                        u = w0 * tcs[0][0] + w1 * tcs[1][0] + w2 * tcs[2][0]
                        v = w0 * tcs[0][1] + w1 * tcs[1][1] + w2 * tcs[2][1]
                        tx, ty = min(15, max(0, int(u))), min(15, max(0, int(v)))
                        r, g, b, a = tex[ty][tx]
                        if a == 0 or (a == 255) == translucent:
                            continue
                        if (x, y) in zbuf and zbuf[(x, y)] >= z - 1e-6:
                            continue
                        s = SHADE[face]
                        if a == 255:
                            zbuf[(x, y)] = z
                            img[y][x] = (int(r * s), int(g * s), int(b * s), 255)
                        else:
                            k = a / 255
                            old = img[y][x]
                            img[y][x] = tuple(int(old[i] * (1 - k) + c * s * k) for i, c in enumerate((r, g, b))) + (255,)


def main():
    out, models_dir, tex_dir, scale, yaw, pitch = sys.argv[1:7]
    names = sys.argv[7:]
    scale = float(scale)
    size = int(16 * scale * 1.5)
    cols = len(names)
    w, h = cols * size, size
    img = [[(70, 74, 82, 255)] * w for _ in range(h)]
    for n, name in enumerate(names):
        parts = [(load(models_dir, m), tex_dir) for m in name.split("+")]
        render_cell(img, n * size, 0, size, scale, parts, float(yaw), float(pitch))
    png.write(out, img)


if __name__ == "__main__":
    main()

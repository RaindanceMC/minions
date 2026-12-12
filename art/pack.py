"""Writes the minion looks into the module's pack: one item model per bone, joint at the model's centre (8, 8, 8).

    python3 art/pack.py      (from the repository root)

Bones and pivots must match model/MinionBody.java; MinionPackTest checks the files are all there.
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from design import *  # noqa: palette, Tex, solid, JOBS

NS = "rainsminions"
ROOT = os.path.join(os.path.dirname(__file__), "..", "minions-module", "src", "main", "resources",
                    "de", "raindancer", "modules", "minions", "pack")
# pivot of each bone in design space (x, y, z with the figure's centre at x=z=8, feet at y=0)
PIVOTS = {"leg_r": (6.5, 3, 8), "leg_l": (9.5, 3, 8), "body": (8, 3, 8), "arm_r": (4, 8, 8), "arm_l": (12, 8, 8),
          "head": (8, 8, 8), "star": (8, 20.25, 8), "badge": (8, 6, 10)}
RARITIES = {"common": 0xBFBAB0, "uncommon": 0x5CDC82, "rare": 0x6EAFFF, "epic": 0xBE82FF,
            "legendary": 0xFFBE46, "mythic": 0x7FF6FF}

def bone_of(name):
    if name.startswith(("head", "hat", "beanie", "pom", "bandana", "knot")): return "head"
    if name.startswith(("right_arm", "right_hand", "hoe", "axe", "shears", "sickle")): return "arm_r"
    if name.startswith(("left_arm", "left_hand")): return "arm_l"
    if name.startswith(("right_leg", "right_foot")): return "leg_r"
    if name.startswith(("left_leg", "left_foot")): return "leg_l"
    if name.startswith("star"): return "star"
    return "body"

def shifted(el, pivot):
    dx, dy, dz = 8 - pivot[0], 8 - pivot[1], 8 - pivot[2]
    e = json.loads(json.dumps(el))
    e["from"] = [e["from"][0] + dx, e["from"][1] + dy, e["from"][2] + dz]
    e["to"] = [e["to"][0] + dx, e["to"][1] + dy, e["to"][2] + dz]
    if "rotation" in e:
        o = e["rotation"]["origin"]; e["rotation"]["origin"] = [o[0] + dx, o[1] + dy, o[2] + dz]
    for v in e["from"] + e["to"]:
        assert -16 <= v <= 32, (el["name"], v)
    return e

files = ["pack.mcmeta"]
def write(rel, data, binary=False):
    path = os.path.join(ROOT, rel); os.makedirs(os.path.dirname(path), exist_ok=True)
    if binary: data.save(path)
    else: open(path, "w").write(json.dumps(data, indent=1))
    files.append(rel)

def item(name, model, tint=None):
    m = {"type": "minecraft:model", "model": f"{NS}:item/{model}"}
    if tint is not None: m["tints"] = [{"type": "minecraft:constant", "value": tint - (1 << 24) if tint & 0x800000 else tint}]
    write(f"assets/{NS}/items/{name}.json", {"model": m})

for job in JOBS:
    t = Tex(); els = []
    face = t.paint(0, 0, FACE, FACE_PAL)
    els.append(solid("head", [4, 8, 4], [12, 16, 12], SKIN, t, {"south": face}))
    shirt, pants, boot, hat = JOBS[job]["colors"]
    front = t.paint(8, 0, JOBS[job]["front"], JOBS[job]["pal"])
    els.append(solid("body", [5, 3, 6], [11, 8, 10], shirt, t, {"south": front}))
    for side, x in (("right", 3), ("left", 11)):
        els.append(solid(f"{side}_arm", [x, 4, 7], [x + 2, 8, 9], shirt, t))
        els.append(solid(f"{side}_hand", [x, 3, 7], [x + 2, 4, 9], SKIN_D, t))
    for side, x in (("right", 5.5), ("left", 8.5)):
        els.append(solid(f"{side}_leg", [x, 1, 7], [x + 2, 3, 9], pants, t))
        els.append(solid(f"{side}_foot", [x, 0, 7], [x + 2, 1, 9.5], boot, t))
    els += JOBS[job]["hat"](t) + JOBS[job]["tool"](t)
    write(f"assets/{NS}/textures/item/{job}.png", t.img, binary=True)
    for bone in ("head", "body", "arm_r", "arm_l", "leg_r", "leg_l"):
        mine = [shifted(e, PIVOTS[bone]) for e in els if bone_of(e["name"]) == bone]
        write(f"assets/{NS}/models/item/{job}_{bone}.json",
              {"texture_size": [64, 64], "textures": {"0": f"{NS}:item/{job}", "particle": f"{NS}:item/{job}"},
               "elements": mine})
        item(f"{job}_{bone}", f"{job}_{bone}")

# shared: the status star (three looks) and the tier badge (one model, tinted per rarity)
t = Tex()
stars = {"working": (GOLD, "#ffe08a"), "hungry": (SKY, "#c4ecff"), "full": (ORANGE, "#ffc08a")}
for state, (a, b) in stars.items():
    star = [solid("star_a", [7.25, 19.5, 7.75], [8.75, 21, 8.25], a, t) | {"rotation": {"angle": 45, "axis": "z", "origin": [8, 20.25, 8]}},
            solid("star_b", [7.25, 19.5, 7.75], [8.75, 21, 8.25], b, t) | {"rotation": {"angle": 45, "axis": "y", "origin": [8, 20.25, 8]}}]
    write(f"assets/{NS}/models/item/star_{state}.json",
          {"texture_size": [64, 64], "textures": {"0": f"{NS}:item/shared", "particle": f"{NS}:item/shared"},
           "elements": [shifted(e, PIVOTS["star"]) for e in star]})
    item(f"star_{state}", f"star_{state}")
badge = solid("badge", [7, 5, 10], [9, 7, 10.5], "#ffffff", t, None)
for face in badge["faces"].values(): face["tintindex"] = 0
write(f"assets/{NS}/textures/item/shared.png", t.img, binary=True)
write(f"assets/{NS}/models/item/badge.json",
      {"texture_size": [64, 64], "textures": {"0": f"{NS}:item/shared", "particle": f"{NS}:item/shared"},
       "elements": [shifted(badge, PIVOTS["badge"])]})
for rarity, colour in RARITIES.items():
    item(f"badge_{rarity}", "badge", colour)
# an empty hand: the bone a carried item is shown on, with nothing in it
write(f"assets/{NS}/models/item/empty.json", {"textures": {"particle": "minecraft:item/stick"}, "elements": []})  # the client warns without a particle
item("empty", "empty")
# the minion as an item: a flat icon of its head and hat, one per job
from PIL import Image
for job in JOBS:
    hat = JOBS[job]["colors"][3]
    icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(FACE):
        for x, c in enumerate(row):
            for dy in range(2):
                for dx in range(2):
                    icon.putpixel((x * 2 + dx, y * 2 + dy), hexc(FACE_PAL[c]))
    for x in range(16):
        for y in range(4):
            icon.putpixel((x, y), hexc(hat))
    write(f"assets/{NS}/textures/item/{job}_icon.png", icon, binary=True)
    write(f"assets/{NS}/models/item/{job}_icon.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{job}_icon"}})
    item(f"{job}_icon", f"{job}_icon")

open(os.path.join(ROOT, "pack.mcmeta"), "w").write(json.dumps(
    {"pack": {"description": "Minions: the figures, their tools and the status star", "min_format": 88, "max_format": 97}}, indent=1))
open(os.path.join(ROOT, "files.txt"), "w").write("\n".join(sorted(set(files))) + "\n")
print(len(set(files)), "files")

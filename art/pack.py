"""Writes the minion looks into the module's pack: one item model per bone, joint at the model's centre (8, 8, 8).

    python3 art/pack.py      (from the repository root)

Bones and pivots must match model/MinionBody.java; MinionPackTest checks the files are all there.

It also writes the Bedrock pack (bedrock/ beside pack/) and the Geyser mapping: each look becomes a wearable whose
attachable carries the bone's geometry. Core stands one small armor stand per bone in for Bedrock players, its neck on
the bone's joint, so every geometry is built about the head pivot of a small stand.
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from design import *  # noqa: palette, Tex, solid, JOBS

NS = "rainsminions"
ROOT = os.path.join(os.path.dirname(__file__), "..", "minions-module", "src", "main", "resources",
                    "de", "raindancer", "modules", "minions", "pack")
# pivot of each bone in design space (x, y, z with the figure's centre at x=z=8, feet at y=0)
SCALE, STAR_SCALE = 0.6, 2.5  # MinionBody.SCALE and its star's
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

# ---- Bedrock
BROOT = os.path.join(ROOT, "..", "bedrock")
NECK = 24        # a small armor stand's head pivot, in its geometry's units: 1/32 block at half size
SIDES = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}

def cube(el, pivot, k):
    """One Java element (design space, front +z) as a Bedrock cube on a stand's head.

    Blockbench's space is Java's; a Bedrock entity faces north there, the art faces south, so the art turns half round
    about y. Then Blockbench's own export: origin x = -(from x + size x), pivot x and rotations about x and y negated,
    faces keep their names, up and down faces flip their uv both ways (which undoes the half turn's flip of them).
    """
    fx, fy, fz = el["from"]; tx, ty, tz = el["to"]; px, py, pz = pivot
    size = [round((tx - fx) * k, 4), round((ty - fy) * k, 4), round((tz - fz) * k, 4)]
    bb_from = [-(tx - px) * k, (fy - py) * k + NECK, -(tz - pz) * k]
    c = {"origin": [round(-(bb_from[0] + size[0]), 4), round(bb_from[1], 4), round(bb_from[2], 4)], "size": size, "uv": {}}
    for face, f in el["faces"].items():
        u1, v1, u2, v2 = [x * 4 for x in f["uv"]]
        c["uv"][SIDES[face]] = {"uv": [round(u1, 3), round(v1, 3)], "uv_size": [round(u2 - u1, 3), round(v2 - v1, 3)]}
    if "rotation" in el:
        r = el["rotation"]; ox, oy, oz = r["origin"]
        bb_origin = [-(ox - px) * k, (oy - py) * k + NECK, -(oz - pz) * k]
        angle = {"x": -r["angle"], "y": r["angle"], "z": -r["angle"]}[r["axis"]]  # the half turn
        rot = [angle if r["axis"] == "x" else 0, angle if r["axis"] == "y" else 0, angle if r["axis"] == "z" else 0]
        c["pivot"] = [round(-bb_origin[0], 4), round(bb_origin[1], 4), round(bb_origin[2], 4)]
        c["rotation"] = [-rot[0], -rot[1], rot[2]]  # export
    return c

bfiles = []
def bwrite(rel, data, binary=False):
    path = os.path.join(BROOT, rel); os.makedirs(os.path.dirname(path), exist_ok=True)
    if binary: data.save(path)
    else: open(path, "w").write(json.dumps(data, indent=1))
    bfiles.append(rel)

def bedrock_pack():
    from PIL import Image
    textures = {}
    for look, els, pivot, bone_scale, tex in BEDROCK:
        k = SCALE * bone_scale * 2  # design pixels to 1/32 block
        bwrite(f"models/entity/{NS}/{look}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{NS}.{look}", "texture_width": 64, "texture_height": 64,
                            "visible_bounds_width": 2, "visible_bounds_height": 2.5, "visible_bounds_offset": [0, 0.75, 0]},
            "bones": [{"name": "head", "pivot": [0, NECK, 0], "cubes": [cube(e, pivot, k) for e in els]}]}]})
        bwrite(f"attachables/{NS}/{look}.json", {"format_version": "1.10.0", "minecraft:attachable": {"description": {
            "identifier": f"{NS}:{look}",
            "materials": {"default": "armor", "enchanted": "armor_enchanted"},
            "textures": {"default": f"textures/{NS}/{tex}", "enchanted": "textures/misc/enchanted_item_glint"},
            "geometry": {"default": f"geometry.{NS}.{look}"},
            "scripts": {"parent_setup": "variable.helmet_layer_visible = 0.0;"},
            "render_controllers": ["controller.render.armor"]}}})
        textures[tex] = True
    for job in JOBS:
        bwrite(f"textures/{NS}/{job}.png", Image.open(os.path.join(ROOT, f"assets/{NS}/textures/item/{job}.png")), binary=True)
        bwrite(f"textures/{NS}/icons/{job}.png", Image.open(os.path.join(ROOT, f"assets/{NS}/textures/item/{job}_icon.png")), binary=True)
    bwrite(f"textures/{NS}/shared.png", SHARED, binary=True)
    for rarity, colour in RARITIES.items():  # Bedrock has no tint for these: one texture per rarity
        r, g, b = colour >> 16, (colour >> 8) & 255, colour & 255
        cr, cg, cb, ca = SHARED.split()
        tinted = Image.merge("RGBA", (cr.point(lambda v: v * r // 255), cg.point(lambda v: v * g // 255),
                                      cb.point(lambda v: v * b // 255), ca))
        bwrite(f"textures/{NS}/badge_{rarity}.png", tinted, binary=True)
    bwrite("textures/item_texture.json", {"resource_pack_name": NS, "texture_name": "atlas.items", "texture_data":
        {f"{NS}:{job}_icon": {"textures": f"textures/{NS}/icons/{job}"} for job in JOBS}})
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    for job_i, job in enumerate(JOBS):
        icon.paste(Image.open(os.path.join(ROOT, f"assets/{NS}/textures/item/{job}_icon.png")).resize((32, 32), Image.NEAREST),
                   ((job_i % 2) * 32, (job_i // 2) * 32))
    bwrite("pack_icon.png", icon, binary=True)
    bwrite("manifest.json", {"format_version": 2, "header": {
        "name": "Rain's Minions", "description": "Minions for Bedrock players: their looks on armor stands",
        "uuid": "5f0b7a8e-3c41-4d2e-9a6f-1b8c2d7e4f30", "version": [1, 0, 0], "min_engine_version": [1, 21, 0]},
        "modules": [{"type": "resources", "uuid": "a2c94e17-6b5d-4f08-8e3a-9d1f0c6b2a57", "version": [1, 0, 0]}]})
    first_job = next(iter(JOBS))
    mapping = {"format_version": 2, "items": {"minecraft:paper": [{
        "type": "definition", "model": f"{NS}:{look}", "bedrock_identifier": f"{NS}:{look}",
        "display_name": "Minion",
        "bedrock_options": {"icon": f"{NS}:{(look.split('_')[0] if look.split('_')[0] in JOBS else first_job)}_icon"},
        "components": {"minecraft:equippable": {"slot": "head"}}} for look, *_ in BEDROCK]}}
    open(os.path.join(BROOT, "rainsminions.json"), "w").write(json.dumps(mapping, indent=1))
    open(os.path.join(BROOT, "looks.txt"), "w").write("\n".join(f"{NS}:{look}" for look, *_ in BEDROCK) + "\n")
    open(os.path.join(BROOT, "files.txt"), "w").write("\n".join(sorted(set(bfiles))) + "\n")

def write(rel, data, binary=False):
    path = os.path.join(ROOT, rel); os.makedirs(os.path.dirname(path), exist_ok=True)
    if binary: data.save(path)
    else: open(path, "w").write(json.dumps(data, indent=1))
    files.append(rel)

def item(name, model, tint=None):
    m = {"type": "minecraft:model", "model": f"{NS}:item/{model}"}
    if tint is not None: m["tints"] = [{"type": "minecraft:constant", "value": tint - (1 << 24) if tint & 0x800000 else tint}]
    write(f"assets/{NS}/items/{name}.json", {"model": m})

BEDROCK = []  # (look, design-space elements, pivot, bone scale, texture)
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
        BEDROCK.append((f"{job}_{bone}", [e for e in els if bone_of(e["name"]) == bone], PIVOTS[bone], 1, job))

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
    BEDROCK.append((f"star_{state}", star, PIVOTS["star"], STAR_SCALE, "shared"))
badge = solid("badge", [7, 5, 10], [9, 7, 10.5], "#ffffff", t, None)
for face in badge["faces"].values(): face["tintindex"] = 0
write(f"assets/{NS}/textures/item/shared.png", t.img, binary=True)
write(f"assets/{NS}/models/item/badge.json",
      {"texture_size": [64, 64], "textures": {"0": f"{NS}:item/shared", "particle": f"{NS}:item/shared"},
       "elements": [shifted(badge, PIVOTS["badge"])]})
for rarity, colour in RARITIES.items():
    item(f"badge_{rarity}", "badge", colour)
    BEDROCK.append((f"badge_{rarity}", [badge], PIVOTS["badge"], 1, f"badge_{rarity}"))
SHARED = t.img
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

bedrock_pack()
open(os.path.join(ROOT, "pack.mcmeta"), "w").write(json.dumps(
    {"pack": {"description": "Minions: the figures, their tools and the status star", "min_format": 88, "max_format": 97}}, indent=1))
open(os.path.join(ROOT, "files.txt"), "w").write("\n".join(sorted(set(files))) + "\n")
print(len(set(files)), "files")

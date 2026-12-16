"""Holiday boss skins for Tinselpeak: each skin is a spec of new bones and cubes added to a Cobblemon model. This kit
- doubles the texture's height (the original on top, so every UV keeps its pixels) and packs a box-UV island for each new cube in the new half,
  painted in a shaded palette (lighter top, darker underside, a little speckle), solid, striped or with a stud;
- writes a glow texture with only the cubes marked glow, for Cobblemon's emissive layer, so lights and stars shine at night;
- writes the Blockbench JavaScript that opens the base model and adds the bones and cubes;
- writes the resolver that swaps model and texture on the skin's aspect.
Usage: skinkit.py <skin>   (writes into out/<skin>/)"""
import json, math, random, sys
from pathlib import Path
from PIL import Image

BASE = Path(__file__).parent / "base/assets/cobblemon"
PALETTES = {
    "red":   [(232, 66, 58), (204, 44, 44), (166, 30, 36), (124, 20, 28)],
    "green": [(84, 170, 78), (58, 138, 62), (40, 104, 50), (28, 74, 40)],
    "gold":  [(255, 226, 110), (240, 190, 60), (206, 150, 36), (156, 106, 28)],
    "white": [(255, 255, 255), (238, 240, 244), (214, 218, 226), (186, 192, 204)],
    "blue":  [(130, 200, 255), (86, 160, 236), (56, 118, 206), (38, 82, 160)],
    "berry": [(240, 60, 70), (214, 36, 52), (172, 22, 40), (130, 14, 30)],
    "holly": [(70, 150, 66), (46, 120, 52), (32, 92, 44), (22, 64, 34)],
    "brown": [(150, 100, 62), (122, 78, 48), (96, 60, 38), (70, 44, 30)],
    "coal":  [(78, 72, 80), (58, 52, 62), (42, 38, 46), (28, 26, 32)],
}

def island(size):
    w, h, d = (max(1, math.ceil(v - 1e-6)) for v in size)
    return 2 * d + 2 * w, d + h, (w, h, d)

def pack(cubes, width, top):
    """Shelf-packs every cube's island into the texture's new lower half; returns uv offsets."""
    x, y, row = 0, top, 0
    out = []
    for c in cubes:
        iw, ih, _ = island([c["to"][i] - c["from"][i] for i in range(3)])
        if x + iw > width:
            x, y, row = 0, y + row + 1, 0
        out.append((x, y)); x += iw + 1; row = max(row, ih)
    if y + row > top * 2:
        raise SystemExit(f"islands overflow the new half: need {y + row - top} rows of {top}")
    return out

def paint(px, glowpx, c, u, v, rnd):
    size = [c["to"][i] - c["from"][i] for i in range(3)]
    _, _, (w, h, d) = island(size)
    pal = PALETTES[c["paint"]]
    alt = PALETTES[c.get("stripe", c["paint"])]
    def put(x, y, t, sx):
        p = alt if c.get("stripe") and (sx // c.get("band", 2)) % 2 else pal
        i = min(3, max(0, int(t * 3.99)))
        if rnd.random() < 0.12: i = min(3, i + 1)
        col = p[i] + (255,)
        px[x, y] = col
        if c.get("glow"): glowpx[x, y] = p[max(0, i - 1)] + (255,)
    faces = [(u + d, v, w, d, 0.0, 0.15), (u + d + w, v, w, d, 0.8, 1.0),            # top, bottom
             (u, v + d, d, h, 0.3, 0.75), (u + d, v + d, w, h, 0.2, 0.65),             # east, north
             (u + d + w, v + d, d, h, 0.35, 0.8), (u + 2 * d + w, v + d, w, h, 0.45, 0.9)]  # west, south
    for (fx, fy, fw, fh, t0, t1) in faces:
        for yy in range(fh):
            t = t0 + (t1 - t0) * (yy / max(1, fh - 1))
            for xx in range(fw):
                put(fx + xx, fy + yy, t, xx + yy if c.get("diagonal") else xx)

def write_geo(spec, height, path):
    """The model Blockbench would export: the base model plus the spec's bones. The spec is in Blockbench's frame, where X runs the other way
    to the Bedrock file, so X positions and the X and Y turns are negated here."""
    model = json.load(open(BASE / "bedrock/pokemon/models" / spec["folder"] / spec["model"]))
    geo = model["minecraft:geometry"][0]
    geo["description"].update(identifier=f"geometry.{spec['name']}", texture_height=height * 2)
    known = {b["name"] for b in geo["bones"]}
    for b in spec["bones"]:
        if b["parent"] not in known and b["parent"] != "root":
            raise SystemExit(f"{spec['name']}: no bone {b['parent']} to hang {b['name']} on")
        bone = {"name": b["name"], "parent": b["parent"], "pivot": [-b["pivot"][0], b["pivot"][1], b["pivot"][2]]}
        if any(b["rotation"]):
            bone["rotation"] = [-b["rotation"][0], -b["rotation"][1], b["rotation"][2]]
        if bone["parent"] == "root" and "root" not in known:
            del bone["parent"]
        bone["cubes"] = [{"origin": [round(-c["to"][0], 2), c["from"][1], c["from"][2]],
                          "size": [round(c["to"][i] - c["from"][i], 2) for i in range(3)], "uv": c["uv"],
                          **({"inflate": c["inflate"]} if "inflate" in c else {})} for c in b["cubes"]]
        geo["bones"].append(bone)
        known.add(b["name"])
    Path(path).write_text(json.dumps(model, indent=1) + "\n", encoding="utf-8")

def build(spec, out):
    out.mkdir(parents=True, exist_ok=True)
    tex = Image.open(BASE / "textures/pokemon" / spec["folder"] / spec["texture"]).convert("RGBA")
    W, H = tex.size
    big = Image.new("RGBA", (W, H * 2), (0, 0, 0, 0)); big.paste(tex, (0, 0))
    glow = Image.new("RGBA", (W, H * 2), (0, 0, 0, 0))
    cubes = [c for b in spec["bones"] for c in b["cubes"]]
    uvs = pack(cubes, W, H)
    rnd = random.Random(spec["aspect"])
    for c, (u, v) in zip(cubes, uvs):
        c["uv"] = [u, v]; paint(big.load(), glow.load(), c, u, v, rnd)
    base_geo = json.load(open(BASE / "bedrock/pokemon/models" / spec["folder"] / spec["model"]))["minecraft:geometry"][0]
    def regions(names):
        for bone in base_geo["bones"]:
            if bone["name"] in names:
                for cube in bone.get("cubes", []):
                    if isinstance(cube.get("uv"), list):
                        iw, ih, _ = island(cube["size"])
                        yield cube["uv"][0], cube["uv"][1], iw, ih
    bp, gp = big.load(), glow.load()
    for (u, v, iw, ih) in regions(spec.get("restripe", [])):          # candy-cane stripes, keeping the original's shading
        for y in range(v, v + ih):
            for x in range(u, u + iw):
                r, g, b_, a = bp[x, y]
                if a == 0: continue
                lum = (r + g + b_) / 765
                base_c = (230, 50, 52) if ((x + y) // 2) % 2 else (250, 250, 252)
                bp[x, y] = tuple(int(c * (0.55 + 0.5 * lum)) for c in base_c) + (a,)
    for (u, v, iw, ih) in regions(spec.get("sparkle", [])):           # frost glints on the wings, lit in the glow layer
        for y in range(v, v + ih):
            for x in range(u, u + iw):
                if bp[x, y][3] and rnd.random() < 0.035:
                    gp[x, y] = (210, 240, 255, 255)
                    if x + 1 < u + iw and bp[x + 1, y][3]: gp[x + 1, y] = (150, 210, 255, 255)
    name = spec["name"]
    big.save(out / f"{name}.png")
    lit = spec.get("emissive_base")                                   # a base that glows by itself: keep it under the new cubes' light
    if lit:
        under = Image.new("RGBA", (W, H * 2), (0, 0, 0, 0))
        under.paste(Image.open(BASE / "textures/pokemon" / spec["folder"] / lit).convert("RGBA"))
        under.alpha_composite(glow); glow = under
    has_glow = any(c.get("glow") for c in cubes) or bool(spec.get("sparkle")) or bool(lit)
    if has_glow: glow.save(out / f"{name}_glow.png")
    write_geo(spec, H, out / f"{name}.geo.json")
    geo = (BASE / "bedrock/pokemon/models" / spec["folder"] / spec["model"]).as_posix()
    bones_js = json.dumps([{k: b[k] for k in ("name", "parent", "pivot", "rotation")} | {"cubes": [{k: c[k] for k in ("name", "from", "to", "uv")} for c in b["cubes"]]} for b in spec["bones"]])
    (out / "build.js").write_text(f"""const fs = require('fs');
newProject(Formats.bedrock);
Codecs.bedrock.parse(JSON.parse(fs.readFileSync('{geo}', 'utf8')), '{geo}');
Project.texture_height = {H * 2};
new Texture({{name: '{name}.png'}}).fromPath('{(out / f"{name}.png").as_posix()}').add(false).reloadTexture();
Project.name = '{name}';
Project.geometry_name = '{name}';
const missing = [];
for (const b of {bones_js}) {{
  const parent = Group.all.find(g => g.name === b.parent) || b.parent === 'root' && 'root';
  if (!parent) {{ missing.push(b.parent); continue; }}
  const g = new Group({{name: b.name, origin: b.pivot, rotation: b.rotation}});
  if (parent === 'root') g.addTo(); else g.addTo(parent);
  g.init();
  for (const c of b.cubes) new Cube({{name: c.name, from: c.from, to: c.to, uv_offset: c.uv, box_uv: true}}).addTo(g).init();
}}
for (const [n, uv] of Object.entries({json.dumps(spec.get("uv_remap", {}))})) Cube.all.filter(c => c.name === n).forEach(c => {{ c.uv_offset = uv; }});
Canvas.updateAll();
return {{missing, groups: Group.all.length, cubes: Cube.all.length, w: Project.texture_width, h: Project.texture_height}};
""", encoding="utf-8")
    sp = spec["species"].split(":")[1]
    tex_id = f"cobblemon:textures/pokemon/{spec['folder']}/{name}.png"
    variation = {"aspects": [spec["aspect"]], "model": f"cobblemon:{name}.geo", "texture": tex_id}
    if has_glow:
        variation["layers"] = [{"name": spec.get("glow_layer", "festive_glow"), "emissive": True,
                                "texture": f"cobblemon:textures/pokemon/{spec['folder']}/{name}_glow.png"}]
    variations = [variation] + [dict(variation, aspects=[spec["aspect"], extra]) for extra in spec.get("also_with", [])]
    (out / f"{name}.json").write_text(json.dumps({"species": spec["species"], "order": 100, "variations": variations}, indent=2) + "\n", encoding="utf-8")
    print(f"{name}: {len(cubes)} cubes, texture {W}x{H * 2}, glow {has_glow}")

if __name__ == "__main__":
    import specs
    for s in sys.argv[1:]:
        build(specs.SKINS[s], Path(__file__).parent / "out" / s)

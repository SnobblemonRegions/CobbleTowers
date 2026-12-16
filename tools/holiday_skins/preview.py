"""Renders built skins (out/<skin>/) from four sides in a Blockbench started with --remote-debugging-port=9333, into one sheet.
Usage: preview.py <sheet.png> <skin key>..."""
import asyncio, base64, io, json, sys, urllib.request
from pathlib import Path

import websockets
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import os
import specs  # noqa: E402

OUT = Path(__file__).parent / "out"
VIEWS = [("front left", (-1, 0.35, -1)), ("side", (-1, 0.15, 0)), ("front", (0, 0.2, -1)), ("back right", (1, 0.55, 1))]


def call(method, params):
    async def go():
        url = json.load(urllib.request.urlopen("http://127.0.0.1:9333/json"))[0]["webSocketDebuggerUrl"]
        async with websockets.connect(url, max_size=200 * 1024 * 1024) as ws:
            await ws.send(json.dumps({"id": 1, "method": method, "params": params}))
            while True:
                m = json.loads(await ws.recv())
                if m.get("id") == 1:
                    return m["result"]
    return asyncio.run(go())


def ev(js):
    r = call("Runtime.evaluate", {"expression": js, "awaitPromise": True, "returnByValue": True})
    if "exceptionDetails" in r:
        raise SystemExit(r["exceptionDetails"].get("exception", {}).get("description", r["exceptionDetails"]))
    return r["result"].get("value")


LOAD = """(async()=>{
  for (const p of ModelProject.all.slice()) { p.saved = true; await p.close(true); }
  if (!newProject(Formats.bedrock)) throw new Error('Blockbench did not open a new project');
  Codecs.bedrock.parse(JSON.parse(%(geo)s), %(path)s);
  const t = new Texture({name: 'skin.png'}).fromDataURL(%(tex)s).add(false);
  await new Promise(r => setTimeout(r, 900));
  t.apply(true); Canvas.updateAll();
  const box = new THREE.Box3(); Cube.all.forEach(c => c.mesh && box.expandByObject(c.mesh));
  const c = box.getCenter(new THREE.Vector3()), s = box.getSize(new THREE.Vector3());
  window.__fit = {c: c.toArray(), d: Math.max(s.x, s.y, s.z) * 1.55 * %(zoom)s};
  const r = Preview.selected.canvas.getBoundingClientRect();
  return [r.x, r.y, r.width, r.height];
})()"""
CAM = """(()=>{ const pv = Preview.selected, f = window.__fit, d = %s, n = Math.hypot(...d);
  pv.controls.target.set(...f.c);
  pv.camera.position.set(f.c[0] + d[0] / n * f.d, f.c[1] + d[1] / n * f.d, f.c[2] + d[2] / n * f.d);
  pv.controls.update(); pv.render(); return 1; })()"""

if os.environ.get("VIEWS"):
    VIEWS = [(f"view {i}", d) for i, d in enumerate(json.loads(os.environ["VIEWS"]))]
ZOOM = float(os.environ.get("ZOOM", "1"))
sheet_path, keys = sys.argv[1], sys.argv[2:]
rows = []
for key in keys:
    name = specs.SKINS[key]["name"]
    folder = OUT / key
    geo = folder / f"{name}.geo.json"
    tex = "data:image/png;base64," + base64.b64encode((folder / f"{name}.png").read_bytes()).decode()
    rect = ev(LOAD % {"geo": json.dumps(geo.read_text(encoding="utf-8")), "path": json.dumps(geo.resolve().as_posix()),
                      "tex": json.dumps(tex), "zoom": 1 / ZOOM})
    shots = []
    for label, d in VIEWS:
        ev(CAM % json.dumps(d))
        data = call("Page.captureScreenshot", {"format": "png", "clip": dict(zip(("x", "y", "width", "height"), rect), scale=1)})
        im = Image.open(io.BytesIO(base64.b64decode(data["data"]))).convert("RGB")
        im.thumbnail((470, 470))
        ImageDraw.Draw(im).text((6, 4), f"{key} - {label}", fill=(255, 255, 0))
        shots.append(im)
    rows.append(shots)
w = sum(i.width for i in rows[0])
h = sum(r[0].height for r in rows)
sheet = Image.new("RGB", (w, h), (30, 30, 36))
y = 0
for r in rows:
    x = 0
    for im in r:
        sheet.paste(im, (x, y)); x += im.width
    y += r[0].height
sheet.save(sheet_path)
print(sheet_path, sheet.size)

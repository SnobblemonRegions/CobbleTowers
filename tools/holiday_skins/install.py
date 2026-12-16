"""Puts built skins (out/<skin>/) into the mod: model, textures and resolver, then removes z-fighting and saves each .bbmodel from the
finished model, using a Blockbench started with --remote-debugging-port=9333.

Usage: python install.py <skin key>...
"""
import json
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import specs  # noqa: E402

ASSETS = HERE.parents[1] / "src/main/resources/assets/cobblemon"
RESOLVERS = ASSETS / "bedrock/pokemon/resolvers/zz_cobbletowers_holiday"

SAVE = """(async()=>{
  for (const p of ModelProject.all.slice()) { p.saved = true; await p.close(true); }
  if (!newProject(Formats.bedrock)) throw new Error('Blockbench did not open a new project');
  Codecs.bedrock.parse(JSON.parse(%(geo)s), %(path)s);
  const t = new Texture({name: %(png)s}).fromDataURL(%(tex)s).add(false);
  await new Promise(r => setTimeout(r, 900));
  t.apply(true); Project.name = %(name)s; Project.geometry_name = %(name)s;
  const bb = Codecs.project.compile();
  return typeof bb === 'string' ? bb : JSON.stringify(bb);
})()"""


def model_path(spec):
    return ASSETS / "bedrock/pokemon/models" / spec["folder"] / f"{spec['name']}.geo.json"


def main(keys):
    for key in keys:
        spec, out = specs.SKINS[key], HERE / "out" / key
        name = spec["name"]
        model_path(spec).parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(out / f"{name}.geo.json", model_path(spec))
        textures = ASSETS / "textures/pokemon" / spec["folder"]
        textures.mkdir(parents=True, exist_ok=True)
        for png in (f"{name}.png", f"{name}_glow.png"):
            if (out / png).exists():
                shutil.copy(out / png, textures / png)
        RESOLVERS.mkdir(parents=True, exist_ok=True)
        shutil.copy(out / f"{name}.json", RESOLVERS / f"{name}.json")
        print("installed", name)
    subprocess.run([sys.executable, str(HERE / "fix_zfight.py")], check=True)

    preview = (HERE / "preview.py").read_text(encoding="utf-8").split("if os.environ.get")[0]
    blockbench = {"__file__": str(HERE / "preview.py")}
    exec(preview, blockbench)          # reuses its DevTools connection (call, ev)
    import base64
    for key in keys:
        spec = specs.SKINS[key]
        name, geo = spec["name"], model_path(spec)
        png = HERE / "out" / key / f"{name}.png"
        saved = blockbench["ev"](SAVE % {"geo": json.dumps(geo.read_text(encoding="utf-8")), "path": json.dumps(geo.as_posix()),
                                         "png": json.dumps(png.name), "name": json.dumps(name),
                                         "tex": json.dumps("data:image/png;base64," + base64.b64encode(png.read_bytes()).decode())})
        (HERE / f"{name}.bbmodel").write_text(saved, encoding="utf-8")
        print("saved", f"{name}.bbmodel", len(saved))


if __name__ == "__main__":
    main(sys.argv[1:])

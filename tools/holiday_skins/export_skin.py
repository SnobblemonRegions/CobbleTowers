"""Export one skin from the open Blockbench project into the mod: geo, bbmodel, textures and resolver.
Usage: export_skin.py <skin key> <skin name> <species folder>, e.g. export_skin.py cetitan cetitan_scarf 0975_cetitan"""
import sys, subprocess, shutil, os
from pathlib import Path
os.chdir(Path(__file__).parent)
R = Path(__file__).resolve().parents[2].as_posix()
key, name, folder = sys.argv[1:4]
js = f"""ModelProject.all.filter(p => p.name == '{name}').pop().select();
const fs = require('fs');
const R = '{R}';
Project.geometry_name = '{name}';
const geo = Codecs.bedrock.compile();
const g = typeof geo === 'string' ? geo : JSON.stringify(geo, null, 2);
fs.mkdirSync(R + '/src/main/resources/assets/cobblemon/bedrock/pokemon/models/{folder}', {{recursive: true}});
fs.writeFileSync(R + '/src/main/resources/assets/cobblemon/bedrock/pokemon/models/{folder}/{name}.geo.json', g);
const bb = Codecs.project.compile();
fs.writeFileSync(R + '/tools/holiday_skins/{name}.bbmodel', typeof bb === 'string' ? bb : JSON.stringify(bb));
return {{project: Project.name, geoBytes: g.length}};
"""
open(f'out/{key}/export.js', 'w').write(js)
print(subprocess.run([sys.executable, 'js.py', f'out/{key}/export.js'], capture_output=True, text=True).stdout[:300])
tex = f'{R}/src/main/resources/assets/cobblemon/textures/pokemon/{folder}'
os.makedirs(tex, exist_ok=True)
for f in os.listdir(f'out/{key}'):
    if f.startswith(name) and f.endswith('.png'):
        shutil.copy(f'out/{key}/{f}', tex); print('tex', f)
shutil.copy(f'out/{key}/{name}.json', f'{R}/src/main/resources/assets/cobblemon/bedrock/pokemon/resolvers/zz_cobbletowers_holiday/{name}.json')
print('resolver ok')

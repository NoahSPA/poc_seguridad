"""Captura hashes de fuentes; nunca lee secretos ni incluye contenidos de archivos."""
from pathlib import Path
import hashlib, json, subprocess, datetime
root = Path(__file__).resolve().parents[2]
out = Path(__file__).parent / 'evidence'
out.mkdir(exist_ok=True)
files = subprocess.check_output(['git','ls-files','--cached','--others','--exclude-standard'], cwd=root, text=True).splitlines()
rows = []
for name in sorted(set(files)):
    p = root / name
    if name.startswith(('docs/auditoria-seguridad/', 'evidence/', 'observatory/dist/')) or not p.is_file():
        continue
    if p.suffix.lower() not in {'.java','.ts','.js','.mjs','.json','.xml','.yaml','.yml','.sql','.md','.ps1','.html','.properties','.css'}:
        continue
    if any(s in name.lower() for s in ['secret','credential','.env','keystore']):
        continue
    rows.append({'path':name,'sha256':hashlib.sha256(p.read_bytes()).hexdigest()})
manifest = {'utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'commit':subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True).strip(),'scope':'Fuentes/configuración/documentación no secreta versionada o no ignorada; exclusiones explícitas en capture-baseline.py','files':rows}
manifest['tree_sha256']=hashlib.sha256(json.dumps(rows,sort_keys=True).encode()).hexdigest()
target=out/'baseline-initial.json'
if target.exists():
    target=out/'baseline-final.json'
target.write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
(out/('git-status-initial.txt' if target.name=='baseline-initial.json' else 'git-status-final.txt')).write_text(subprocess.check_output(['git','status','--short'],cwd=root,text=True),encoding='utf-8')
print(json.dumps({k:v for k,v in manifest.items() if k!='files'},ensure_ascii=False))

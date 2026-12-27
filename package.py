"""Build Windows x64 and source packages from independent clock projects."""
import json,os,subprocess,shutil,tempfile,zipfile,hashlib
from pathlib import Path
root=Path(__file__).resolve().parent
out=root/'docs/files'
out.mkdir(exist_ok=True,parents=True)
for item in json.loads((root/'catalog.json').read_text()):
 slug=item['slug']
 folder=root/'clocks'/slug
 win=folder/'Windows'
 print(slug,flush=True)
 shutil.copyfile(win/'index.html',root/'docs/view'/f'{slug}.html')
 with tempfile.TemporaryDirectory() as tmp:
  exe=Path(tmp)/item['exe']
  subprocess.run(['go','build','-buildvcs=false','-trimpath','-ldflags=-s -w -H windowsgui','-o',str(exe),'.'],cwd=win,env=dict(os.environ,GOARCH='amd64',GOOS='windows'),check=True)
  with zipfile.ZipFile(out/f'{slug}-windows.zip','w',zipfile.ZIP_DEFLATED) as z:
   for f in [exe,*win.glob('*.txt')]:z.write(f,f.name)
 with zipfile.ZipFile(out/f'{slug}-source.zip','w',zipfile.ZIP_DEFLATED) as z:
  for f in sorted(folder.rglob('*')):
   if f.is_file() and 'out' not in f.parts and f.suffix in {'.html','.txt','.go','.mod','.sum','.md','.py','.java','.xml','.sh','.png','.webp','.ttf','.bin','.jpg','.json'}:
    z.write(f,f.relative_to(folder.parent))
with (root/'docs/SHA256SUMS.txt').open('w') as fp:
 for f in sorted([*out.glob('*'),*(root/'docs/view').glob('*.html')]):
  print(hashlib.sha256(f.read_bytes()).hexdigest(),f.relative_to(root/'docs'),sep='  ',file=fp)

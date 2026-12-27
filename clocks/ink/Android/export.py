import struct, pathlib
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
 b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
 a=b.new_page(viewport={'width':1800,'height':1400})
 a.set_content(pathlib.Path('../Windows/index.html').read_text().replace('.then(loop)',''))
 a.evaluate('document.fonts.ready')
 a.evaluate("""document.body.style.background='transparent';c.style.display='none';document.querySelector('svg').style.cssText='width:220px;color:#28221e;top:0;position:absolute'""")
 a.locator('svg').screenshot(path='assets/sign.png',omit_background=True)
 with open('assets/paint.bin','wb') as f:
  for i in range(40):
   strokes=a.evaluate("""i=>design(i%10,Math.floor(i/10)).map(d=>[parseInt(d.color,16),d.reserve||[],prepare(d,0).points.map(a=>[a.x,a.y-80,a.r,a.theta])])""",i)
   f.write(struct.pack('>i',len(strokes)))
   for color,reserve,pts in strokes:
    f.write(struct.pack('>i',len(reserve)))
    for xy in reserve:f.write(struct.pack('>ff',*xy))
    f.write(struct.pack('>ii',color,len(pts)))
    for pt in pts:f.write(struct.pack('>ffff',*pt))
 b.close()

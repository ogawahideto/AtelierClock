from playwright.sync_api import sync_playwright
import pathlib,struct
with sync_playwright() as p:
 b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
 a=b.new_page(viewport={'width':1280,'height':720});a.on('pageerror',lambda e:print(e))
 a.set_content(pathlib.Path('../Windows/index.html').read_text().replace('\nloop()\n','\n'))
 with open('assets/paint.bin','wb') as f:
  for i in range(40):
   strokes=a.evaluate('i=>art(i%10,Math.floor(i/10)).map(s=>[parseInt(s.col,16),sample(s)])',i)
   f.write(struct.pack('>i',len(strokes)))
   for color,pts in strokes:
    f.write(struct.pack('>ii',color,len(pts)))
    for pt in pts:f.write(struct.pack('>ffff',*pt))
 b.close()

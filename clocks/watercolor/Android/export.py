from playwright.sync_api import sync_playwright
import pathlib,struct
with sync_playwright() as p:
 b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
 a=b.new_page(viewport={'width':1200,'height':700});a.on('pageerror',lambda e:print(e))
 a.set_content(pathlib.Path('../Windows/index.html').read_text().replace('\nloop()\n','\n'))
 with open('assets/paint.bin','wb') as f:
  for i in range(40):
   strokes=a.evaluate("""i=>{let list=design(i%10,Math.floor(i/10));if(!list.outline)throw Error('base');let v=256;return list.map((d,j)=>{if(j>=list.outline&&!d.shine){if(value(d.color)>v)throw Error('order');v=value(d.color)}let s=prepare(d,0);return [parseInt(s.color.slice(1),16),s.points.map(a=>[a.x,a.y-80,a.r,a.theta])]})}""",i)
   f.write(struct.pack('>i',len(strokes)))
   for color,pts in strokes:
    f.write(struct.pack('>ii',color,len(pts)))
    for pt in pts:f.write(struct.pack('>ffff',*pt))
 print('40 designs verified')
 b.close()

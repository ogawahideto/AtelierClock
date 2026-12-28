from pathlib import Path
import json, hashlib, re

def versioned(match):
 path=match.group(2)
 digest=hashlib.sha256((Path('docs')/path).read_bytes()).hexdigest()[:12]
 return f'{match.group(1)}="{path}?v={digest}"'

items=json.loads(Path('catalog.json').read_text())
cards=''
for i,item in enumerate(items,1):
 s,title,kind,desc=[item[k] for k in ['slug','title','kind','desc']]
 category='paint' if i in [1,2,4,5,6,7] else 'carve' if 8<=i<=11 else 'craft'
 def link(name,url):
  size=(Path('docs')/url).stat().st_size
  unit=f'{size/1048576:.1f} MB' if size>=1048576 else f'{max(1,round(size/1024))} KB'
  return f'<a download href="{url}" aria-label="{title} {name} {unit}" title="{name} · {unit}"><svg width="14" height="14" aria-hidden="true"><use href="#dl"/></svg>{name}</a>'
 buttons=link('Windows',f'files/{s}-windows.zip')
 if item['android']:buttons+=link('Android',f'files/{s}.apk')
 buttons+=link('HTML',f'view/{s}.html')+link('ソース',f'files/{s}-source.zip')
 cards+=f'''<article id="{s}" data-group="{category}" data-apk="{int(item['android'])}">
<a class="photo" href="view/{s}.html" target="_blank" rel="noopener" aria-label="{title}を別タブで再生"><img src="thumbs/{s}.jpg" width="800" height="450" alt="{title}のプレビュー"><span>▶　時計を開く</span></a>
<div class="meta"><small>{i:02}</small>{kind}<a class="movie" href="videos/{s}.mp4" aria-label="{title}の紹介動画を再生">▶ 紹介動画　12秒</a></div><h2>{title}</h2><p>{desc}</p>
<div class="links">{buttons}</div></article>\n'''
html=Path('gallery.html').read_text().replace('<!--cards-->',cards)
html=re.sub(r'(href|src)="((?:view/|files/|thumbs/|videos/|SHA256SUMS)[^"]+)"',versioned,html)
Path('docs/index.html').write_text(html)

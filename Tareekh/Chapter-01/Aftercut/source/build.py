import os,base64,json,re
from pathlib import Path
os.chdir(Path(__file__).resolve().parent)
def embed(path,mime):
 return 'data:'+mime+';base64,'+base64.b64encode(path.read_bytes()).decode('ascii')
data={'subs':json.loads(Path('render/captions.json').read_text(encoding='utf-8'))}
for k,ext,mime in [('art','webp','image/webp'),('movies','mp4','video/mp4'),('audio','mp3','audio/mpeg')]:
 data[k]={f.stem:embed(f,mime) for f in sorted(Path(k).glob('*.'+ext)) if f.stem not in {'line','night'}}
def read(f):
 return (Path('src')/f).read_text(encoding='utf-8') if Path('src',f).exists() else ''
css=''
for family,face,w in [('Reader','reader',400),('Reader','reader-bold',700),('Heading','heading',700),('Mono','mono',400)]:
 css+=f'@font-face{{font-family:{family};font-weight:{w};font-display:swap;src:url('+embed(Path(f'fonts/{face}.ttf'),'font/ttf')+')}'
page='''<!DOCTYPE html><html lang="hi-Latn"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1,viewport-fit=cover"><meta name="theme-color" content="#100f10"><title>Tareekh • 01 • Shaadi Mein Qatl</title><style>'''+css+read('player.css')+read('puzzles.css')+read('live.css')+read('film.css')+'''</style></head><body><main id="app"></main><script>window.DATA='''+json.dumps(data,separators=(',',':'))+';\n'+'\n;\n'.join(read(k+'.js') for k in ['story','puzzles','sound','film','window','player','live'])+'</script></body></html>'
out=Path('Tareekh-01-Aftercut.html')
out.write_text(page,encoding='utf-8')
print(out,len(data['art']),len(data['movies']),out.stat().st_size)

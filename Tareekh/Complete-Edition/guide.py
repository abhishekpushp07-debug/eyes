from press import *
def make(src,dest,brand,lookup):
 L=src.read_text().strip().splitlines();assert len(L)==80
 W,H=460,622;M=31;B=W-2*M
 c=Canvas(str(dest),pagesize=(W,H),pageCompression=1);c.setTitle("Tareekh  /  "+brand+"  /  Writing and play guide");c.setAuthor('Tareekh')
 for off in range(0,len(L),4):
  keys,a,b,t=L[off:off+4];num,section,title,id=keys.split('|')
  c.bookmarkPage(num);c.addOutlineEntry(num+'   '+title,num)
  quote=lookup[id] if id in lookup else id
  assert "/" not in id or id in lookup
  line(c,0,0,W,H,ivory);line(c,0,H-35,W,35,ink)
  text(c,M,H-22,'T A R E E K H    /    PLAY GUIDE',z=8,color=brass);text(c,W-M,H-22,brand,z=8,color=ivory,align='right')
  text(c,M,H-63,num+'   /   '+section.upper(),'type',10,rust)
  text(c,M,H-101,title,'display',min(30,B/pm.stringWidth(title,'display',1)),ink)
  def para(s,y,size=13.2,weight='roman',fg=ink,box='',gap=12):
   top=12 if box else 0
   p=pg(esc(s),size,weight,fg,1.37);w,h=p.wrap(B-top*2,10000);y-=h+top*2
   if box:line(c,M,y,B,h+top*2,box)
   p.drawOn(c,M+top,y+top);return y-gap
  y=para(quote,H-120,12.7,'heavy',teal,smoke,17)
  y=para(b,para(a,y));y-=10
  text(c,M,y,'KHEL KAR DEKHO','type',9,rust)
  y=para(t,y-10,13.3,'roman',ivory,teal)
  print(num,round(y));assert y>=32
  line(c,M,31,B,.55,muted);text(c,M,16,'Khelne ke baad padho    /    Spoilers',z=8,color=muted);text(c,W-M,16,num+'    /    20','type',8,rust,'right')
  c.showPage()
 c.save()
if __name__=='__main__':
 texts={}
 for n in range(1,16):
  for v in json.loads((home/f'{n:02}.json').read_text())['ev']:
   texts[f"{n:02}/"+v["i"]]=v.get("t") or (v.get("o") or [{}])[0].get('a','')
 make(home/'Guide-source.txt',home/'Tareekh-Play-Guide.pdf','01     /     15',texts)

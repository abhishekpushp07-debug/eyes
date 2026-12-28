"""Print the in-game reading route. Python 3, reportlab, PyMuPDF and node."""
import subprocess,sys,json,re,io,os,html,unicodedata
from pathlib import Path as P
from reportlab.pdfgen.canvas import Canvas
from reportlab.lib.colors import HexColor as col
from reportlab.pdfbase import pdfmetrics as pm
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import Paragraph
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.utils import ImageReader
import fitz
home=P(__file__).resolve().parent
def manuscript():return json.loads(subprocess.check_output(['node',str(home/'readout.cjs')]))
for n,f in [('roman','reader'),('heavy','reader-bold'),('display','heading'),('type','mono')]:
 pm.registerFont(TTFont(n,str(home/'art'/(f+'.ttf'))))
pm.registerFontFamily('roman',normal='roman',bold='heavy',italic='roman',boldItalic='heavy')
teal='#0E5055';ink='#102529';rust='#8A362D';brass='#DFAC67';muted='#48605F';ivory='#FCF8F0';smoke='#E1EBE7'
def line(c,x,y,b,h,color):
 c.setFillColor(col(color));c.rect(x,y,b,h,fill=1,stroke=0)
def text(c,x,y,s,font='type',z=10,color=ink,align='left'):
 c.setFillColor(col(color));c.setFont(font,z)
 getattr(c,{'left':'drawString','right':'drawRightString','mid':'drawCentredString'}[align])(x,y,s)
def clean(s):
 t=unicodedata.normalize('NFC',str(s or '')).replace('\u200d','').replace('\ufe0f','')
 for k,v in {'↳':'  >','↑':'(upar)','→':' > ','←':' < ','↗':' > ','█':'#','◆':'*','✓':'[haan]','□':'[khaali]','━':'—','❤':'[dil]','🌻':'[surajmukhi]','🌺':'[gudhal]','🙏':'[haath jode]','😂':'[hansi]','🌷':'[tulip]','🌼':'[phool]','📎':'[file]','…':'…'}.items():t=t.replace(k,v)
 return t
def esc(s):
 v=html.escape(clean(s),quote=False).replace('\n','<br/>')
 return re.sub('~~(.*?)~~',r'<strike>\1</strike>',v)
def pg(s,z=11.9,ft='roman',color=ink,leading=1.36):
 return Paragraph(s,ParagraphStyle('p',fontName=ft,fontSize=z,leading=z*leading,textColor=col(color),splitLongWords=1,spaceBefore=0,spaceAfter=0,allowWidows=False,allowOrphans=False))
def plate(c,banner,x,y,w,h):
 doc=fitz.open(stream=banner.encode('utf8'),filetype='svg')
 pix=doc[0].get_pixmap(matrix=fitz.Matrix(1.6,1.6))
 c.drawImage(ImageReader(io.BytesIO(pix.tobytes('png'))),x,y,w,h,mask='auto')
def make_book(book,dest):
 W,H=475,726
 M=34;B=W-2*M
 c=Canvas(str(dest),pagesize=(W,H),pageCompression=1);c.setTitle('Tareekh | Teen phone, ek tareekh');c.setAuthor('Tareekh')
 def head():
  line(c,0,0,W,H,ivory);text(c,M,H-28,'T A R E E K H',z=9,color=teal)
  text(c,W-M,H-28,f"{num:02}   /   {title}",'heavy',10,teal,'right');line(c,M,H-39,B,.7,'#B4B2A0')
  text(c,M,20,date,z=8.8,color=muted);text(c,W-M,20,str(c.getPageNumber()).zfill(3),z=9,color=teal,align='right')
  return H-54
 def new():
  nonlocal y
  c.showPage();y=head()
 def draw(p,b=B,x=M,bg='',gap=6,pad=0,keep=0,bar=''):
  nonlocal y
  w=b-pad*2;_,h=p.wrap(w,100000)
  if y-h-2*pad-keep<37 and h+2*pad+keep<H-96:new()
  while h+2*pad>y-37:
   if y<122:new();continue
   ps=p.split(w,y-40-2*pad)
   if not ps:
    if y==H-54:raise ValueError(p.getPlainText()[:200])
    new();continue
   draw(ps[0],b,x,bg,0,pad,0,bar);new();p=ps[1];_,h=p.wrap(w,100000)
  if bg:line(c,x,y-h-2*pad,b,h+2*pad,bg)
  if bar:line(c,x,y-h-2*pad,2,h+2*pad,bar)
  p.drawOn(c,x+pad,y-h-pad);y-=h+2*pad+gap
 line(c,0,0,W,H,ink)
 plate(c,book[0]['art'],0,0,W,138)
 text(c,39,H-77,'M U M B A I    /    2 0 2 8',z=11,color=brass)
 text(c,35,H-200,'Tareekh','display',86,ivory)
 text(c,40,H-249,'Teen phone, ek tareekh.','roman',21,brass)
 line(c,41,281,48,2,brass)
 text(c,41,242,'Padhne ki copy   /   '+str(len(book))+' chapters','heavy',14,ivory)
 text(c,41,217,'Mysa Sahay     ·     Abhishek     ·     Vikrant Kadam','roman',12,'#BFD0C8')
 c.showPage()
 title='Raasta';date='TAREEKH';num=0;y=head()
 text(c,M,y-30,'Ek raasta','display',30,teal);y-=50
 draw(pg('Khel mein tumhaare jawaab se kuch logon ki kismat badalti hai. Yahaan har mod par ek jawaab liya hai. Hara hissa us faisle ka hai. Kaagaz pehli baar milte hi uski poori baat padh sakte ho. Awaaz aur film ka haal bhi saath hai.',11.8),gap=15)
 for a in book:
  text(c,M,y-12,f"{a['n']:02}",z=10,color=rust)
  text(c,M+35,y-12,'Shaadi mein qatl' if a['n']==1 else a['title'],'heavy',12)
  text(c,W-M-34,y-12,a['date'],'type',9,teal,'right')
  c.linkRect('',f"ch{a['n']}",(M,y-19,W-M,y+3),relative=0,thickness=0);y-=26
 draw(pg('Is kalpanik kahaani mein maut aur yaun hinsa ka zikr hai. Naam aur waaqye kalpanik hain. Emoji ka matlab square brackets mein likha hai.',10,color=muted))
 c.showPage()
 shown=set();toc=[]
 for a in book:
  num=a['n'];title='Shaadi mein qatl' if num==1 else a['title'];date=a['date'];y=head()
  toc.append(c.getPageNumber());c.bookmarkPage(f'ch{num}');c.addOutlineEntry(f'{num:02}   {title}',f'ch{num}')
  text(c,M,y-24,date.upper(),z=10,color=rust);text(c,M,y-77,title,'display',36,ink)
  plate(c,a['art'],M,y-208,B,117);y-=225
  if num==1:
   draw(pg('“Ek baar aur!”<br/><br/>Saamne ki mez par ek bachchi dono haath sir se oopar utha ke taali baja rahi hai.<br/><br/>Parde ke peechhe koi ek aadmi ko peeth ke bal lita raha hai. Do ungliyaan uski gardan par. Phir wahi ungliyaan zara doosri taraf.<br/><br/>“Koi ambulance bulaao. Meri awaaz aa rahi hai?”',13),gap=16)
   draw(pg('USI DIN SUBAH   /   06.00',10,'type',rust),keep=95)
  elif a.get('lead'):draw(pg(esc(a['lead']),13,color=teal),gap=16)
  def paper(k,v):
   if k in shown:return
   shown.add(k)
   name=esc(v.get('t') or v.get('title'))
   body=[esc(v.get(f)) for f in ('body','description','words','detail') if v.get(f)]
   if name=='Niyam' and v.get('body'):
    body=[esc([l for l in v['body'].splitlines() if re.match(r'^\d+\.\s*\S',l)][-1])]
   codes={'photo':'TASVEER','audio':'AWAAZ','video':'FILM','object':'CHEEZ','folder':'ALBUM'}
   hd='<font name="type" size="9" color="'+rust+'">'+codes.get(v.get('kind'),'KAAGAZ')+'</font>   <b>'+name+'</b>'
   draw(pg(hd+'<br/>'+'<br/>'.join(body),10.6,color='#46392E'),B-12,M+6,'#F3E9D8',9,10,0,'#CAA569')
  for r in a['rows']:
   k=r['k'];t=esc(r.get('t'));time=esc(r.get('time')).replace(':','.')
   if k=='q':
    for key,v in r['docs']:paper(key,v)
    s='<font name="type" size="8.5" color="'+teal+'">FAISLA</font>     '+t+'<br/>' if t else ''
    s+='<b>'+esc(r.get('a'))+'</b>'
    if r.get('r'):s+='<br/>'+esc(r['r'])
    draw(pg(s,11.3,color='#173939'),B,M,smoke,9,10,0,teal)
   elif k=='phone':
    draw(pg(t+'   <font name="type" size="10" color="#F6CD90">'+time+'</font>',16,'heavy',ivory),B,M,ink,9,9,80)
   elif k=='to':
    draw(pg(t,10.3,'heavy',rust),B,M,'',3,0,54)
   elif k=='away':
    draw(pg(t,10.3,'type',teal),gap=8,keep=85)
   elif k=='msg':
    color=teal if r.get('own') else (rust if r['who']=='~Khata' else ink)
    headtext='<font size="9.6" name="heavy" color="'+color+'">'+esc(r.get('who'))+'</font>   <font size="8.4" name="type" color="'+muted+'">'+time+'</font>    '
    draw(pg(headtext+t,11.6),B-16,M+(16 if r.get('own') else 0),gap=5)
   elif k in ['ending','cliff','memo']:
    draw(pg(t,13.5,'heavy',ivory),B,M,teal if k=='memo' else ink,11,13)
   elif k!='paper' and t:draw(pg(t),gap=7)
   if k!='q':
    for key,v in r['docs']:
     if k=='paper' and key in shown:draw(pg('Kaagaz   /   '+esc(v.get('t') or v.get('title')),10.3,'heavy',muted))
     else:paper(key,v)
  c.showPage()
 c.save()
 doc=fitz.open(dest)
 for ix,number in enumerate(toc):
  top=list(doc[1].search_for('Raasta'))
  p=doc[1];coords=[l['from'] for l in p.get_links()]
  if ix<len(coords):p.insert_text((W-M-18,coords[ix].y0+14),str(number),fontsize=9,color=(.06,.28,.32))
 tmp=dest.with_suffix('.tmp');doc.save(tmp,garbage=4,deflate=True);doc.close();tmp.replace(dest)
 print('Story',dest,'chapters',len(book),'pages',c.getPageNumber()-1,'documents',len(shown),toc)
if __name__=='__main__':make_book(manuscript(),P(sys.argv[1] if len(sys.argv)>1 else 'Tareekh.pdf'))

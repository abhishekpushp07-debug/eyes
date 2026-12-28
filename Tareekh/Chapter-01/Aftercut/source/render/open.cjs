const {createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),{spawn}=require('child_process'),{once}=require('events')
const trainOnly=process.argv.includes('--window')
const tall=process.argv.includes('--portrait')
// Each shot has its own optical centre, in the coordinates of the wide negative.
const focus=[641,607,635,958,834,567,563,790,563,568,823,954,735,640,765,640]
function portrait(t,k,i,s,d){
 const ratio=k==='line'?1.43:k==='dance'?1.4:1.59
 g.restore();g.save()
 g.fillStyle='#03090e';g.fillRect(0,0,720,1280)
 g.translate(360-ratio*focus[i],k==='line'?12:20)
 g.scale(ratio,ratio)
}
function letter(t,k,i,s,d){
 g.restore();g.save()
 // Keep warm bulbs and the track in the picture. Never lay type on top of the train.
 rect(0,0,720,257,gradient(0,257,['#050c10','#04090b87','#05090b00']))
 rect(0,804,720,476,gradient(804,476,['#04080e00','#02080ccd','#040b10','#040a0c']))
 let locale=t<2.88?'JUHU    /    21:38':k==='mysa'?'MYSA SAHAY    /    ADVOCATE':
   k==='line'?'DADAR    /    06:00':k==='jeep'?'●  GATE 2':k==='lawn'?'●  LAWN':k==='tent'?'●  TENT':''
 if(locale)text(locale,46,122,29,'#ffdaa1','M')
 if(t>21.2&&t<37.02){
   g.save()
   const y=k==='dadar'?323:k==='night'?260:411
   g.translate(49-666*1.14,y-105*1.14);g.scale(1.14,1.14);phone(t-21.2)
   g.restore()
 }
 const sub=subs.find(([a,b])=>t>=a&&t<b)
 if(sub){
   const words=sub[2].split(' '),sz=41
   g.font=sz+'px R'
   let best=Infinity,lines=[sub[2]]
   if(g.measureText(sub[2]).width>621)for(let j=1;j<words.length;j++){
    let a=words.slice(0,j).join(' '),b=words.slice(j).join(' '),len=max(g.measureText(a).width,g.measureText(b).width)
    if(len<best){lines=[a,b];best=len}
   }
   lines.forEach((l,j)=>text(l,360,1045+(2*j+1-lines.length)*28,sz,'#fff2da','R','center'))
 }
 if(i===0||d>2.35)rect(0,0,720,1280,'rgba(4,8,12,'+(1-ease(s/(i?.16:.38)))+')')
 if(t>55.32)rect(0,0,720,1280,'rgba(4,8,12,'+ease((t-55.32)/.65)+')')
 g.restore()
}

const W=1280,H=720,F=24,D=trainOnly?8:56,{sin,cos,PI,abs,floor,exp,pow,min,max}=Math,c=createCanvas(tall?H:W,tall?W:H),g=c.getContext('2d'),imgs={}
for(const [file,id] of Object.entries({heading:'Ser',mono:'M','reader-bold':'R'}))GlobalFonts.registerFromPath('fonts/'+file+'.ttf',id)
const clip=v=>min(1,max(0,v)),ease=v=>clip(v)**2*(3-2*clip(v)),frac=v=>v-floor(v),rnd=v=>frac(sin(v*1253.1)*917722.54)
const rect=(x,y,w,h,f,b=g)=>{b.fillStyle=f;b.fillRect(x,y,w,h)}
const stroke=(x,y,X,Y,w,f,b=g)=>{b.strokeStyle=f;b.lineWidth=w;b.beginPath();b.moveTo(x,y);b.lineTo(X,Y);b.stroke()}
const text=(s,x,y,sz=30,col='#fff4d7',face='R',align='left',b=g)=>{b.fillStyle=col;b.font=sz+'px '+face;b.textAlign=align;b.fillText(s,x,y)}
const ellipse=(x,y,w,h,f,b=g)=>{b.beginPath();b.ellipse(x,y,w,h,0,0,PI*2);b.fillStyle=f;b.fill()}
function shine(x,y,r,col,alpha=1,b=g){const z=b.createRadialGradient(x,y,0,x,y,r);z.addColorStop(0,col);z.addColorStop(.23,col+'6c');z.addColorStop(1,col+'00');b.save();b.globalAlpha*=alpha;rect(x-r,y-r,r*2,r*2,z,b);b.restore()}
function gradient(y,h,p,b=g){let f=b.createLinearGradient(0,y,0,y+h);p.forEach((k,i)=>f.addColorStop(i/(p.length-1),k));return f}
function trainCar(j){
 const el=createCanvas(935,188),p=el.getContext('2d'),R=(...args)=>rect(...args,p),S=(...args)=>stroke(...args,p)
 R(0,55,935,86,'#111625')
 for(let a of [66,197,680,811]){
  R(a-42,137,115,32,'#101620')
  for(const t of [a-25,a+43]){ellipse(t,163,22,22,'#0d1015',p);ellipse(t,163,15,15,'#2e363d',p);R(t-8,159,16,9,'#171c24')}
  R(a-48,147,116,9,'#373940')
 }
 for(let n=0;n<6;n++)R(255+n*64,113,62,53,n%2?'#282d39':'#212634')
 R(6,14,921,132,gradient(14,132,['#898f93','#dddadd','#ddd4c4','#a69e9d','#524759'],p))
 R(6,91,921,47,gradient(91,47,['#742456','#81285d','#521b42'],p))
 R(6,98,921,2,'#d29294');R(6,131,921,4,'#e3cabc')
 R(14,7,904,18,gradient(7,18,['#555764','#888b92','#444354'],p));R(8,23,917,6,'#202637')
 for(let k=0;k<16;k++){
  const x=24+56*k,door=[1,2,7,8,13,14].includes(k)
  if(door){R(x,33,54,108,'#343948');R(x+4,36,48,100,'#1f2530');R(x+5,37,46,75,'#cca370');R(x+6,38,44,43,'#ebc68d')}
  else{R(x,44,51,43,'#34313e');R(x+2,46,47,38,gradient(46,40,['#ffe7ab','#c7955f','#76574d'],p))}
  for(let l=0;l<3;l++){
   let n=l+3*k+99*j,h=door?66+rnd(n)*12:64+rnd(n)*11,X=x+9+16*l
   let f=['#2d303a','#27353f','#383640','#64403c'][floor(rnd(n+20)*4)]
   ellipse(X,h,6,8,'#40312c',p);ellipse(X,h-4,6,4,'#1f1a22',p);R(X-8,h+7,15,door?32:9,f)
   if(door){S(X-4,h+21,X-9,h-25,3,f);S(X-3,h+35,X-5,133,6,'#252331');S(X+2,h+35,X+5,133,6,'#30303b')}
  }
  if(!door)for(let t=0;t<5;t++)R(x+2,53+t*6,47,1,'#171921af')
  R(x,37,51,2,'#6d6667');R(x+52,30,1,107,'#362b3f4f')
 }
 text('WR     '+(2146+j),270,120,12,'#ffddad','M','center',p)
 if(!j){R(876,28,54,110,'#d69329');R(887,34,42,53,'#242934');R(891,37,34,38,'#485767');R(912,89,17,26,'#fffcd8');R(904,121,26,17,'#8a373c')}
 return el
}
const cars=Array.from({length:4},(_,j)=>trainCar(j))
function commuter(t){
 for(let y of [342,381,395])stroke(0,y,1280,y+(y%2?4:-2),2,'#141622dc')
 for(let x of [110,720]){stroke(x,342,x+110,381,2,'#151925');stroke(x+110,381,x+110,395,2,'#131525')}
 const x=-280+t*644
 g.save();g.globalCompositeOperation='screen'
 shine(x+85,615,190,'#ffdb8d',.45)
 g.restore()
 for(let j=0;j<10;j++){
  const l=x-935*(j+1)
  if(l>1280||l< -935)continue
  g.drawImage(cars[j?1+(j%3):0],l,507+sin(t*38+j*.13)*1.2)
  for(let k=0;k<3;k++)rect(l+143+k*313,516,75,7,'#323240')
  if(j%2){stroke(l+350,511,l+414,455,6,'#181321');stroke(l+414,455,l+358,395,4,'#1a1926');stroke(l+321,395,l+409,395,5,'#1c1623')}
  if(!j)shine(x-10,609,88,'#fff2c4',.84)
 }
 for(const x of [68,1090]){
  rect(x,281,14,439,'#151824');rect(x+3,281,3,439,'#2d3340')
  stroke(x,312,x+122,370,6,'#171b26');stroke(x,370,x+124,370,6,'#171b26')
 }
}
function rain(t){
 g.lineWidth=1.4
 for(let m=0;m<3;m++){
  g.beginPath()
  for(let i=0;i<180;i++){
   let n=i+511*m,a=(t*(1.2+m*.35)+rnd(n)),y=frac(a)*810-30,x=frac(rnd(n+715)-.088*a)*1440-80
   g.moveTo(x,y);g.lineTo(x-2-m,y+18+7*m)
  }
  g.strokeStyle=['#cfeaf21a','#eff7ff21','#deedfa2a'][m];g.stroke()
 }
}
function wet(t){
 rain(t)
 for(let i=0;i<60;i++){
  const x=1280*rnd(i+3),y=780*frac(rnd(i+79)+.019*t*(1+rnd(i))),r=2+7*rnd(i+43)
  ellipse(x,y,r,r*1.35,'#040a0e44');ellipse(x-r*.27,y+r*.56,r*.55,r*.32,'#ecfaff88')
 }
}
const bulb=createCanvas(108,108);shine(54,54,54,'#ffb351',1,bulb.getContext('2d'))
function hall(t){
 for(let i=0;i<66;i++){
  let x=rnd(i)*W,y=rnd(i+72)*200,r=4+26*pow(.5+.5*sin(t*2+i*49),6)
  if(x>406&&x<885)continue
  g.drawImage(bulb,x-r,y-r,2*r,2*r)
 }
 for(let j=0;j<2;j++){
  let x=584+130*j,y=18,dx=(j?1:-1)*sin(t*1.7)*364
  g.beginPath();g.moveTo(x,y);g.lineTo(x-138+dx,470);g.lineTo(x+138+dx,470);g.closePath()
  g.fillStyle=gradient(18,458,['#ffe9c239','#ffe6c621','#ffcd8200']);g.fill()
 }
 for(let i=0;i<70;i++){
  const q=t+i*.12, y=frac(rnd(i)+q*(.12+.29*rnd(i+52)))*800-40
  let x=W*rnd(i+199)+sin(q*3.6)*36+q*4
  g.save();g.translate(x,y);g.rotate(q*1.4+i);ellipse(0,0,2+5*rnd(i),.5+abs(3*sin(q*4)),i%2?'#ed9832ca':'#ffcf6daf');g.restore()
 }
}
function phone(t){
 let u=ease(t/.42)
 g.save();g.translate(666,105+92*(1-u));g.rotate(-.018);g.globalAlpha=u
 rect(0,0,530,449,'#061319f0');rect(0,0,530,5,'#eaba79')
 text('COURT ROOM 6',34,66,37);text('06:01      /      ~Khata',34,106,24,'#d5bb93','M')
 ;['Daksh Raizada','Kunal Sethi','Lata Pawar','Narmada Salunke','Ratan Bhatia','Bachav paksh'].forEach((k,i)=>{
  let v=t-3.9-i*.29
  if(v<0)return
  g.globalAlpha=ease(v/.28)
  if(!i&&t>10.7)rect(13,125,504*ease((t-10.7)*2),49,'#70291d')
  let y=162+i*51
  text(k,35,y,29)
  text(['22 FEB','25 FEB','29 FEB','04 MAR','09 MAR','09 MAR'][i],487,y,27,i?'#ecdcc1':'#ffcb81','M','right')
 });g.restore()
}
const shots=[[0,'dance'],[2.88,'bottle'],[6.15,'blackout'],[9.24,'mysa'],[11.95,'album'],[14.76,'line'],[20.37,'dadar'],[26.95,'night'],[32.18,'vanity'],[37.02,'jeep'],[40.29,'lawn'],[41.71,'tent'],[43.62,'dance'],[46.55,'finale'],[49.89,'screen'],[52.43,'finale']]
const subs=require('./captions.json')
function frame(t){
 if(trainOnly){
  g.drawImage(imgs.line,0,0,W,H)
  commuter(t*1.21)
  wet(t)
  return
 }

 const i=shots.findLastIndex(p=>p[0]<=t),[at,k]=shots[i],s=t-at,d=(shots[i+1]?.[0]||D)-at
 g.save();if(tall)portrait(t,k,i,s,d);g.drawImage(imgs[k],0,0,W,H)
 if(k==='line'){commuter(s);rain(t)}
 if(k==='night')wet(t)
 if(['dance','finale','bottle','blackout','screen'].includes(k))hall(t)
 if(k==='mysa'||k==='album'||k==='vanity'||k==='dadar'){
  for(let j=0;j<8;j++)rect((s*272+226*j)%1800-213,0,63,720,'#ffdfae0b')
  if(k==='dadar')shine(622,577,135,'#aadfff',.38+.12*sin(t*13))
 }
 if(['tent','lawn','jeep'].includes(k)){
  for(let b=0;b<720;b+=5)rect(0,b,W,1,'#0d142239')
  rect(0,s*540,1280,3,'#ffeebb40')
  if(!tall){rect(43,63,18,18,s%.8>.42?'#ec6355':'#86352d');text(['GATE 2','LAWN','TENT'][i-9],79,84,29,'#fff2d5','M')}
 }
 if(tall)return letter(t,k,i,s,d)
 if(t>21.2&&t<37.02)phone(t-21.2)
 if(t<2.88||k==='line'||k==='mysa'){
  rect(0,0,W,143,gradient(0,143,['#050709d6','#06070800']))
  text(t<3?'JUHU   /   21:38':k==='line'?'DADAR   /   06:00':'MYSA SAHAY   /   ADVOCATE',58,85,27,'#ffd09b','M')
 }
 let z=g.createRadialGradient(640,350,180,640,350,789)
 z.addColorStop(0,'#07101700');z.addColorStop(1,'#00061091');rect(0,0,W,H,z)
 rect(0,526,W,194,gradient(526,194,['#07090c00','#060a10b9','#010205eb']))
 let sub=subs.find(([a,b])=>t>=a&&t<b)
 if(k==='line')rect(0,374,1280,77,'#040b10ae')
 if(sub)text(sub[2],640,k==='line'?432:647,40,'#fff6dc','R','center')
 if(i===0||d>2.35)rect(0,0,W,H,'rgba(4,8,12,'+(1-ease(s/(i?.16:.38)))+')')
 if(t>55.32)rect(0,0,W,H,'rgba(4,8,12,'+ease((t-55.32)/.65)+')')
 g.restore()
}
;(async()=>{
 for(const id of new Set(shots.map(s=>s[1])))imgs[id]=await loadImage('art/'+id+'.webp')
 const f=spawn('ffmpeg',['-loglevel','error','-y','-f','rawvideo','-pixel_format','rgba','-video_size',tall?'720x1280':'1280x720','-framerate','24','-i','-','-pix_fmt','yuv420p','-c:v','libx264','-threads','5','-crf','21','-preset','veryfast',trainOnly?'render/train-temp.mp4':tall?'movies/portrait-temp.mp4':'/tmp/tq-picture.mp4'],{stdio:['pipe','inherit','inherit']})
 const exit=once(f,'close')
 for(let n=0;n<F*D;n++){
  frame(n/F)
  if(n%180===0)console.error(n)
  if(!f.stdin.write(Buffer.from(c.data())))await once(f.stdin,'drain')
 }
 f.stdin.end();if((await exit)[0])throw Error('render')
})()

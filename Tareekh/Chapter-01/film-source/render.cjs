// Optional motion source. Node 20+ and @napi-rs/canvas 0.1.100.
const {createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),fs=require('fs'),canvas=createCanvas(720,1280);
process.chdir(__dirname);
for(const [file,name] of Object.entries({heading:'ink',reader:'plain','reader-bold':'plain',mono:'press',hindi:'title'}))
 GlobalFonts.register(fs.readFileSync('../assets/'+file+'.ttf'),name);
(async()=>{const pic=await loadImage('../assets/cover.png');
const g=canvas.getContext('2d',{alpha:false}),w=720,h=1280,ink='#06171c',gold='#f9c37d',white='#fff0d9',accent='#a8dfda',tau=2*Math.PI;
const rect=(x,y,w,h,c)=>{g.fillStyle=c;g.fillRect(x,y,w,h)},disc=(x,y,r,c)=>{g.fillStyle=c;g.beginPath();g.arc(x,y,r,0,tau);g.fill()},
line=(x,y,a,b,c,t=1)=>{g.strokeStyle=c;g.lineWidth=t;g.beginPath();g.moveTo(x,y);g.lineTo(a,b);g.stroke()},
box=(x,y,w,h,r,c)=>{g.fillStyle=c;g.beginPath();g.roundRect(x,y,w,h,r);g.fill()},
grad=(a,b,...colors)=>{let l=g.createLinearGradient(0,a,0,b);colors.forEach((c,i)=>l.addColorStop(i/(colors.length-1),c));return l},
glow=(x,y,r,c)=>{let l=g.createRadialGradient(x,y,0,x,y,r);l.addColorStop(0,c);l.addColorStop(1,c.slice(0,7)+'00');rect(x-r,y-r,r*2,r*2,l)},
txt=(s,x,y,font,c=white,a='center',max=640)=>{g.textAlign=a;g.font=font;g.fillStyle=c;g.fillText(s,x,y,max)},mono=(s,x,y,c=gold)=>txt(s,x,y,'22px press',c),ser=(s,x,y,size=50,c=white)=>txt(s,x,y,'700 '+size+'px ink',c),cl=x=>Math.max(0,Math.min(x,1))
let seed=153;const rand=()=> (seed=seed*16807%2147483647)/2147483647;
function town(t,s=0){
 seed=249;rect(0,0,w,h,grad(0,810,ink,'#263945','#d37855','#f8ba68','#263338',ink));
 glow(475,416,306,'#ffa262dd');disc(475,416,64,'#ffdfa4');
 for(let i=0;i<75;i++)rect(rand()*720,rand()*410,80+rand()*200,rand()*3,'#ffdb8a20');
 for(let j=0;j<3;j++){
 g.save();g.translate(-t*(j+1)*.9,0);
 for(let x=-10;x<1060;){let width=19+rand()*65,top=552+j*39-rand()**2*245,c=['#64494b','#273943','#0b232c'][j];
 rect(x,top,width+1,700-top,c);rect(x+6,top-7,width*.42,8,c);if(rand()<.3)line(x+11,top,x+11,top-38,c,3)
 for(let u=x+5;u<x+width-6;u+=9)for(let y=top+9;y<645;y+=14)if(rand()<.36)rect(u,y,3+rand()*2,6,rand()<.27?'#ffcb80cc':'#ffd28d3a')
 x+=width}g.restore()}
 rect(0,638,w,395,grad(638,833,'#12343b','#0a232b',ink));for(let j=0;j<310;j++){let x=rand()*w,y=rand()*196;rect(x+Math.sin(t*.8+j)*5,640+y,rand()*48+4,1.8,Math.abs(x-450)<100?'#ffc58570':'#ffe7bf30')}
 if(s===0){
 rect(0,691,w,17,ink);rect(0,714,w,6,ink);
 for(let x=-40;x<850;x+=207){rect(x+15,711,38,142,ink);line(x-30,704,x+33,762,ink,12);line(x+95,704,x+33,762,ink,12)}
 for(let x=0;x<900;x+=450){rect(x+87,449,7,244,ink);line(x+88,477,x+168,477,ink,5);line(x+88,514,x+142,477,ink,4)}
 line(0,489,740,489,ink,3);line(0,470,740,470,ink,1)
 for(let j=0;j<9;j++){let x=t*106-2800+j*302;
 box(x,598,295,86,9,'#bfc3ab');rect(x,661,295,18,'#853355');rect(x,682,295,10,ink);for(let u=10;u<280;u+=33){
 if(u==76||u==208){rect(x+u,610,25,68,'#182831');continue}
 rect(x+u,613,26,30,ink);rect(x+u+1,614,23,22,'#fcd085');disc(x+u+9,635,5,'#242029');line(x+u,625,x+u+25,625,ink,1)}}}
}
function show(t,dark=false){
 town(t,1);
 const bulb=(x,y)=>{glow(x,y,41,'#ff9240ad');disc(x,y,5,'#fff0bc')};
 for(let n=0;n<2;n++){for(let i=0;i<22;i++){let x=i*36,y=155+n*70+Math.sin(i*.19+n*.91)*140;line(x,y,x+36,155+n*70+Math.sin((i+1)*.19+n*.91)*140,ink,3);bulb(x,y+9)}}
 for(let a of [45,675]){g.beginPath();g.moveTo(a,186);g.lineTo(214+Math.cos(t*.7+a)*230,732);g.lineTo(501+Math.cos(t*.7+a)*230,732);g.fillStyle='#ffe0ad45';g.fill();glow(a,186,96,'#ffdd8fa6')}
 rect(0,405,720,218,ink);rect(0,423,720,182,'#602831');for(let i=0;i<21;i++){bulb(36*i,416);bulb(36*i,612)}
 if(!dark){mono('ONE NIGHT ONLY',360,479);ser('Daksh Raizada',360,553,61)}else{rect(0,0,720,850,'#080d1a9f');rect(0,415,720,196,'#190f17');mono('JUHU   /   SHAADI KI RAAT',360,473);ser('Qatl',360,566,89)}
 for(let i=0;i<25;i++){let x=i*33,y=680+rand()*81;disc(x,y,23,ink);box(x-46,y+21,92,200,30,ink);if(i%4==0){line(x,y+65,x+35,y-30,ink,13);box(x+12,y-50,48,29,5,ink);rect(x+17,y-46,37,19,'#e5ac78')}}
}
function screen(y){box(121,y,478,690,62,'#c48d5e');box(124,y+2,472,690,61,'#051217');box(135,y+10,450,664,48,grad(y,y+637,'#19393f','#09232a'));box(291,y+23,138,21,13,ink)}
function file(y,name,sub,c){box(69,y,582,112,15,'#071a20');rect(69,y+7,6,98,c);txt(name,97,y+48,'700 34px plain',white,'left');txt(sub,97,y+87,'26px plain',c,'left')}
const slides=[
[0,'JUHU    /    22 FEB 2028','Shaadi mein qatl hua hai.\nStage ke peechhe ek aadmi gir gaya.\nSaamne log taaliyaan baja rahe hain.'],
[8,'USI DIN    /    DADAR','Ab us subah par lauto. Chhe baje ki\nlocal guzarti hai. Ek khidki ka kaanch\nhilta hai. Ek phone do baar bajta hai.'],
[16,'MYSA SAHAY    /    VAKIL','Yeh Mysa ka phone hai. Mumbai ke\nfilm sitaaron ko jab court jaana padta\nhai, aksar unke saath Mysa hoti hai.'],
[25,'AAJ KA SHOW    /    JUHU','Uska client hai film star Daksh Raizada.\nAaj raat saadhe nau baje Juhu ki\nek shaadi mein uska show hai.'],
[33,'SUBAH    /    06.00','Ek anjaan number ne Mysa ko\nek group mein joda hai. Uska naam\nadaalat ke ek kamre ka hai.'],
[42,'PEHLA SAWAAL','Chhe linein. Har line par ek tareekh.\nDaksh ke saamne aaj ki tareekh\nkyun likhi hai?'],
[50,'TUMHARA KAAM','Baari baari se teen phone tumhare\nhaath mein aayenge. Jiska phone hai,\nuski taraf se tum faisla loge.'],
[59,'JAANCH KAISE KAROGE?','Chat padho. Tasveer ya kaagaz par\ntap karke dekho. Qatl ka suraag kis\nbaat mein hai, khud pehchaano.'],
[67,'PEHLA FAISLA    /    MYSA','Ab Mysa ka phone tumhare paas hai.\nList padho. Phir chuno ki Mysa\ngroup mein kya karegi.']
];
function frame(T){
 const n=slides.findLastIndex(a=>a[0]<=T),[start,label,cap]=slides[n],d=(slides[n+1]?.[0]||75)-start,t=T-start,p=t/d;
 seed=447;rect(0,0,w,h,ink);g.save();g.beginPath();g.rect(0,0,720,870);g.clip();
 if(n==0)show(t,true);if(n===1)town(t)
 if(n===2){let b=(972+52*p)/pic.height;g.drawImage(pic,372-pic.width*b*.625,-29,pic.width*b,pic.height*b)}
 if(n==3)show(t);
 if(n==4){glow(475,410,515,'#245859');g.translate(0,22*(1-p));screen(161);ser('06:00',360,385,107);mono('TUESDAY   /   22 FEB',360,433,accent);g.translate(0,24*(1-cl(t-1)));if(t>1)file(501,'Court Room 6','Aapko joda gaya',gold)}
 if(n==5){town(t,1);rect(0,0,720,900,'#091416cf');g.translate(0,19*(1-p));screen(167);ser('Court Room 6',360,305,45);mono('ROZNAMA',360,361);for(let j=0;j<6;j++){let y=414+j*61;txt('0'+(j+1),171,y,'21px press',gold,'left');if(j==0)txt('Daksh Raizada   22 Feb',223,y,'700 28px plain',white,'left');else{rect(222,y-11,110+(j*73)%94,5,'#67939288');rect(460,y-11,69,5,'#67939288')}}}
 if(n==6){town(1,1);rect(0,0,720,858,'#051820aa');for(let j=0;j<3;j++){g.save();g.globalAlpha=cl((t-j*1.35)*2);file(284+j*146+(1-g.globalAlpha)*38,['Mysa Sahay','Abhishek','Vikrant Kadam'][j],['Vakil    /    Dadar','Jaanch aur film editing    /    Andheri','Police inspector    /    Unit 9'][j],[gold,accent,'#ff987d'][j]);g.restore()}}
 if(n==7){
 glow(430,390,472,'#8a514398');for(let j=0;j<3;j++){g.save();g.translate(360+Math.sin(j*7.2)*44,475);g.rotate((j-1)*(.18+p*.09));rect(-190,-229,380,465,['#b7885a','#ccae82','#eadabd'][j]);if(j==2){txt('Kaagaz',0,-150,'700 53px ink',ink);for(let i=0;i<7;i++)rect(-152,-94+i*27,160+rand()*120,5,'#624a3685');line(-150,119,152,119,'#774e3f');txt('Nishaan lagaao',0,182,'26px press','#894026')}g.restore()}
 }if(n==8){town(t,1);rect(0,0,w,870,'#06171c9f');glow(360,490,270,'#e6984933');ser('Tareekh',360,499,126);txt('तारीख़',360,598,'700 64px title',gold)}
 g.restore();rect(0,0,w,206,grad(0,206,'#06171cbe','#06171c00'));rect(0,651,w,250,grad(651,901,'#06171c00',ink));
 seed=193;for(let i=0;i<92;i++){const x=(rand()*w+T*(.6+rand()))%w,y=(rand()*900+900-T*(1+rand()*2))%900;disc(x,y,rand()*1.85,'#ffdf9f55')}
 mono('T A R E E K H',164,74,white);mono('0'+(n+1)+'   /   09',580,74,white);
 line(55,845,665,845,'#385155',1);line(55,845,55+610*T/75,845,gold,3);disc(55+610*T/75,845,4,gold);
 g.save();g.globalAlpha=cl(t*3);mono(label,360,906,gold);cap.split('\n').forEach((s,i)=>txt(s,360,982+53*i,'37px plain',white,'center',633));g.restore();
 rect(0,0,w,h,'rgba(2,12,17,'+(1-Math.min(cl(t/.35),cl((d-t)/(n===8?1:.42))))+')');
 return canvas.toBuffer('image/jpeg',94);
}
fs.mkdirSync('frames',{recursive:true});
const frames=process.argv.includes('--full')?Array.from({length:1800},(_,i)=>i):[4,11,20,30,37,46,55,64,70].map(t=>24*t);
for(const i of frames)fs.writeFileSync('frames/'+String(i).padStart(4,'0')+'.jpg',frame(i/24));
})().catch(e=>{console.error(e);process.exitCode=1})

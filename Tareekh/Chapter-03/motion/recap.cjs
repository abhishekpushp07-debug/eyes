const {createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),fs=require('fs');
process.chdir(__dirname);
for(const [k,v] of Object.entries({reader:'D',heading:'H',mono:'P'}))GlobalFonts.register(fs.readFileSync('../assets/'+k+'.ttf'),v);
const shots=[
['JUHU    /    22 FEB','Taaliyaan','Film star Daksh Raizada ki maut hui.\nParde ke paar taaliyaan bajti rahin.'],
['COURT ROOM 6    /    23 FEB','Chhe naam','Is group mein har naam ke aage\nek tareekh hai. Pehli Daksh ki thi.'],
['DADAR    /    23.40','Ek sawaal','Mahim mein jiski jaan gayi, uski\npatni ka naam Mysa ko yaad nahi aaya.'],
['PAPA    /    23.42','Baarah saal','Group mein kisi ne Mysa ki woh line\nlikh di jo usne Papa ko bheji thi.'],
['24 FEB    /    07.00','Tum Mysa ho','Raat ko phone se sign out kiya tha.\nPhilo ka jawaab kisne padha?']
];
const c=createCanvas(720,1280),g=c.getContext('2d'),cl=x=>Math.min(1,Math.max(0,x));
function draw(s,y,f,col='#fff2e4',x=58){g.fillStyle=col;g.font=f;g.fillText(s,x,y,602)}
const stamp=t=>'00:00:'+String(t).padStart(2,'0')+'.000';
fs.writeFileSync('recap.vtt','WEBVTT\n\n'+shots.map(([a,b,s],i)=>stamp(i*6)+' --> '+stamp(i*6+6)+'\n'+a+' · '+b+'\n'+s).join('\n\n')+'\n');
(async()=>{
const pic=await loadImage('../assets/cover.png');fs.mkdirSync('frames',{recursive:true});
for(let f=0;f<720;f++){
 const t=f/24,k=Math.floor(t/6),l=t%6;
 g.fillStyle='#0a1b24';g.fillRect(0,0,720,1280);
 g.drawImage(pic,-517,0,1758,990);
 let grad=g.createLinearGradient(0,0,0,1000);grad.addColorStop(0,'#07161fdb');grad.addColorStop(.34,'#09151f08');grad.addColorStop(.61,'#07161fa0');grad.addColorStop(1,'#091b24');g.fillStyle=grad;g.fillRect(0,0,720,1000);
 draw('T A R E E K H     /     0 3',95,'26px P');
 const gold='#ffce92';g.lineWidth=2;g.strokeStyle=gold;
 let w=190+106*cl(l/1.25);for(const x of [-1,1])for(const y of [-1,1]){g.beginPath();g.moveTo(360+x*(w-42),394+y*181);g.lineTo(360+x*w,394+y*181);g.lineTo(360+x*w,394+y*137);g.stroke()}
 g.save();g.globalAlpha=cl(l*4)*cl((6-l)*4);let [a,b,s]=shots[k];
 if(k>0){g.fillStyle='#11242cec';g.beginPath();g.roundRect(54,641,612,119,22);g.fill();
 draw(['','22 FEB    DAKSH RAIZADA','~Khata   •   Naam likhein.','“Aaj maine kuch poochha hi nahi.”','Philo    •    Diary'][k],712,k===3?'31px D':'33px P',gold,86)}
 draw(a,852,'24px P',gold);draw(b,949,'700 72px H');s.split('\n').forEach((v,i)=>draw(v,1040+i*52,'34px D'));
 g.restore();for(let i=0;i<5;i++){g.fillStyle='#334751';g.fillRect(57+i*123,1198,111,4);g.fillStyle=gold;g.fillRect(57+i*123,1198,111*cl((t-i*6)/6),4)}
 fs.writeFileSync('frames/'+String(f).padStart(4,'0')+'.jpg',c.toBuffer('image/jpeg',92))
}
})().catch(e=>{console.error(e);process.exitCode=1})

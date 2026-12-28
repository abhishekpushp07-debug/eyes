const {createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),fs=require('fs');
process.chdir(__dirname);
for(const [k,v] of Object.entries({reader:'D',heading:'H',mono:'P'}))GlobalFonts.register(fs.readFileSync('../assets/'+k+'.ttf'),v);
const shots=[
['JUHU    /    22 FEB','Pehla naam','Shaadi ka gaana chalta raha.\nParde ke peechhe Daksh ki maut hui.'],
['COURT ROOM 6    /    23 FEB','Agli tareekh','Chhe naam ki list. Doosra naam\nKunal Sethi. Aaj uska show hai.'],
['SEWRI    /    24 FEB','Naya manch','Police ne puraana stage utarwa diya.\nKunal ko phir bhi darr lag raha hai.'],
['MAHIM    /    23.49','Kunal ka pin','Yahin uski gaadi ruki thi. Us case\nmein tumne use bari karwaaya tha.'],
['25 FEB    /    00.02','Tum Mysa ho','Kunal ko dhoondho. Uska voice note\nsuno. Woh yahaan kyun lauta hai?']
];
const c=createCanvas(720,1280),g=c.getContext('2d'),cl=x=>Math.min(1,Math.max(0,x));
function draw(s,y,f,col='#fff2e4',x=56){g.fillStyle=col;g.font=f;g.fillText(s,x,y,607)}
const stamp=t=>'00:00:'+String(t).padStart(2,'0')+'.000';
fs.writeFileSync('recap.vtt','WEBVTT\n\n'+shots.map(([a,b,s],i)=>stamp(i*6)+' --> '+stamp(i*6+6)+'\n'+a+' · '+b+'\n'+s).join('\n\n')+'\n');
(async()=>{
const pic=await loadImage('../assets/cover.png');fs.mkdirSync('frames',{recursive:true});
const w=940*pic.width/pic.height;
for(let f=0;f<720;f++){
 const t=f/24,k=Math.floor(t/6),l=t%6;
 g.fillStyle='#08171d';g.fillRect(0,0,720,1280);
 g.drawImage(pic,360-w*.63,0,w,940);
 let grad=g.createLinearGradient(0,0,0,941);grad.addColorStop(0,'#031015ee');grad.addColorStop(.28,'#05161c11');grad.addColorStop(.59,'#05161c33');grad.addColorStop(1,'#08171d');g.fillStyle=grad;g.fillRect(0,0,720,941);
 draw('T A R E E K H     /     0 4',92,'25px P');
 const gold='#ffce92';g.save();g.globalAlpha=cl(l*3)*cl((6-l)*3);let [a,b,s]=shots[k];
 if(k===3){g.fillStyle='#0b272eef';g.beginPath();g.roundRect(52,620,600,120,21);g.fill();draw('Kunal    aa ja. akeli.',694,'35px D',gold,88)}
 draw(a,833,'24px P',gold);draw(b,928,'700 73px H');s.split('\n').forEach((v,i)=>draw(v,1020+i*52,'34px D'));
 g.restore();
 for(let i=0;i<5;i++){g.fillStyle='#335156';g.fillRect(57+i*123,1190,111,4);g.fillStyle=gold;g.fillRect(57+i*123,1190,111*cl((t-i*6)/6),4)}
 fs.writeFileSync('frames/'+String(f).padStart(4,'0')+'.jpg',c.toBuffer('image/jpeg',91))
}
})().catch(e=>{console.error(e);process.exitCode=1})

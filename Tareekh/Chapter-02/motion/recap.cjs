const {createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),fs=require('fs');
process.chdir(__dirname);
for (const [k,v] of Object.entries({reader:'D',heading:'H',mono:'P'})) GlobalFonts.register(fs.readFileSync('../assets/'+k+'.ttf'),v);
const shots=[
[0,'JUHU    /    22 FEBRUARY','Kal raat','Daksh Raizada ke liye taaliyaan bajin.\nWoh stage tak nahi pahuncha.'],
[6,'MYSA SAHAY    /    DAKSH R.','20.41','Uski vakeel Mysa ne uske liye\nek message likha. Phir mita diya.'],
[12,'COURT ROOM 6    /    22.28','Bheja nahi tha.','Phir bhi kisi ne poora message\ngroup mein daal diya.'],
[18,'INSPECTOR KADAM    /    22.29','Teen lafz','Kadam ke phone par usi line ka\naakhri hissa aaya. Anjaan number se.'],
[24,'23 FEBRUARY    /    06.35','Tumhaari baari','Tum Inspector Kadam ho.\nPehla phone kisko karoge?']
];
const c=createCanvas(720,1280),g=c.getContext('2d'),cl=n=>Math.max(0,Math.min(1,n));
const draw=(t,x,y,font,color='#ffeed4',align='center')=>{g.fillStyle=color;g.font=font;g.textAlign=align;g.fillText(t,x,y,645)},rect=(x,y,w,h,c)=>{g.fillStyle=c;g.fillRect(x,y,w,h)},gold='#f4bd70';
const stamp=t=>'00:00:'+String(t).padStart(2,'0')+'.000';
fs.writeFileSync('recap.vtt','WEBVTT\n\n'+shots.map(([t,a,b,s])=>stamp(t)+' --> '+stamp(t+6)+'\n'+a+' · '+b+'\n'+s).join('\n\n')+'\n');
(async()=>{
 const pic=await loadImage('../assets/cover.png');
 fs.mkdirSync('frames',{recursive:true});
 for(let f=0;f<720;f++){
  const T=f/24,k=Math.floor(T/6),l=T-k*6,[_,a,b,s]=shots[k];
  const ink='#071c21';
  rect(0,0,720,1280,ink);g.drawImage(pic,-815,0,1580,889);
  const grad=g.createLinearGradient(0,0,0,900);
  grad.addColorStop(0,'#05151ce0');grad.addColorStop(.3,'#071c2116');grad.addColorStop(.5,'#071c2111');grad.addColorStop(1,ink);
  rect(0,0,720,900,grad);draw('T A R E E K H',56,79,'22px P',gold,'left');draw('02   /   TEEN NIYAM',663,79,'21px P','#ffe9c3','right');
  if(k>0&&k<4){
   g.save();g.globalAlpha=cl(l*2)*cl((6-l)*2)
   const x=66,y=463+25*(1-cl(l*1.75));g.fillStyle='#092125f8';g.beginPath();g.roundRect(x,y,588,173,18);g.fill();
   draw(['','DAKSH R.    /    DRAFT','~KHATA    /    GROUP','UNKNOWN    /    FORWARDED'][k],105,y+52,'21px P',gold,'left')
   let line=['','Mera kya hoga','…mera kya hoga','Mera kya hoga.'][k];
   if(k===1)line='mera kya hoga'.slice(0,Math.floor(13*cl((l-.5)*.7)*cl((4.8-l)*1.12)))+(l<4.8?'│':'');
   draw(line,105,y+122,'43px D','#fff5e6','left');g.restore()
  }
  g.save();g.globalAlpha=cl(l*3)*cl((6-l)*3);
  draw(a,360,849,'24px P',gold);draw(b,360,958,'700 71px H');
  s.split('\n').forEach((t,i)=>draw(t,360,1052+53*i,'36px D'));g.restore();
  for(let j=0;j<5;j++){rect(54+j*124,1200,112,3,'#2d4849');rect(54+j*124,1200,112*cl((T-6*j)/6),3,gold)}
  if(f>=696)rect(0,0,720,1280,'rgba(7,28,33,'+((f-696)/24)+')');
  fs.writeFileSync('frames/'+String(f).padStart(4,'0')+'.jpg',c.toBuffer('image/jpeg',94));
 }
})().catch(e=>{console.error(e);process.exitCode=1})

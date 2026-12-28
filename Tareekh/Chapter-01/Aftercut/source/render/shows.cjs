const {createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),{spawn}=require('child_process'),{once}=require('events')
const W=1280,H=720,F=24,D=9,c=createCanvas(W,H),g=c.getContext('2d')
GlobalFonts.registerFromPath('fonts/mono.ttf','M')
const line=(t,x,y,s,k='#ffdeb1')=>{g.font=s+'px M';g.fillStyle=k;g.fillText(t,x,y)}
const shots=['DUBAI   2019','JAIPUR  2023','PUNE    2026']
async function start(){
 const imgs=await Promise.all(['show','slider','end'].flatMap(k=>shots.map((_,j)=>loadImage('render/'+k+j+'.webp'))))
 const f=spawn('ffmpeg',['-loglevel','error','-y','-f','rawvideo','-pixel_format','rgba','-video_size','1280x720','-framerate','24','-i','-','-pix_fmt','yuv420p','-c:v','libx264','-threads','4','-crf','18','-movflags','+faststart','movies/shows.mp4'],{stdio:['pipe','inherit','inherit']})
 const exit=once(f,'close')
 for(let n=0;n<D*F;n++){
  const t=n/F
  g.fillStyle='#080e12';g.fillRect(0,0,W,H)
  line('A  /  MATCH CUT',30,54,29);line('00:0'+Math.floor(t)+':'+String(n%24).padStart(2,'0'),1100,54,26)
  for(let j=0;j<3;j++){
   const x=18+j*418,i=t<2.25?j:(t<6.5?j+3:j+6),im=imgs[i],w=im.height*.89
   g.drawImage(im,(im.width-w)*.5,0,w,im.height,x,91,407,455)
   if(t>3&&t<6.5){
    g.fillStyle='#06111bf0';g.fillRect(x+188,221,206,306)
    for(let q=0;q<4;q++){
     const a=x+212+q*47;line('0'+(q+1),a-14,256,24)
     g.fillStyle='#72807e';g.fillRect(a,275,4,215)
     const dy=q?0:180*Math.min(1,Math.max(0,(t-3.85-j*.25)/1.2))
     g.fillStyle=q?'#aba69e':'#ffd688';g.fillRect(a-15,470-dy,34,29)
     g.fillStyle='#161e20';g.fillRect(a-15,482-dy,34,4)
    }
   }
   if(t>=6.5){g.fillStyle='rgba(255,209,140,'+Math.exp(-8*(t-6.5))+')';g.fillRect(x,91,407,455)}
   line(shots[j],x+10,600,32,'#fff4e1')
  }
  for(let a=24;a<1260;a+=10){g.fillStyle=a<24+1230*t/D?'#ffcb7a':'#465155';g.fillRect(a,663-13*Math.sin(a*337),5,26+19*Math.sin(a*337))}
  if(!f.stdin.write(Buffer.from(c.data())))await once(f.stdin,'drain')
 }
 f.stdin.end();if((await exit)[0])throw Error('encode failed')
}
start()

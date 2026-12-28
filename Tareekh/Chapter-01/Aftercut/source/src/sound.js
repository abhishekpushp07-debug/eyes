// Beds continue across scenes. Pausing or leaving a spoken scene cuts its line.
;(()=>{
 const tracks=DATA.audio
 const bed=new Audio(tracks.theme),room=new Audio(tracks.crowd)
 bed.loop=room.loop=true
 const voices=['frames','edit','argument','mother','papa','dawn','orders','voice','chat']
 const line=new Audio()
 let mode,view,voId,started=false
 function play(el){if(el.paused)el.play().catch(()=>{})}
 function reset(){line.pause(); voId=null; started=false}
 function volume(){
    bed.volume=voId && !line.paused ? .29:.75
    room.volume=line.paused ? .95:.31
 }
 line.onplay=line.onpause=line.onended=volume
 window.syncWorld=()=>{
   if(!view||window.filmActive||document.hidden||mode!=='on'){
     bed.pause();room.pause();line.pause();return
   }
   if(view.mood==='quiet')bed.pause();else play(bed)
   if(view.mood==='crowd')play(room);else room.pause()
   if(voices.includes(view.id)){
      if(voId!==view.id){voId=view.id;line.src=tracks[voId];started=false}
      if(!started||!line.ended){play(line);started=true}
   }
   volume()
 }
 window.hasVoice=id=>voices.includes(id)
 window.replayVo=()=>{if(voId){line.currentTime=0;play(line)}}
 window.soundtrack=(m,v)=>{
    if(v.id!==view?.id)reset()
    view=v;mode=m
    window.syncWorld()
 }
 document.addEventListener('visibilitychange',window.syncWorld)
})()

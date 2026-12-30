// Pointing: one answer, one thing, one touch. The studio says the words, and nothing is written before a yes.
let pen=null,aim=null,things=[],film=0
const kinds={
  talk:{of:'Messages',list:table=>table.talks.map((it,index)=>({id:''+index,name:it.place,it})),show:it=>chat(it)},
  picture:{of:'Pictures',list:table=>table.pictures.map(it=>({id:it.id,name:it.id,it,gone:!it.ready})),show:it=>picture(it)},
  film:{of:'Clips',list:table=>table.films.map(it=>({id:it.id,name:it.id,it})),show:it=>clip(it)},
  paper:{of:'Papers',list:table=>table.papers.map(it=>({id:it.id,name:it.name,it})),show:it=>sheet(it)}
}
const chosen=()=>pen.options.find(it=>it.line===aim.line)
const thing=()=>things.find(it=>it.key===at('thing').value)

function point(view){
  pen=view
  at('undo').hidden=!pen.undo
  at('aim').hidden=!pen.table
  at('open').hidden=at('waiting').hidden=!pen.waiting.length
  say(at('open'),'Nothing to touch yet · '+pen.waiting.length)
  fill('waiting',pen.waiting.map(it=>({text:it.text,mark:''+it.line,look:'SEEN'})),index=>{
    aim={line:pen.waiting[index].line}
    send('go/'+(pen.waiting[index].question-1))
  })
  if(aim&&!pen.options.some(it=>it.line===aim.line))aim=null
  at('phone').hidden=!!aim
  at('point').hidden=!aim
  if(!aim)return
  fill('options',pen.options.map(it=>({text:it.text,mark:it.words.length?'●':'○',look:it.line===aim.line?'NOW':'SEEN'})),index=>choose(pen.options[index].line))
  pen.options.forEach((it,index)=>{
    const item=at('options').children[index]
    if(!item.children[2])item.append(part('em'))
    say(item.children[2],it.words.join(' + '))
  })
  if(aim.fresh!==aim.line)begin()
  at('also').hidden=!chosen().words.length
  const old=aim.stage
  lay()
  if(old===aim.stage&&aim.paint)aim.paint()
  drafted()
}

/** Begins with another one of the answers. */
function begin(){
  aim.fresh=aim.line
  aim.on=aim.laid=null
  at('name').value=chosen().text
  at('beside').checked=false
}
function choose(line){
  if(pen.draft)send('drop')
  aim.line=line
  point(pen)
}

/** Shows what the answer has already, or else what was on the table last. A thing that is shown already stays as it is. */
function lay(){
  things=Object.entries(kinds).flatMap(([kind,it])=>it.list(pen.table).map(one=>({...one,kind,key:kind+' '+one.id})))
  const list=at('thing'),names=JSON.stringify(things.map(it=>[it.key,it.name,it.gone]))
  if(list.dataset.names!==names){
    const kept=list.value
    list.replaceChildren(...Object.entries(kinds).flatMap(([kind,it])=>{
      const group=part('optgroup')
      group.label=it.of
      group.append(...things.filter(one=>one.kind===kind).map(one=>{
        const made=part('option',one.gone?one.name+' · its file is missing':one.name)
        made.value=one.key
        made.disabled=!!one.gone
        return made
      }))
      return group.children.length?[group]:[]
    }))
    list.dataset.names=names
    if(things.some(it=>it.key===kept))list.value=kept
  }
  if(!aim.laid){
    aim.laid=true
    const has=things.find(it=>!it.gone&&chosen().words.some(words=>words.includes('('+it.id+',')))
    if(has)list.value=has.key
  }
  if(aim.stage===list.value)return
  aim.stage=list.value
  aim.paint=null
  const it=thing()
  at('naming').hidden=it?.kind!=='picture'
  at('stage').replaceChildren(...it?[kinds[it.kind].show(it.it)]:[])
}

/** What the studio says to the last touch: the words it would write, or why not, at the very place. */
function drafted(){
  document.querySelector('.refusal')?.remove()
  const draft=pen.draft
  at('draft').hidden=!draft||!!draft.refusal
  if(!draft)return
  say(at('words'),draft.words.join(' + '))
  if(draft.refusal&&aim.refuse){
    const tag=part('p',draft.refusal)
    tag.className='refusal'
    tag.setAttribute('role','alert')
    aim.refuse(tag)
  }
}
function touch(on,refuse){
  Object.assign(aim,{on,refuse})
  send('point',{answer:aim.line,on,beside:at('beside').checked})
}
const again=()=>aim.on&&touch(aim.on,aim.refuse)

function chat(it){
  const made=part('div')
  made.className='chat'
  made.append(...it.rows.map(row))
  it.rows.forEach((one,index)=>one.line&&(made.children[index].dataset.line=one.line))
  return reading(made,(line,words)=>({type:'line',line,words}))
}
function sheet(it){
  const made=part('div')
  made.className='sheet'
  made.append(...it.lines.map((words,index)=>{
    const line=part('p')
    line.append(part('small',''+(index+1)),part('span',words))
    line.dataset.line=index+1
    return line
  }))
  return reading(made,(line,words)=>({type:'paper',paper:it.id,line,words}))
}
/** A click means the whole line, marked words mean only these. */
function reading(made,on){
  const home=node=>(node.nodeType===1?node:node.parentElement).closest('[data-line]')
  made.querySelectorAll('[data-line]').forEach(line=>line.tabIndex=0)
  made.onclick=made.onkeydown=event=>{
    if(event.type==='keydown'&&event.key!=='Enter')return
    const marked=getSelection(),words=event.type==='click'?marked.toString().trim():''
    const line=words?home(marked.anchorNode):event.target.closest('[data-line]')
    if(!line)return
    const same=!words||home(marked.focusNode)===line
    touch(on(+line.dataset.line,same&&words||null),tag=>line.after(tag))
  }
  return made
}

/** One polygon more in a drawing. */
const line=(marks,corners,looks)=>{
  const made=document.createElementNS(marks.namespaceURI,'polygon')
  made.setAttribute('points',outline(corners))
  made.setAttribute('class',looks)
  marks.append(made)
}
/** Parts of the picture on the page become hundredths in the drawing. */
const outline=corners=>corners.map(([x,y])=>x*100+','+y*100).join(' ')
const box=([left,top],[right,bottom])=>[[left,top],[right,top],[right,bottom],[left,bottom]]
const corners=spot=>{
  const [left,top,wide,high]=spot.coords
  if(spot.shape==='rect')return box([left,top],[left+wide,top+high])
  return spot.coords.flatMap((x,index)=>index%2?[]:[[x,spot.coords[index+1]]])
}
function picture(it){
  const made=part('div'),image=part('img'),marks=at('marks').content.firstElementChild.cloneNode()
  made.className='picture'
  image.src='media/'+encodeURIComponent(it.id)
  image.alt=it.about
  image.draggable=false
  made.append(image,marks)
  let drawn=null,down=false
  const where=event=>{
    const edge=made.getBoundingClientRect()
    return [(event.clientX-edge.left)/edge.width,(event.clientY-edge.top)/edge.height].map(part=>Math.min(1,Math.max(0,part)))
  }
  const far=()=>Math.max(...drawn.map(([x,y])=>Math.max(Math.abs(x-drawn[0][0]),Math.abs(y-drawn[0][1]))))
  const hand=()=>at('outline').checked?drawn:[drawn[0],drawn.at(-1)]
  const pin=(element,spot)=>{
    element.style.left=Math.min(...spot.map(it=>it[0]))*100+'%'
    element.style.top=Math.max(...spot.map(it=>it[1]))*100+'%'
  }
  const paint=()=>{
    const spots=pen.table.pictures.find(one=>one.id===it.id)?.spots||[]
    const refused=!!pen.draft?.refusal
    made.querySelectorAll('i').forEach(name=>name.remove())
    marks.replaceChildren()
    for(const spot of spots){
      line(marks,corners(spot),'spot'+(spot.fresh?' fresh':''))
      const name=part('i',spot.name)
      name.style.left=corners(spot)[0][0]*100+'%'
      name.style.top=corners(spot)[0][1]*100+'%'
      made.append(name)
    }
    if(drawn&&(down||refused&&aim.on?.picture===it.id)){
      line(marks,at('outline').checked?drawn:box(...hand()),'spot drawn'+(down?'':' no'))
    }
  }
  made.onpointercancel=()=>down=false
  made.onpointerdown=event=>{
    if(event.button)return
    made.setPointerCapture(event.pointerId)
    down=true
    drawn=[where(event)]
  }
  made.onpointermove=event=>{
    if(!down)return
    drawn.push(where(event))
    paint()
  }
  made.onpointerup=event=>{
    if(!down)return
    down=false
    drawn.push(where(event))
    const refuse=tag=>{
      pin(tag,drawn)
      made.append(tag)
    }
    if(far()>.01){
      touch({type:'place',picture:it.id,corners:hand(),name:at('name').value},refuse)
      return
    }
    // A tap on a place that is marked already takes it as it stands.
    const hit=[...marks.children].findIndex(one=>one.isPointInFill(Object.assign(marks.createSVGPoint(),{x:drawn[0][0]*100,y:drawn[0][1]*100})))
    const spot=pen.table.pictures.find(one=>one.id===it.id)?.spots.filter(one=>!one.fresh)[hit]
    if(spot)touch({type:'place',picture:it.id,corners:[],name:spot.name},refuse)
  }
  aim.paint=paint
  paint()
  return made
}

function clip(it){
  const made=part('div'),video=part('video'),line=part('input'),said=part('output'),controls=part('div')
  let from=null
  const now=()=>Math.min(it.frames-1,Math.floor(video.currentTime*it.fps+.001))
  const tell=()=>{
    line.value=now()
    line.setAttribute('aria-valuetext','Frame '+now())
    say(said,'Frame '+now()+' of '+it.frames+(from===null?'':' · from frame '+from))
  }
  const go=frame=>{
    video.pause()
    video.currentTime=(Math.min(it.frames-1,Math.max(0,frame))+.5)/it.fps
  }
  const mark=(from,to)=>touch({type:'film',clip:it.id,from,to},tag=>controls.after(tag))
  const act=(words,name,hand)=>{
    const button=part('button',words)
    button.className='act quiet'
    button.setAttribute('aria-label',name)
    button.onclick=()=>[hand(),tell()]
    return button
  }
  const run=()=>{
    tell()
    if(!video.paused)requestAnimationFrame(run)
  }
  video.muted=video.playsInline=true
  video.onseeked=video.onloadeddata=tell
  video.onplay=run
  video.onclick=()=>video.paused?video.play():video.pause()
  video.onerror=()=>say(said,'This browser cannot play the clip')
  line.type='range'
  line.min=0
  line.max=it.frames-1
  line.oninput=()=>go(+line.value)
  controls.className='film'
  controls.append(line,said,
    act('◀','One frame back',()=>go(now()-1)),
    act('Play or stop','Play or stop',()=>video.onclick()),
    act('▶','One frame on',()=>go(now()+1)),
    act('This moment','This moment',()=>mark(now(),now())),
    act('From here','From here',()=>from=now()),
    act('To here','To here',()=>mark(from??now(),now())))
  made.append(video,controls)
  if(!it.frames){
    controls.replaceChildren(part('span','This clip has no steady number of frames in a second. Export it again'))
    return made
  }
  // The clip is fetched whole, so that every frame can be reached at once.
  if(film)URL.revokeObjectURL(film)
  fetch('media/'+encodeURIComponent(it.id)).then(reply=>reply.blob()).then(whole=>video.src=film=URL.createObjectURL(whole))
  return made
}

function leave(){
  if(pen.draft)send('drop')
  aim=null
  point(pen)
}
at('aim').onclick=()=>{
  aim={line:(pen.options.find(it=>!it.words.length)||pen.options[0]).line}
  point(pen)
}
at('close').onclick=leave
at('thing').onchange=()=>{
  if(pen.draft)send('drop')
  aim.on=null
  lay()
}
at('beside').onchange=again
at('name').onchange=()=>{
  if(!aim.on?.corners?.length)return
  aim.on.name=at('name').value
  again()
}
at('write').onclick=()=>send('write')
at('drop').onclick=()=>send('drop')
at('undo').onclick=()=>send('undo')

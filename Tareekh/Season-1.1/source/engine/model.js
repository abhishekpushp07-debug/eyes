// Story model. Runs in the browser and in the checker: no DOM here.
(root => {
  'use strict'
  const TK = root.TAREEKH = {chapters:{}, plays:{}, arts:{}, people:[], lang:'hi'}
  const S = (id,o) => ({id,...o})
  const A = (label,goto,o = {}) => ({label,goto,...o})
  const H = (x,y,label,goto,o = {}) => ({x,y,label,goto,spot:true,...o})
  TK.chapter = (n,make) => {
    const c = make({S,A,H})
    c.n = n
    c.map = new Map(c.scenes.map(s => [s.id,s]))
    c.first = c.scenes[0].id
    TK.chapters[n] = c
  }
  // Version 1.1 of a chapter: chapters/cNN/plus.js changes the scenes of story.js. Parts are counted again afterwards.
  TK.plus = (n,make) => {
    const c = TK.chapters[n]; if (!c) return
    const at = id => { const s = c.scenes.find(x => x.id === id); if (!s) throw Error('plus '+n+': no scene '+id); return s }
    const put = (where,after,list) => { const i = c.scenes.findIndex(x => x.id === where); if (i < 0) throw Error('plus '+n+': no scene '+where); c.scenes.splice(i+after,0,...list) }
    const every = (s,k) => [s,...s.variants || []].flatMap(v => [].concat(v[k] || []))
    const act = (id,key) => { const l = [...every(at(id),'actions'),...every(at(id),'spots'),...every(at(id),'win')].filter(a => typeof key === 'string' ? TK.key(a).includes(key) || (a.label?.[1] || '').includes(key) : key == null || key(a)); if (!l.length) throw Error('plus '+n+': no move '+key+' in '+id); return l }
    const addSet = (a,x) => { a.set = [...TK.list(a.set),...TK.list(x)] }
    const quiet = (...ids) => ids.forEach(id => every(at(id),'win').forEach(w => { w.quiet = true }))
    // every road that went to one scene now goes to another
    const turn = (from,to,only) => c.scenes.forEach(s => { if (s.id !== to && (!only || only.includes(s.id))) for (const k of ['actions','spots','win','timer']) every(s,k).forEach(a => { if (a.goto === from) a.goto = to }) })
    make({c,at,act,addSet,quiet,turn,every,S,A,H,before:(id,...l) => put(id,0,l),after:(id,...l) => put(id,1,l),first:id => { const i = c.scenes.findIndex(x => x.id === id); c.scenes.unshift(...c.scenes.splice(i,1)) },drop:(...ids) => { c.scenes = c.scenes.filter(x => !ids.includes(x.id)) },keep:(...k) => { c.keep = [...new Set([...c.keep || [],...k])] },
      // an earlier choice comes back in one line; it is added to whatever line is there already
      echo:(id,cond,hi,en,o = {}) => { at(id); ((TK.echoes ||= {})[n] ||= {})[id] = [...(TK.echoes[n][id] || []).filter(x => x.also),{if:cond,line:[hi,en],also:1,...o},...(TK.echoes[n][id] || []).filter(x => !x.also)] },
      // one line to Papa, chosen from the book in ledger.js
      papa:(id,to,o) => ({id,mood:'quiet',art:{art:'chair',tint:'night'},title:['Papa ko ek line','One line to Papa'],goal:['Aaj raat Papa ko kya likhogi?','What do you write to Papa tonight?'],...o,actions:TK.books.papa[n].map((x,i) => ({label:x.line.map(y => '“'+y+'”'),goto:to,set:[{['papa_'+n]:String(i)}],...(x.if ? {if:x.if} : {})}))}),
      part:(id,to,o) => ({id,part:9,...o,actions:[{label:o.go,goto:to}]})})
    let p = 0; for (const s of c.scenes) if (s.part) s.part = ++p
    c.map = new Map(c.scenes.map(s => [s.id,s])); c.first = c.scenes[0].id
  }
  TK.play = (name,make) => { TK.plays[name] = make }
  TK.art = (name,draw) => { TK.arts[name] = draw }
  // What a player needs to know before a scene: TK.context(4,{rail:['hi','en',{via:{kunal:'call'},src:['hi','en'],eyes:['hi','en'],alt:[['flag','hi','en']]}]})
  TK.contexts = {}
  TK.context = (n,map) => { TK.contexts[n] = map }
  TK.info = n => TK.contexts[n]?.['#'] || {} // opening page, true-or-false lines, moods, memory
  TK.t = pair => Array.isArray(pair) ? pair[TK.lang === 'en' ? 1 : 0] : pair == null ? '' : pair
  TK.test = (cond,flags) => {
    if (cond == null || cond === true) return true
    if (cond === false) return false
    if (typeof cond === 'function') return !!cond(flags)
    if (Array.isArray(cond)) return cond.every(x => TK.test(x,flags))
    if (cond.any) return cond.any.some(x => TK.test(x,flags))
    if (cond.not != null) return !TK.test(cond.not,flags)
    if (cond.min != null) return (flags[cond.flag] || 0) >= cond.min // a bond that has grown: {flag:'bond_ira',min:2}
    if (cond.is != null) return flags[cond.flag] === cond.is // a sealed guess: {flag:'bet_c6',is:'0'}
    return cond[0] === '-' ? !flags[cond.slice(1)] : !!flags[cond]
  }
  TK.visible = (a,flags) => TK.test(a.if,flags) && !(a.unless != null && TK.test(a.unless,flags))
  TK.view = (c,id,flags) => {
    const base = c.map.get(id)
    if (!base) throw Error('No scene '+id+' in chapter '+c.n)
    const v = {...base}
    for (const x of base.variants || []) if (TK.visible(x,flags)) {
      const {if:_,unless:__,...rest} = x
      Object.assign(v,rest)
    }
    for (const echo of TK.echoes?.[c.n]?.[id] || []) { // choices from earlier chapters come back (echoes.js): the first that fits, and every line marked also
      if (!TK.visible(echo,flags)) continue
      const put = list => { const l = [...list]; echo.swap != null ? l.splice(echo.swap,1,echo.line) : l.splice(echo.at ?? l.length,0,echo.line); return l }
      if (['chat','call'].includes(v.play?.type)) v.play = {...v.play,lines:put(v.play.lines)}; else v.text = put(v.text || [])
      if (!echo.also) break
    }
    if (v.book) { const got = TK.wrote(v.book,flags), into = l => { const x = [...l]; x.splice(v.book.at ?? x.length,0,...got); return x }; if (['chat','call'].includes(v.play?.type)) v.play = {...v.play,lines:into(v.play.lines)}; else v.text = into(v.text || []) }
    { const has = l => l?.some(p => (p.t || p)[1]?.includes?.('{')), f = {...flags,lies:v.book ? TK.wrote({name:'led',from:1,to:15,lie:true},flags).length : 0}; if (has(v.text)) v.text = TK.fill(v.text,f); if (['chat','call'].includes(v.play?.type) && has(v.play.lines)) v.play = {...v.play,lines:TK.fill(v.play.lines,f)} }
    const x = TK.contexts[c.n]?.[id]
    if (x) {
      const o = x[2] || {}, alt = (o.alt || []).find(a => TK.test(a[0],flags))
      v.ctx = alt ? [alt[1],alt[2]] : x[0] ? [x[0],x[1]] : null
      for (const k of ['via','src','eyes']) { const y = alt?.[3]?.[k] || o[k]; if (y) v[k] = y }
    }
    return v
  }
  // Numbers and names the player made: "{n_naam} seconds". A whole number is written without a point.
  TK.fill = (x,flags) => typeof x === 'string' ? x.replace(/\{(\w+)\}/g,(m,k) => flags[k] == null ? '0' : String(flags[k])) : Array.isArray(x) ? x.map(y => TK.fill(y,flags)) : x?.t ? {...x,t:TK.fill(x.t,flags)} : x
  // Lines written down in earlier chapters: ~Khata's ledger (led), your lines to Papa (papa). A flag led_3 = "0,2" says which.
  TK.books = {}
  TK.wrote = (b,flags) => { const out = []; for (let n = b.from; n <= b.to; n++) { const page = TK.books[b.name]?.[n], ids = String(flags[b.name+'_'+n] ?? '').split(',').filter(Boolean).map(i => page?.[+i]).filter(x => x && (!b.lie || x.lie)); out.push(...ids.slice(0,b.max || 9).map(x => b.days ? x.line.map(y => TK.books.days[n]+'. '+y) : x.line)) } return b.by ? out.map(x => x.map(y => b.by+y)) : out }
  // What the Ledger writes about tonight
  TK.ledger = (n,flags) => (TK.books.led?.[n] || []).map((x,i) => TK.test(x.if,flags) ? i : -1).filter(i => i >= 0)
  TK.used = (id,a) => id+'/'+TK.key(a)
  TK.key = a => Array.isArray(a.label) ? a.label[0] : a.label
  TK.open = (state,a) => TK.visible(a,state.flags) && !(a.once && state.used.includes(TK.used(state.id,a)))
  TK.list = x => x == null ? [] : Array.isArray(x) ? x : [x]
  // One step of the story. Never changes the state it is given.
  TK.step = (c,state,a,extra) => {
    const flags = {...state.flags}
    for (const set of [a.set,extra?.set]) {
      if (typeof set === 'string') flags[set] = true
      else if (Array.isArray(set)) set.forEach(k => { typeof k === 'string' ? flags[k] = true : Object.assign(flags,k) })
      else if (set) Object.assign(flags,set)
    }
    for (const [who,n] of Object.entries(a.bond || {})) flags['bond_'+who] = (flags['bond_'+who] || 0)+n
    for (const [k,n] of Object.entries(a.add || {})) flags[k] = (+flags[k] || 0)+n // a number the season counts: {n_lies:1}
    const to = a.goto || state.id
    if (!c.map.has(to)) throw Error('Missing scene '+to+' (from '+state.id+')')
    return {
      id:to, flags,
      used:a.once || a.secret ? [...state.used,TK.used(state.id,a)] : state.used,
      choice:TK.key(a), note:TK.list(a.note), say:a.goto ? null : a.say, toast:a.toast,
      part:a.goto ? {} : state.part || {}
    }
  }
  TK.begin = (c,season = {}) => ({id:c.first,flags:{...c.defaults,...season},used:[],note:[],part:{}})
  // What goes from one chapter to the next. groups: only one of each can be true. owner: the chapter that decides it, so its default no longer counts once that chapter is done.
  TK.rules = {
    groups:[['RIG','GATE'],['went','far'],['sleep','awake'],['stay','late'],['yes','delay','no'],['KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT'],['STAY12','LEFT12']],
    owner:{DOCTOR:5,WADHWA_DEAD:7,DIYA:8,EARLY11:11,HUM13:13,LAMP_GONE:14}, always:['bond_','bet_','led_','papa_','pin_','n_']
  }
  TK.start = (c,kept,done) => {
    const season = {}; for (const [k,x] of Object.entries(kept)) if (!(c.sets || []).includes(k)) season[k] = x
    const d = {...c.defaults}
    for (const g of TK.rules.groups) if (g.some(k => season[k])) g.forEach(k => delete d[k])
    for (const k of Object.keys(d)) if (TK.rules.owner[k] && done(TK.rules.owner[k])) delete d[k]
    return {...TK.begin(c),flags:{...d,...season}}
  }
  TK.carry = (c,flags) => ({...TK.kept(c,flags),...(TK.books.led?.[c.n] ? {['led_'+c.n]:TK.ledger(c.n,flags).join(',')} : {})})
  TK.kept = (c,flags) => Object.fromEntries(Object.entries(flags).filter(([k]) => (c.sets || []).includes(k) || (c.keep || []).includes(k) || TK.rules.always.some(p => k.startsWith(p))))
  // Everything the player can do in a scene.
  TK.moves = (c,state) => {
    const v = TK.view(c,state.id,state.flags)
    const out = [...v.spots || [],...v.actions || []].filter(a => TK.open(state,a))
    if (v.win && TK.visible(v.win,state.flags)) out.push(v.win)
    if (v.timer?.goto) out.push({label:['(time)','(time)'],...v.timer})
    return out
  }
  TK.evidence = (c,id) => {
    const m = /^c(\d+)\.(.+)$/.exec(id)
    if (m) return TK.chapters[+m[1]]?.evidence?.[m[2]]
    return c.evidence?.[id]
  }
  TK.speaker = (c,name) => {
    const key = name.split(' · ')[0].trim()
    return [...c?.people || [],...TK.people].find(p => p.names.includes(key))
  }
  TK.person = (c,id) => (c?.people || []).find(p => p.id === id) || TK.people.find(p => p.id === id)
})(typeof window === 'undefined' ? globalThis : window)

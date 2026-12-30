// The points, streak, risk, tea and cards as plain rules: no screen, no clock, no chance. Kotlin has the same file (Score.kt) and both are tested on the same runs.
(root => {
  'use strict'
  const TK = root.TAREEKH, S = TK.score = {}, r10 = x => Math.round(x/10)*10
  S.KIND = {search:'nazar',spot:'nazar',line:'nazar',scrub:'nazar',redact:'nazar',confront:'sawaal',pick:'sawaal',link:'sawaal',match:'sawaal',sort:'sawaal',lock:'sawaal',listen:'sawaal',beat:'waqt',hold:'waqt'}
  S.TAGS = {kadak:['chai'],zidd:['garam'],nazar:['nazar'],sakht:['sawaal'],theek:['waqt'],himmat:['khatra'],adrak:['chai','garam'],gawah:['sawaal','garam'],khoji:['nazar','chai'],ghadi:['waqt','garam'],beema:['khatra','chai'],tijori:['garam','khatra']}
  // Scenes that are never scored: these moments are about a person, not about points.
  S.SILENT = ['13:mute','13:maine','15:t1','15:gate','15:b1','12:chaiH','11:nau','3:ladai','1:proof','2:temple','4:truck','4:home','5:puri','6:d3','6:e3','6:e4','8:ghanti','10:route','12:bachchi','14:panna','15:holi']
  // When each part of the game around the story is first shown: [chapter, part]. One new thing at a time.
  S.FROM = {tea:[1,2],bank:[1,3],tone:[2,1],cool:[2,1],cards:[2,2],shop:[2,9],risk:[3,1],jirah:[4,1]}
  // on(what, chapter, part, the last chapter the player has finished)
  S.on = (what,n,part,reach = 0) => { const a = S.FROM[what]; return reach >= a[0] || n > a[0] || n === a[0] && part >= a[1] }
  S.STARS = [.6,1.5,2.8]
  S.scored = (n,v) => !!(v?.play && v.win && !['chat','call','bet'].includes(v.play.type) && !v.win.quiet && !v.play.quiet && !S.SILENT.includes(n+':'+v.id))
  S.base = n => 90+10*n
  S.total = c => c.scenes.filter(v => S.scored(c.n,v)).length
  S.par = (n,total) => Math.round(total*S.base(n)*1.7/50)*50
  S.stars = (p,par) => { const x = p/par; return x >= S.STARS[2] ? 3 : x >= S.STARS[1] ? 2 : x >= S.STARS[0] ? 1 : 0 }
  S.goal = (p,par) => { const s = S.stars(p,par); return s === 3 ? null : Math.ceil(par*S.STARS[s]) }
  S.fresh = cup => ({pot:0,score:0,m:1,chai:cup,cards:[],trace:[],use:{},wapsi:false,count:0,mem:false,spike:false,cut:false,breaks:{},forgiven:{},big:0})
  S.has = (r,id) => r.cards.includes(id)
  S.held = (r,tag) => r.cards.filter(id => S.TAGS[id].includes(tag)).length
  S.take = (r,id) => { r.cards.push(id); if (id === 'kadak') r.chai += 2 }
  // A puzzle is solved. x = {n, id, type, risk, miss, perfect, cup}. Returns {points, why} and changes the run.
  S.earn = (r,x) => {
    const own = S.KIND[x.type] || 'waqt', held = Math.max(S.held(r,x.risk ? 'khatra' : own),S.held(r,own)), syn = held >= 3 ? 3 : held === 2 ? 1.5 : 1
    let p = S.base(x.n)*r.m, why = [['streak',r.m]]
    if (x.risk) { const k = S.has(r,'himmat') ? 4 : 3; p *= k; why.push(['risk',k]) }
    if (x.miss) { p = S.base(x.n)*.5; why = [['after',1]] }
    if (x.perfect && !x.miss) { p *= 3; why.push(['perfect',3]) }
    if (syn > 1 && !x.miss) { p *= syn; why.push([syn === 3 ? 'three' : 'pair',syn]) }
    if (r.wapsi && !x.miss) { p *= 2; r.wapsi = false; why.push(['comeback',2]) }
    p = r10(p); r.pot += p; r.count++
    if (x.type === 'confront' && S.has(r,'gawah') && !x.miss) { r.pot *= 2; why.push(['gawah',2]) }
    if (!x.miss) { r.m = Math.min(5,r.m+1+(x.perfect && S.has(r,'ghadi') ? 2 : 0)); r.clean = (r.clean || 0)+1; if (r.clean % 3 === 0 && r.chai < x.cup) { r.chai++; why.push(['tea',1]) } } else r.clean = 0
    r.trace.push([x.id,r.score+r.pot]); r.big = Math.max(r.big,p)
    return {points:p,why}
  }
  // A mistake. x = {part, risk, fell, dropped}. Returns what happened: forgiven / safe {lost, dropped} / fall {lost, pot, m} / none
  S.miss = (r,x) => {
    if (S.has(r,'zidd') && !r.forgiven[x.part]) { r.forgiven[x.part] = 1; return {kind:'forgiven',lost:0} }
    if (!x.risk) { let lost = 0, dropped = !!x.dropped; if (r.m > 1) r.m--; if (r.pot && !dropped) { lost = r10(r.pot*.25); r.pot -= lost; dropped = true } return {kind:'safe',lost,dropped} }
    if (x.fell) return {kind:'none',lost:0}
    const pot = r.pot, m = r.m, keep = S.has(r,'beema') ? Math.round(pot/2) : 0
    r.pot = keep; r.m = 1; r.wapsi = true
    return {kind:'fall',lost:pot-keep,pot,m}
  }
  // One cup of tea brings a lost risk back
  S.back = (r,pot,m) => { r.chai--; r.pot = pot; r.m = S.has(r,'adrak') ? Math.min(5,m+1) : m; r.wapsi = false }
  S.bank = r => { const got = r.pot; if (!got) return 0; r.score += got; r.pot = 0; if (!S.has(r,'tijori')) r.m = 1; return got }
})(typeof window === 'undefined' ? globalThis : window)

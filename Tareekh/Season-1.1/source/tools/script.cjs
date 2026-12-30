'use strict'
// node tools/script.cjs 4 [en|hi]   the chapter as a reading script: scenes, lines, goals, choices with their flags
const load = require('./load.cjs'), n = +process.argv[2], k = process.argv[3] === 'hi' ? 0 : 1, c = load([n]).chapters[n]
const t = x => Array.isArray(x) ? x[k] : x || '', cond = x => x ? (JSON.stringify(x) || 'fn').replace(/["{}\[\]]/g,'').replace(/not:/g,'!') : ''
const lines = z => (z.text || []).map(t).concat((z.play?.lines && ['chat','call'].includes(z.play.type)) ? z.play.lines.map(t) : []).join(' / ')
console.log('## '+n+' '+t(c.title)+' · '+t(c.date)+'\nRECAP '+(c.recap || []).map(t).join(' '))
for (const s of c.scenes) {
  console.log('\n['+s.id+'] '+(s.time || '')+' <'+t(s.place)+'> '+t(s.title)+(s.play ? ' {'+s.play.type+'}' : '')+(s.if ? ' IF '+cond(s.if) : ''))
  for (const [z,v] of [[s,0],...(s.variants || []).slice(0,process.argv[4] ? +process.argv[4] : 99).map(x => [x,1])]) {
    if (v && !lines(z) && !z.title && !z.win) continue
    const l = lines(z), acts = (z.actions || []).map(a => '> '+t(a.label)+(a.set ? ' ='+[].concat(a.set) : '')+(a.if ? ' if '+cond(a.if) : '')).join(' ')
    if (v) process.stdout.write('  ~ '+cond(z.if)+': '); if (l) console.log(l); else if (v) console.log(z.title ? t(z.title) : '')
    if (!v && s.goal) console.log('  GOAL '+t(s.goal)); if (z.win?.learn) console.log('  LEARN '+z.win.learn.map(t).join(' / ')); if (acts) console.log('  '+acts)
  }
}

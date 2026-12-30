'use strict'
const fs = require('node:fs'), path = require('node:path'), vm = require('node:vm')
const root = path.join(__dirname,'..')
module.exports = (numbers = [],{plays = false} = {}) => {
  const ctx = vm.createContext({console,Math,Map,Set,Object,Array,JSON,Error})
  ctx.globalThis = ctx
  const run = f => vm.runInContext(fs.readFileSync(path.join(root,f),'utf8'),ctx,{filename:f})
  run('engine/model.js'); run('engine/score.js'); run('engine/people.js'); run('engine/echoes.js'); run('engine/ledger.js'); run('engine/more.js'); if (fs.existsSync(path.join(root,'engine/auto.js'))) run('engine/auto.js')
  for (const n of numbers) {
    const dir = 'chapters/c'+String(n).padStart(2,'0')
    run(dir+'/story.js')
    if (fs.existsSync(path.join(root,dir,'plus.js'))) run(dir+'/plus.js')
    if (fs.existsSync(path.join(root,dir,'context.js'))) run(dir+'/context.js')
    if (plays && fs.existsSync(path.join(root,dir,'play.js'))) run(dir+'/play.js')
  }
  return ctx.TAREEKH
}
module.exports.root = root

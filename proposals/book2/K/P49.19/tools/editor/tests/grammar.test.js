const { test } = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const { contributes } = require('../studio-script/package.json')
const load = file => require(path.join(__dirname, '../studio-script', file))
const grammar = load(contributes.grammars[0].path)
const matcher = contributes.problemMatchers[0]

// Only the single-line match/capture/include subset used by this grammar.
function scopes(line) {
  const tokens = {}
  function add(rule, text) {
    const values = tokens[rule.name] ??= []
    values.push(text)
    for (const { include } of rule.patterns ?? []) {
      const inner = grammar.repository[include.slice(1)]
      for (const m of text.matchAll(new RegExp(inner.match, 'g'))) add(inner, m[0])
    }
  }
  for (const rule of grammar.patterns) {
    const groups = new RegExp(rule.match).exec(line)
    if (!groups) continue
    assert.equal(groups[0], line)
    tokens[rule.name] = [line]
    for (const [index, capture] of Object.entries(rule.captures ?? {})) {
      if (groups[index] !== undefined) add(capture, groups[index])
    }
    break
  }
  return tokens
}

test('each documented synthetic line kind has a distinct scope', () => {
  assert.equal(grammar.scopeName, contributes.grammars[0].scopeName)
  const samples = [
    ['= EP 9 | demo | 3 Jan 2000 | test', 'markup.heading'],
    [' @ Group · A', 'entity.name.section.context'],
    ['# ART: sample', 'comment.line.number-sign'],
    ['* 09:15 · event', 'meta.system'],
    ['+ P08 | label | detail', 'meta.pin'],
    ['? tool · prompt', 'keyword.control.choice'],
    ['- [ok] a => b', 'meta.option'],
    ['K | [A] test', 'meta.ledger'],
    ['! 10:15 · alert', 'meta.notification'],
    ['% IF -F+A1-B | test', 'meta.branch'],
    ['% END', 'keyword.control.end'],
    ['09:16 A B: test', 'meta.message']
  ]
  for (const [line, scope] of samples) assert.deepEqual(scopes(line)[scope + '.studio'], [line])
  for (const bad of ['?', 'free text', '- [bad] a => b', '% END junk']) assert.deepEqual(scopes(bad), {})
})

test('speaker, date, clock, pin, branch, ledger answer and media are distinct', () => {
  const media = ['photo', '3 photos', 'screenshot', 'screenshots', 'scan', 'scans', 'video loop 1',
    'location pin', 'voice note, 1.23', 'forwarded', 'forwarded: x'].map(tag => '[' + tag + ']')
  const m = scopes('1 Jan 2000 A B: ' + media.join(' ') + ' [unknown]')
  assert.deepEqual(m['support.type.media.studio'], media)
  assert.deepEqual(m['constant.numeric.time.studio'], ['1 Jan 2000'])
  assert.deepEqual(m['entity.name.speaker.studio'], ['A B'])
  assert.deepEqual(scopes('09:08 A: demo')['constant.numeric.time.studio'], ['09:08'])
  assert.deepEqual(scopes('+ P21 | a | b')['constant.other.pin.studio'], ['P21'])
  assert.deepEqual(scopes('% IF -A+B-C | x')['variable.other.flag.studio'], ['-A+B-C'])
  assert.deepEqual(scopes('K | [A] test')['variable.parameter.answer.studio'], ['[A]'])
})

test('timed clips keep the P48.09 duration limits and leave captions outside the tag', () => {
  const media = text => scopes('09:08 A: ' + text)['support.type.media.studio'] ?? []
  for (let n = 1; n <= 90; n++) {
    const tag = '[video, ' + Math.floor(n / 60) + '.' + String(n % 60).padStart(2, '0') + ']'
    assert.deepEqual(media('[forwarded] ' + tag + ' sample [x]'), ['[forwarded]', tag])
  }
  assert.deepEqual(media('[video, 001.05] [video loop] [voice note, 0.38]'),
    ['[video, 001.05]', '[video loop]', '[voice note, 0.38]'])
  for (const value of ['0.00', '0.60', '1.31', '2.00', '0.4', '0.420', '1:02', '-1.00', '9'.repeat(80) + '.00']) {
    assert.deepEqual(media('[video, ' + value + '] sample'), [], value)
  }
})

test('all result tag forms and both meter tokens survive a quoted separator', () => {
  for (const tag of ['ok', 'x', 'pin P01', 'pin P04/P05', 'pin P06 ~', 'pin P07 x']) {
    const m = scopes('- [' + tag + '] a => "b · c" {F1} {M+} {M-}')
    assert.deepEqual(m['constant.language.result.studio'], ['[' + tag + ']'])
    assert.deepEqual(m['variable.other.flag.studio'], ['{F1}', '{M+}', '{M-}'])
  }
})

test('the four snippet defaults expand to covered forms', () => {
  const snippets = Object.values(load(contributes.snippets[0].path))
  assert.equal(snippets.length, 4)
  for (const { body } of snippets) {
    for (const line of [body].flat()) {
      const expanded = line.replace(/\$\{\d+:([^}]+)\}/g, '$1').replace('${1|ok,x|}', 'ok')
      assert.ok(Object.keys(scopes(expanded)).length, expanded)
    }
  }
})

function diagnostic(block) {
  const rows = block.split(/\r?\n/)
  const [header] = matcher.pattern
  const matches = matcher.pattern.map(({ regexp }, i) => new RegExp(regexp).exec(rows[i] ?? ''))
  if (!matches.every(Boolean)) return null
  const m = matches[0]
  return [m[header.file], Number(m[header.line]), Number(m[header.column]), m[header.message]]
}

test('watch block preserves file, 1-based position and complete message', () => {
  const problem = 'BIND_CLIP The clip reference is incomplete.'
  const sample = process.argv[2] ? fs.readFileSync(process.argv[2], 'utf8')
    : 'seasons/demo/e01.txt:12:3: ' + problem + '\n\t# mock\n\t ^\nCheck again.'
  assert.deepEqual(diagnostic(sample), ['seasons/demo/e01.txt', 12, 3, problem])
  const file = 'C:\\a b\\e02.txt'
  assert.deepEqual(diagnostic(file + ':1:2: a:3:4: b\r\nx\r\n ^\r\nfix'), [file, 1, 2, 'a:3:4: b'])
  assert.equal(diagnostic(sample.replace(':12:', ':0:')), null)
  assert.equal(diagnostic(sample.replace('^', '')), null)
  assert.equal(diagnostic('rebuilt 1 pack in 1 ms'), null)
})

test('a pasted Unicode separator in source keeps both adjacent watch diagnostics', () => {
  const file = 'seasons/demo/e02.txt'
  for (const separator of ['\u2028', '\u2029']) {
    const rows = [
      file + ':2:5: Check token', 'a' + separator + '😀x', '    ^', 'Replace token.',
      file + ':3:1: Missing value', '', '^', 'Supply value.'
    ]
    const size = matcher.pattern.length
    const problems = []
    for (let i = 0; i < rows.length; i += size) {
      problems.push(diagnostic(rows.slice(i, i + size).join('\r\n')))
    }
    assert.deepEqual(problems, [[file, 2, 5, 'Check token'], [file, 3, 1, 'Missing value']])
  }
})

test('quoted input in the problem or advice stays on its watch line', () => {
  const file = 'seasons/demo/e02.txt'
  for (const sep of ['\u2028', '\u2029']) {
    const problem = 'Unexpected "x' + sep + 'y"'
    const header = file + ':9:1: '
    const source = '\nx' + sep + 'y\n^\n'
    assert.deepEqual(diagnostic(header + problem + source + 'Replace token.'), [file, 9, 1, problem])
    assert.deepEqual(diagnostic(header + 'Check token' + source + 'Replace "x' + sep + 'y".'),
      [file, 9, 1, 'Check token'])
    assert.equal(diagnostic(header + problem + source + ' ' + sep + '\t'), null)
  }
})

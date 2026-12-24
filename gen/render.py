from reportlab.lib import colors
"""Render the script as a phone-screen book (PDF) and export it as JSON for the builders."""
import os, re, sys, json
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from parse import load, words, SCRIPT
from kit import *
from reportlab.platypus import (BaseDocTemplate, PageTemplate, Frame, Paragraph, Spacer,
                                PageBreak, Flowable, CondPageBreak, Table, TableStyle)

OUT = os.path.join(HERE, '..', 'out')
MX = 24
AW = W - 2 * MX
MEDIA = re.compile(r'\[((?:\d+ )?(?:photo|screenshot|screenshots|scan|scans|video loop[^\]]*|location pin))\]')


class Mark(Flowable):
    def __init__(self, **kw):
        super().__init__(); self.kw = kw
    def wrap(self, aw, ah): return 0, 0
    def draw(self): pass


class Opener(Flowable):
    """Full-page episode title card."""
    def __init__(self, ep, stats):
        super().__init__(); self.ep, self.stats = ep, stats
    def wrap(self, aw, ah):
        self.aw, self.ah = aw, ah
        return aw, ah - 1
    def draw(self):
        c, e = self.canv, self.ep
        c.setFillColor(C['bar']); c.roundRect(0, self.ah - 250, self.aw, 250, 12, fill=1, stroke=0)
        c.setFillColor(colors.white); c.setFont('Sans-B', 10); c.drawString(18, self.ah - 40, 'EPISODE %d OF 15' % e['n'])
        c.setFont('Sans', 9); c.drawRightString(self.aw - 18, self.ah - 40, e['date'])
        c.setFont('Serif-B', 30); c.drawString(18, self.ah - 110, e['title'])
        p = Paragraph(rich(e['logline']), st('log', font='Serif-I', size=11.5, lead=16.5, color=colors.white))
        _, h = p.wrap(self.aw - 36, 200); p.drawOn(c, 18, self.ah - 135 - h)
        c.setFillColor(MUTED); c.setFont('Sans', 8.4)
        y = self.ah - 285
        for line in self.stats:
            c.drawString(18, y, line); y -= 14


class Doc(BaseDocTemplate):
    def __init__(self, path):
        super().__init__(path, pagesize=(W, H), leftMargin=MX, rightMargin=MX, topMargin=40, bottomMargin=30,
                         title='Samar ka Phone: Season One script', author='Script book')
        self.state = {'head': 'SAMAR KA PHONE'}
        self.pages_of = {}
        self.addPageTemplates(PageTemplate('p', [Frame(MX, 30, AW, H - 70, 0, 0, 0, 0)], onPage=self.deco))
    def afterFlowable(self, f):
        if isinstance(f, Mark):
            self.state.update(f.kw)
            if 'ep' in f.kw:
                self.pages_of[f.kw['ep']] = self.page
    def deco(self, c, doc):
        c.setFillColor(C['paper']); c.rect(0, 0, W, H, fill=1, stroke=0)
        c.setFont('Sans-B', 6.8); c.setFillColor(MUTED)
        c.drawString(MX, H - 24, self.state['head'])
        c.drawRightString(W - MX, H - 24, self.state.get('thread', '')[:40])
        c.setStrokeColor(C['line']); c.setLineWidth(0.5); c.line(MX, H - 30, W - MX, H - 30)
        c.setFont('Sans', 6.8); c.drawCentredString(W / 2, 14, str(doc.page))


def media(t):
    t = rich(t)
    t = MEDIA.sub(lambda m: '<font name="Sans-B" size="8" color="#0F4C5C">\u25a3 %s</font>' % m.group(1).capitalize(), t)
    return t.replace('[forwarded]', '<font name="Sans-I" size="7.4" color="#6B7785">\u21aa Forwarded</font><br/>')


def thread_bar(name):
    if name.startswith('GROUP'):
        return Header(name.split('\u00b7', 1)[1].strip(), 'group', C['bar_grp'])
    if name.startswith('SMS'):
        return Header(name.split('\u00b7', 1)[1].strip(), 'SMS \u00b7 plain Messages app \u00b7 the Court cannot read this', colors.HexColor('#2E7D32'))
    if name.startswith('ARCHIVE'):
        return Header(name.split('\u00b7', 1)[1].strip(), 'from your Files \u00b7 old chat \u00b7 read only', C['bar_old'])
    if name.startswith('+91'):
        return Header(name, 'unknown number', C['bar_unk'])
    if name in ('Files', 'Khata'):
        return Header(name, {'Files': 'search your own archive', 'Khata': "the day's account"}[name], C['kh_l'])
    return Header(name, 'chat', C['bar'])


def P(txt, style='card'):
    return Paragraph(txt, S[style])


def choice_card(it):
    proof = any(o['kind'] == 'pin' for o in it['options'])
    rows = [P(chip('REPLY WITH PROOF' if proof else 'YOU CHOOSE', C['ch_l']) + '<br/><b>%s</b>' % rich(it['prompt'], 9.4))]
    for o in it['options']:
        if o['kind'] == 'pin':
            lab, col = {'right': ('RIGHT PIN', C['right']), 'wrong': ('WRONG PIN', C['wrong']),
                        'partial': ('NEAR MISS', C['part'])}[o['result']]
            head = chip('%s \u00b7 %s' % (lab, ' or '.join(o['pins'])), col)
        else:
            head = chip('CHOICE', C['right']) if o['kind'] == 'ok' else chip('MISSTEP', C['wrong'])
        body = head + ('  <b>%s</b>' % rich(o['label'], 9.4) if o['label'] else '')
        for beat in [b for b in o['outcome'].split(' \u00b7 ') if b]:
            body += '<br/><font color="#3E4C59">\u2192 %s</font>' % rich(beat, 9.4)
        for f in o['flags']:
            body += '<br/>' + chip('SETS FLAG \u00b7 ' + f, C['br'])
        rows.append(P(body))
    return card(rows, C['ch'], C['ch_l'], AW)


def khata_card(it):
    blank = re.sub(r'\[[^\]]+\]', '<u>\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0</u>', rich(it['text'], 9.2))
    ans = ' \u00b7 '.join('%d %s' % (i + 1, rich(a, 8)) for i, a in enumerate(it['answers']))
    return card([P(chip('KHATA \u00b7 FILL THE BLANKS', C['kh_l'])),
                 Paragraph(blank, st('kh', font='Serif', size=10, lead=15)),
                 P('<font size="7.6" color="#6B7785">Answers: %s</font>' % ans)], C['kh'], C['kh_l'], AW)


def band(text, fill):
    t = Table([[Paragraph(text, st('band', font='Sans-B', size=7.6, color=colors.white))]], colWidths=[AW])
    t.setStyle(TableStyle([('BACKGROUND', (0, 0), (-1, -1), fill), ('LEFTPADDING', (0, 0), (-1, -1), 8),
                           ('TOPPADDING', (0, 0), (-1, -1), 4), ('BOTTOMPADDING', (0, 0), (-1, -1), 4)]))
    t.spaceBefore, t.spaceAfter = 8, 6
    return t


def episode(e, last):
    it = e['items']
    rwp = sum(1 for c in it if c['t'] == 'choice' and (any(o['kind'] == 'pin' for o in c['options'])
              or c['prompt'].startswith(('JIRAH', 'TALAASH'))))
    stats = ['%d messages' % sum(x['t'] == 'msg' for x in it),
             '%d things to save (pins)' % sum(x['t'] == 'pin' for x in it),
             '%d reply-with-proof moments' % rwp,
             '%d other choices' % (sum(x['t'] == 'choice' for x in it) - rwp),
             '%d words on screen' % words(e)]
    head = 'EP %d \u00b7 %s \u00b7 %s' % (e['n'], e['title'].upper(), e['date'].upper())
    out = [Mark(head=head, thread=''), PageBreak(), Mark(ep=e['n']), Opener(e, stats), PageBreak()]
    prev = None
    for i, x in enumerate(it):
        t = x['t']
        if t == 'thread':
            out += [CondPageBreak(110), Spacer(1, 6), thread_bar(x['name']), Mark(thread=x['name'])]
        elif t == 'msg':
            same = prev is not None and prev['t'] == 'msg' and prev['who'] == x['who'] and prev.get('thread') == x['thread']
            kind = 'old' if 'ARCHIVE' in (x['thread'] or '') else ('me' if x['me'] else 'them')
            out.append(Bubble(x['who'], '', x['time'], 'R' if x['me'] else 'L', kind, not same))
            out[-1].p = Paragraph(media(x['text']), S['msg'])
        elif t == 'event':
            out.append(Pill(x['text']))
        elif t == 'pin':
            out.append(card([P(chip('PIN \u00b7 %s \u00b7 SAVE THIS' % x['id'], C['pin_l']) + '<br/><b>%s</b>' % rich(x['title'], 9.4)),
                             P(rich(x['desc'], 9.4))], C['pin'], C['pin_l'], AW))
        elif t == 'choice':
            out.append(choice_card(x))
        elif t == 'khata':
            out += [CondPageBreak(150), khata_card(x)]
        elif t == 'notif':
            end = i == len(it) - 1
            rows = [Paragraph(chip('LOCK SCREEN', colors.HexColor('#9FB3C8')) + '<br/>' + rich(x['text'], 9.6), S['white'])]
            if end:
                rows.append(Paragraph(chip(('END OF EPISODE %d · EPISODE %d NEXT' % (e['n'], e['n'] + 1)) if last else 'END OF EPISODE %d' % e['n'],
                                           colors.HexColor('#9FB3C8')), S['white']))
            out += [CondPageBreak(80), card(rows, C['dark'], C['dark'], AW)]
        elif t == 'note':
            out.append(card([P(chip('BUILD NOTE', C['note_l']) + '<br/>' + rich(x['text'], 8.6), 'note')], C['note'], C['note_l'], AW, pad=6))
        elif t == 'branch':
            out += [CondPageBreak(120), band('IF %s \u2014 %s' % (x['name'], rich(x['desc'], 7.6)), C['br'])]
        elif t == 'branch_end':
            out.append(band('END IF', colors.HexColor('#A99BC4')))
        prev = x
    return out


def bible(name='00_bible.md'):
    out = []
    for raw in open(os.path.join(SCRIPT, name), encoding='utf-8'):
        s = raw.strip()
        if not s:
            continue
        if s.startswith('# '):
            out += [Spacer(1, 150), Paragraph(rich(s[2:]), S['h1'])]
        elif s.startswith('## '):
            out += [CondPageBreak(90), Paragraph(rich(s[3:]), S['h2'])]
        elif s.startswith('> '):
            out.append(Paragraph(rich(s[2:]), S['quote']))
        elif s.startswith('- '):
            out.append(Paragraph(rich(s[2:]), S['bul'], bulletText='\u2022'))
        else:
            out.append(Paragraph(rich(s), S['body']))
    return out


def legend():
    out = [PageBreak(), Paragraph('How to read this book', S['h2']),
           Paragraph('Every page is one phone screen. The pieces below are the only pieces there are.', S['body']),
           thread_bar('Ira Deshmukh'),
           Bubble('Ira', 'A message someone sends you. Name, text, time.', '20:56', 'L'),
           Bubble('ME', 'A line Samar sends. The player does not type these.', '20:57', 'R', 'me'),
           Pill('A thing the phone shows: typing, last seen, deleted, a tick turning blue'),
           card([P(chip('PIN \u00b7 P00 \u00b7 SAVE THIS', C['pin_l']) + '<br/><b>Something the player can keep</b>'),
                 P('Pins are the only ammunition in the game. Each has an id that never changes.')], C['pin'], C['pin_l'], AW),
           choice_card({'prompt': 'Swipe on a lie and attach a pin.', 'options': [
               {'kind': 'pin', 'pins': ['P00'], 'result': 'right', 'label': 'The pin that breaks it', 'outcome': 'What the other person now says \u00b7 Each arrow is one new message or one line of narration', 'flags': []},
               {'kind': 'pin', 'pins': ['P00'], 'result': 'partial', 'label': 'A near miss', 'outcome': 'They answer. Nothing breaks. No patience is lost.', 'flags': []},
               {'kind': 'pin', 'pins': ['P00'], 'result': 'wrong', 'label': 'The wrong pin', 'outcome': 'Their patience drops by one.', 'flags': []}]}),
           khata_card({'text': 'The day ends when this sentence is [filled] from your [pins].', 'answers': ['filled', 'pins']}),
           card([P(chip('BUILD NOTE', C['note_l']) + '<br/>A note for whoever builds this. The player never sees it.', 'note')], C['note'], C['note_l'], AW, pad=6),
           band('IF FLAG \u2014 these lines play only on that path', C['br']), band('END IF', colors.HexColor('#A99BC4')),
           card([Paragraph(chip('LOCK SCREEN', colors.HexColor('#9FB3C8')) + '<br/>The last thing the player sees before the phone sleeps.', S['white'])], C['dark'], C['dark'], AW)]
    return out


def tables(eps):
    saved, right = {}, {}
    for e in eps:
        for x in e['items']:
            if x['t'] == 'pin':
                saved[x['id']] = (e['n'], x['title'])
            if x['t'] == 'choice':
                for o in x['options']:
                    if o['kind'] == 'pin' and o['result'] == 'right':
                        for p in o['pins']:
                            right.setdefault(p, set()).add(e['n'])
    cell = st('cell', size=7.4, lead=9.6)
    rows = [[Paragraph('<b>%s</b>' % h, cell) for h in ('Pin', 'What it is', 'Saved', 'Breaks a lie in')]]
    for pid in sorted(saved):
        n, title = saved[pid]
        rows.append([Paragraph(pid, cell), Paragraph(rich(title, 7.4), cell), Paragraph('EP %d' % n, cell),
                     Paragraph(', '.join('EP %d' % k for k in sorted(right.get(pid, []))) or '\u2014', cell)])
    t = Table(rows, colWidths=[30, 190, 40, AW - 260], repeatRows=1)
    t.setStyle(TableStyle([('GRID', (0, 0), (-1, -1), 0.4, C['line']), ('BACKGROUND', (0, 0), (-1, 0), C['pill']),
                           ('VALIGN', (0, 0), (-1, -1), 'TOP'), ('TOPPADDING', (0, 0), (-1, -1), 3), ('BOTTOMPADDING', (0, 0), (-1, -1), 3)]))
    rows2 = [[Paragraph('<b>%s</b>' % h, cell) for h in ('Episode', 'Words', 'Messages', 'Pins', 'Proof', 'Choices')]]
    tot = [0] * 5
    for e in eps:
        it = e['items']
        rw = sum(1 for c in it if c['t'] == 'choice' and any(o['kind'] == 'pin' for o in c['options']))
        v = [words(e), sum(x['t'] == 'msg' for x in it), sum(x['t'] == 'pin' for x in it), rw, sum(x['t'] == 'choice' for x in it) - rw]
        tot = [a + b for a, b in zip(tot, v)]
        rows2.append([Paragraph('%d %s' % (e['n'], e['title']), cell)] + [Paragraph(str(k), cell) for k in v])
    rows2.append([Paragraph('<b>Season</b>', cell)] + [Paragraph('<b>%d</b>' % k, cell) for k in tot])
    t2 = Table(rows2, colWidths=[118, 46, 54, 40, 40, AW - 298])
    t2.setStyle(TableStyle([('GRID', (0, 0), (-1, -1), 0.4, C['line']), ('BACKGROUND', (0, 0), (-1, 0), C['pill'])]))
    return [Mark(head='SAMAR KA PHONE \u00b7 INDEX', thread=''), PageBreak(), Paragraph('Every pin, in order', S['h2']),
            Paragraph('A dash means the pin is never the answer to a lie: it is a prop, a decoy, or something used against you.', S['body']),
            t, PageBreak(), Paragraph('The season in numbers', S['h2']),
            Paragraph('Counted by the build script from the script files, not estimated.', S['body']), t2]


def contents(eps, pages):
    out = [PageBreak(), Paragraph('In this book', S['h2'])]
    for e in eps:
        pg = pages.get(e['n'])
        out.append(Paragraph('<b>%d. %s</b> \u00b7 %s%s<br/><font size="8.6" color="#6B7785">%s</font>' % (
            e['n'], e['title'], e['date'], (' \u00b7 page %d' % pg) if pg else '', rich(e['logline'], 8.6)), S['body']))
    return out


def build(path, eps, pages):
    doc = Doc(path)
    story = bible() + contents(eps, pages) + legend()
    for e in eps:
        story += episode(e, e['n'] == eps[-1]['n'])
    story += tables(eps)
    doc.build(story)
    return doc


if __name__ == '__main__':
    eps, bad = load()
    assert not bad, bad[:3]
    os.makedirs(OUT, exist_ok=True)
    all_eps = eps
    if len(sys.argv) > 2:                       # render.py 7 9  -> one volume with only those episodes
        lo, hi = int(sys.argv[1]), int(sys.argv[2])
        eps = [e for e in all_eps if lo <= e['n'] <= hi]
    pdf = os.path.join(OUT, 'Tareekh-Episodes-%d-%d.pdf' % (eps[0]['n'], eps[-1]['n']))
    first = build(pdf, eps, {})
    doc = build(pdf, eps, first.pages_of)
    pins = [{'id': x['id'], 'title': x['title'], 'desc': x['desc'], 'episode': e['n']}
            for e in all_eps for x in e['items'] if x['t'] == 'pin']
    json.dump({'title': 'Samar ka Phone', 'season': 1, 'pins': pins, 'episodes': all_eps,
               'bible_md': open(os.path.join(SCRIPT, '00_bible.md'), encoding='utf-8').read()},
              open(os.path.join(OUT, 'tareekh-episodes.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    print('pages', doc.page, 'episode start pages', doc.pages_of)
    m = Doc(os.path.join(OUT, 'Tareekh-Season-Map.pdf'))
    m.state = {'head': 'TAREEKH \u00b7 SEASON MAP \u00b7 BUILDERS ONLY'}
    m.build(bible('01_season.md'))
    print('season map pages', m.page)

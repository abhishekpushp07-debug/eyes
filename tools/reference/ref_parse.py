"""Parse the script DSL into plain dicts. One item per line; see README in the PDF legend."""
import re, glob, os

MSG = re.compile(r'^(\d{1,2}:\d{2}|\d{1,2} [A-Z][a-z]{2} \d{4}) (.+?): (.*)$')
OPT = re.compile(r'^- \[(ok|x|pin [^\]]+)\] ?(.*?)(?: => (.*))?$')
FLAG = re.compile(r'\{([A-Z0-9_+\-]+)\}')
HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(HERE, '..', 'script')


def parse_file(path):
    ep, bad, thread, branch = None, [], None, None
    for ln, raw in enumerate(open(path, encoding='utf-8'), 1):
        s = raw.rstrip('\n').strip()
        if not s:
            continue
        base = {'thread': thread, 'branch': branch, 'line': ln}
        if s.startswith('= EP'):
            n, title, date, log = [x.strip() for x in s[4:].split('|', 3)]
            ep = {'n': int(n), 'title': title, 'date': date, 'logline': log, 'items': []}
        elif s.startswith('@ '):
            thread = s[2:].strip()
            ep['items'].append({'t': 'thread', 'name': thread, 'branch': branch, 'line': ln})
        elif s.startswith('# '):
            ep['items'].append({'t': 'note', 'text': s[2:], **base})
        elif s.startswith('* '):
            ep['items'].append({'t': 'event', 'text': s[2:], **base})
        elif s.startswith('+ '):
            pid, title, desc = [x.strip() for x in s[2:].split('|', 2)]
            ep['items'].append({'t': 'pin', 'id': pid, 'title': title, 'desc': desc, **base})
        elif s.startswith('? '):
            ep['items'].append({'t': 'choice', 'prompt': s[2:], 'options': [], **base})
        elif s.startswith('- ['):
            m = OPT.match(s)
            if not m or ep['items'][-1]['t'] != 'choice':
                bad.append((path, ln, s)); continue
            tag, label, out = m.group(1), m.group(2).strip(), (m.group(3) or '').strip()
            flags = FLAG.findall(out)
            out = FLAG.sub('', out).strip()
            kind, pins, result = tag, [], {'ok': 'right', 'x': 'wrong'}.get(tag, 'right')
            if tag.startswith('pin '):
                body = tag[4:].split()
                kind, pins = 'pin', body[0].split('/')
                result = {'x': 'wrong', '~': 'partial'}.get(body[1] if len(body) > 1 else '', 'right')
            ep['items'][-1]['options'].append({'kind': kind, 'pins': pins, 'result': result,
                                              'label': label, 'outcome': out, 'flags': flags})
        elif s.startswith('K | '):
            text = s[4:]
            ep['items'].append({'t': 'khata', 'text': text,
                                'answers': re.findall(r'\[([^\]]+)\]', text), **base})
        elif s.startswith('! '):
            ep['items'].append({'t': 'notif', 'text': s[2:], **base})
        elif s.startswith('% IF '):
            name, desc = [x.strip() for x in s[5:].split('|', 1)]
            branch = name
            ep['items'].append({'t': 'branch', 'name': name, 'desc': desc, 'line': ln})
        elif s.startswith('% END'):
            ep['items'].append({'t': 'branch_end', 'name': branch, 'line': ln})
            branch = None
        else:
            m = MSG.match(s)
            if not m:
                bad.append((path, ln, s)); continue
            ep['items'].append({'t': 'msg', 'time': m.group(1), 'who': m.group(2),
                                'text': m.group(3), 'me': m.group(2) == 'ME', **base})
    return ep, bad


def load():
    eps, bad = [], []
    for p in sorted(glob.glob(os.path.join(SCRIPT, 'e*.txt'))):
        ep, b = parse_file(p)
        eps.append(ep); bad += b
    eps.sort(key=lambda e: e['n'])
    return eps, bad


def words(ep):
    """Words a player or builder actually reads in this episode."""
    out = [ep['logline']]
    for it in ep['items']:
        for k in ('text', 'title', 'desc', 'prompt', 'name'):
            if k in it and isinstance(it[k], str):
                out.append(it[k])
        for o in it.get('options', []):
            out += [o['label'], o['outcome']]
    return len(' '.join(out).split())


if __name__ == '__main__':
    eps, bad = load()
    for e in eps:
        kinds = {}
        for it in e['items']:
            kinds[it['t']] = kinds.get(it['t'], 0) + 1
        print(e['n'], e['title'], words(e), kinds)
    print('unparsed lines:', len(bad))
    for b in bad[:30]:
        print('  ', os.path.basename(b[0]), b[1], b[2][:110])

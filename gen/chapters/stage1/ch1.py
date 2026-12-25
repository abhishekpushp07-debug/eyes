"""One road through Chapter 1 as a player meets it: every line on the screens, his choices, and what the pictures show."""
import re, pathlib
E=pathlib.Path('/home/claude/eyes-story/chapters/e01')
L=(E/'e01.txt').read_text(encoding='utf-8').splitlines()
M=(E/'media.md').read_text(encoding='utf-8')
see={}
for b in re.split(r'^### ',M,flags=re.M)[1:]:
    ids=re.match(r'([A-Z]\d{4}(?:, [A-Z]\d{4})*)',b)
    if not ids: continue
    m=re.search(r'^- \*\*Blind\*\*: (.+)$',b,flags=re.M)
    if not m: continue
    t=re.sub(r'`','',m.group(1)).strip()
    for i in ids.group(1).split(', '): see[i]=t
PICK={ # the road of this copy: question -> the answer that is taken (its beginning)
 'Group mein chhe log hain':'Kuch na likhe','Ijazat dein?':'Allow','Yeh list pehle kise bheje?':'Abhishek ko',
 'Group ke admin ka naam':'Philomena se poochhe','COMPARE · Teeno file ke aakhri panne':'Kamra aur judge','GHADI · Group info':'Dono ko apni tareekh',
 'Inspector ke "Abhi tak nahi."':'P04','TALAASH · Mysa ke phone mein Yash':'"Yash Bhatia" ki chat khole','Uske bete ka aakhri message':'Pehle poochhe',
 'Ratan ke "Yash mujhse':'P05','Mysa use kya kahe?':'Wahin raho','Sandwich?':'Kha le','Thali ke neeche kya likhe?':'Bhindi, dal',
 'TALAASH · "DR ONLY"':"Vendors' tent",'COMPARE · Teeno clip':'Pehli batti','Kaaran ke khaane mein':'Sach likhe','COMPARE · Stage, 16.05':'Console ke side panel',
 'Datta ke "sealed rehta hai"':'P10/P16','Phone par Sai.':'Chehra','Use kya kahe?':'So jaiye','Mysa use kya jawab de?':'Theek kar do','Mysa kya kare?':'Khud uske paas',
 "Inspector ke sawaal par ek cheez lagao":'P19/P20','Papa ko aaj ki line.':'Aaj kisi ne woh padh liya'}
flags=set(); out=[]; skip=False; i=0
def cond(e):
    e=e.strip()
    return all((n not in flags) if s=='-' else (n in flags) for s,n in re.findall(r'(-?)([A-Z0-9]+)',e))
def clean(s): return re.sub(r'\s*\{[A-Z0-9_+\-]+\}','',s)
used=set()
while i<len(L):
    s=L[i].strip()
    if not s: i+=1; continue
    if s.startswith('% IF '):
        skip=not cond(s[5:].split('|')[0]); i+=1; continue
    if s.startswith('% END'): skip=False; i+=1; continue
    if skip: i+=1; continue
    m=re.match(r'# PHONE: (\w+), from (\S+)',s)
    if m: out+=['',f'===== YOU NOW HOLD THE PHONE OF: {m.group(1)} · from {m.group(2)} =====']; i+=1; continue
    if s.startswith('# AWAY'):
        i+=1; continue
    m=re.match(r'# MEDIA: ([A-Z]\d{4})',s) or re.match(r'# LOCKED: ([A-Z]\d{4})',s)
    if m:
        k=m.group(1)
        if k[0] in 'PVWSOG' and k in see: out.append(f'[what the screen shows: {see[k]}]')
        i+=1; continue
    if s.startswith('#') or s.startswith('= EP'): i+=1; continue
    if s.startswith('? '):
        q=s[2:]; key=next((k for k in PICK if q.startswith(k)),None); assert key,q
        used.add(key); opts=[]; j=i+1
        while j<len(L) and L[j].strip().startswith('- ['): opts.append(L[j].strip()); j+=1
        out.append('? '+q)
        got=None; pins=False
        for o in opts:
            pin=re.match(r'- \[pin ([^\]~]+?)( ~)?\] (.+)',o); a=re.match(r'- \[(ok|x)\] (.+)',o)
            if pin: pins=True; name=pin.group(3).split(' => ')[0]; hit=pin.group(1).strip()==PICK[key] and not pin.group(2)
            else: name=a.group(2).split(' => ')[0]; hit=name.startswith(PICK[key])
            body=(pin.group(3) if pin else a.group(2)); res=body.split(' => ',1)[1] if ' => ' in body else ''
            if hit and got is None: got=(name,res)
            out.append('   - '+clean(name))
        assert got,(q,PICK[key])
        for f in re.findall(r'\{([A-Z0-9]+)\}',next(o for o in opts if got[0] in o)): flags.add(f)
        out.append(('   YOU LAY DOWN: ' if pins else '   YOU CHOOSE: ')+clean(got[0]))
        if got[1]: out.append('   → '+clean(got[1]))
        i=j; continue
    if s.startswith('@ '): out+=['',f'-- {s[2:]}']
    elif s.startswith('+ '): 
        p=[x.strip() for x in s[2:].split('|')]; out.append(f'[paper kept: {p[1]}] '+' | '.join(p[2:]))
    elif s.startswith('* '): out.append('· '+clean(s[2:]))
    elif s.startswith('! '): out+=['','NOTIFICATION ON THE LOCK SCREEN: '+clean(s[2:])]
    else: out.append(clean(s))
    i+=1
op=(E/'open.txt').read_text(encoding='utf-8')
opl=[l.strip() for l in op.splitlines() if l.strip() and not l.strip().startswith('#') and not l.startswith('=')]
head=['# Chapter 1 · Tareekh · Tuesday, 22 February 2028','',
'This is the chapter as it stands on the three phones, on one road: the answers another player gave are marked. Questions show all their answers.','',
'## Before it begins: five seconds']+[re.sub(r'^\*\s*','· ',x) for x in opl]+['','## The chapter']
t='\n'.join(head+out)+'\n'
pathlib.Path('/home/claude/judge/r3/sealed/ch01.md').write_text(t,encoding='utf-8')
print(len(t.split()),'words; flags',sorted(flags)); print('unused picks',set(PICK)-used)

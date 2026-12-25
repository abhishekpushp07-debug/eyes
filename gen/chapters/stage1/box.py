import json,zlib,base64,pathlib,itertools
D=pathlib.Path('/home/claude/judge/r2/sealed'); S=pathlib.Path('/home/claude/judge/r2/solver')
Q=['Kya is list pe likha hua sach ho jaata hai?',
'Ira ke khilaaf humne saabit kya kiya?',
'Abhishek jo kaat ke bhejta hai, usmein kya reh jaata hai?',
'Har baat pe hansne waala Kunal aaj chup kyun hai?',
'Us din meri fees kisne di thi?',
'Jiski maa andar hai woh khud kahaan hai?',
'Bachchon ke kamre ke sheeshe pe woh aadmi kya gin raha hai?',
'Police ka bandobast Datta ko kaun bataata hai?',
'Revaa ki jaan bachaane ke liye use ghar mein rakh sakte hain?',
'Revaa ki poori baat sunne denge?',
'Jab batti jhapki, Abhishek ke haath kahaan the?',
'Jis ladki ko maine ghar mein sulaaya, use aur kaun pehchaanta tha?',
'Aaj raat kiski chuppi tootegi?',
'Mujhe nau hi baje kyun bolna hai?',
'Ab kisko jawab doon?']
X={7:"One more: of the people who work in her office, who could still be reading along, and why? Name each, with what speaks for and against."}
K=b'pehle padho, phir likho, phir agla'
d=[]
for n in range(1,16):
    t=(D/f'ch{n:02d}.md').read_text(encoding='utf-8')
    b=zlib.compress(json.dumps({'t':t,'q':Q[n-1],'x':X.get(n,'')}).encode())
    d.append(base64.b85encode(bytes(a^k for a,k in zip(b,itertools.cycle(K)))).decode())
(S/'box.json').write_text(json.dumps(d))
(S/'next.py').write_text('''"""Hands out the chapters one after another. usage: python3 /home/claude/judge/r2/solver/next.py
The next chapter comes only when your page on the last one stands in notes/chNN.md. That page is then closed: nothing you change in it later counts."""
import json,zlib,base64,pathlib,itertools,shutil,sys
S=pathlib.Path(__file__).resolve().parent; N=S/'notes'; C=S/'closed'; C.mkdir(exist_ok=True)
st=S/'opened.txt'; n=int(st.read_text()) if st.exists() else 0
if n:
    p=N/f'ch{n:02d}.md'
    w=len(p.read_text(encoding='utf-8').split()) if p.exists() else 0
    if w<250: sys.exit(f'First your page on chapter {n}: {p} (it has {w} words; 250 at least). Then the next one comes.')
    if not (C/p.name).exists(): shutil.copy(p,C/p.name)
if n==15: sys.exit('That was the last chapter. Now the last page: notes/end.md, as your brief says.')
b=base64.b85decode(json.loads((S/'box.json').read_text())[n]); K=b'pehle padho, phir likho, phir agla'
o=json.loads(zlib.decompress(bytes(a^k for a,k in zip(b,itertools.cycle(K)))))
n+=1; st.write_text(str(n)); f=S/f'chapter_{n:02d}.md'; f.write_text(o['t'],encoding='utf-8')
print(f'Chapter {n} lies open: {f}')
print('Read all of it with the Read tool. Then write', N/f'ch{n:02d}.md')
print('The question of this chapter, for point 3 of your page:', o['q'])
if o['x']: print(o['x'])
''',encoding='utf-8')
print('sealed',len(d))

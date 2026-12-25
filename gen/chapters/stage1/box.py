import json,zlib,base64,pathlib,itertools
D=pathlib.Path('/home/claude/judge/r3/sealed'); S=pathlib.Path('/home/claude/judge/r3/solver')
Q=['"Mera kya hoga." Mysa ka mitaaya hua jawab group mein kisne chhaapa, aur Inspector ko kisne bheja?',
'Naya keyboard itna peechhe kaise pahunch gaya?',
'Mahim ke pul se bulaawa aaya: "aa ja. akeli." Kisne bulaaya, aur kyun?',
'Hira har show mein uske liye teesri row ki kursi book karti hai. Kaun karwaata hai?',
'"woh mera beta tha." Ab use kisse hisaab chahiye?',
'Ab koi Mysa ko uske apne sawaal bhej raha hai. Sirf ladki ka naam kaata. Kaun?',
'Do aadmi har untees February ko usi patthar pe kyun aate hain?',
'Chaar minute tak woh type karta raha. Kuch nahi aaya. Abhishek kisse kya chhupa raha hai?',
'Bottle kisne badli, aur kiske liye? Kya naya taala kaafi hai?',
'Abhishek abhi bhi kya nahi bata raha?',
'Judge Rege us ladki ko kaise jaante hain?',
'"9 March: sab." Ab mujhe kya dena baaki hai?',
'Uske bolne ka waqt nau baje kisne rakha?',
'Do neele tick aaye. Kisne padha? Aur nau baje kya hoga?',
'Is aakhri "Aur?" ke baad tumhe kya jaanna baaki reh gaya?']
X={7:"One more, after this chapter only, as the last lines of your page: who keeps the list (the one who writes as ~Khata)? Name everybody you hold possible, the likeliest first, each with a number, so that the numbers add up to 100, and the one line each rests on."}
K=b'pehle padho, phir likho, phir agla'
d=[]
for n in range(1,16):
    t=(D/f'ch{n:02d}.md').read_text(encoding='utf-8')
    b=zlib.compress(json.dumps({'t':t,'q':Q[n-1],'x':X.get(n,'')}).encode())
    d.append(base64.b85encode(bytes(a^k for a,k in zip(b,itertools.cycle(K)))).decode())
(S/'box.json').write_text(json.dumps(d))
(S/'next.py').write_text('''"""Hands out the chapters one after another. usage: python3 /home/claude/judge/r3/solver/next.py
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

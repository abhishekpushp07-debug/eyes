import os
"""Mechanical checks on the script. Prints PASS/FAIL lines and a small stats table."""
import re, sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from parse import SCRIPT,  load, words

eps, bad = load()
fails = 0


def check(name, ok, detail=''):
    global fails
    fails += 0 if ok else 1
    print(('PASS ' if ok else 'FAIL ') + name + ((' :: ' + detail) if detail else ''))


def mins(t, prev):
    h, m = map(int, t.split(':'))
    v = h * 60 + m
    while v < prev - 600:          # past midnight in the finale
        v += 1440
    return v


check('no unparsed lines', not bad, str(bad[:3]))
check('episodes numbered from 1 with no gap', [e['n'] for e in eps] == list(range(1, len(eps) + 1)))

defined = {}                         # pin id -> (episode, position)
uses = {}                            # pin id -> [(episode, result)]
flags_set, flags_used = set(), set()
rows = []
for e in eps:
    it = e['items']
    rwp = [c for c in it if c['t'] == 'choice' and (any(o['kind'] == 'pin' for o in c['options'])
           or c['prompt'].startswith(('JIRAH', 'TALAASH')))]
    khata = [x for x in it if x['t'] == 'khata']
    main = [x for x in it if not x.get('branch')]
    check(f"EP{e['n']} has a hook line", len(e['logline'].split()) >= 8)
    check(f"EP{e['n']} has 2+ reply-with-proof moments", len(rwp) >= 2, f'{len(rwp)}')
    check(f"EP{e['n']} has a Khata page", len(khata) >= 1 or e['n'] == 2)   # 23 Feb is two episodes; its page is in EP3
    check(f"EP{e['n']} ends on a lock-screen notification", it[-1]['t'] == 'notif' or (it[-1]['t'] == 'branch_end' and it[-2]['t'] == 'notif'))
    check(f"EP{e['n']} has the judge's 06:00 message",
          any(x['t'] == 'msg' and x['who'] == 'Judge Sahab' and x['time'] == '06:00' for x in it)
          or e['n'] == 3)
    # every reply-with-proof gives the player a way to be wrong
    solo = [c['prompt'][:40] for c in rwp
            if len(c['options']) < 2 and c['options'] and c['options'][0]['outcome']]
    check(f"EP{e['n']} every proof moment has 2+ options", not solo, str(solo))
    # pins exist before they are needed
    late = []
    for pos, x in enumerate(it):
        if x['t'] == 'pin':
            check(f"pin {x['id']} defined once", x['id'] not in defined)
            defined[x['id']] = (e['n'], pos)
        if x['t'] == 'choice':
            for o in x['options']:
                flags_set.update(o['flags'])
                refs = list(o['pins']) + re.findall(r'\bP\d\d\b', o['outcome'] + ' ' + o['label'])
                for p in refs:
                    if p not in defined:
                        late.append(p)
                for p in o['pins']:
                    uses.setdefault(p, []).append((e['n'], o['result']))
        if x['t'] == 'branch':
            flags_used.update(re.split(r'[+\-]', x['name']))
    check(f"EP{e['n']} every pin is on the phone before it is needed", not late, str(late))
    # clock runs forward inside the day (archive threads and branches excluded)
    prev, back = 0, []
    for x in main:
        if x['t'] == 'msg' and ':' in x['time'] and 'ARCHIVE' not in (x['thread'] or ''):
            if e['n'] == 1 and x['who'] == 'Judge Sahab':
                continue
            v = mins(x['time'], prev)
            if v < prev:
                back.append(f"{x['time']} {x['who']} (line {x['line']})")
            prev = max(prev, v)
    check(f"EP{e['n']} clock runs forward", not back, str(back[:4]))
    rows.append((e['n'], e['title'], words(e), sum(x['t'] == 'msg' for x in it),
                 sum(x['t'] == 'pin' for x in it), len(rwp),
                 sum(x['t'] == 'choice' for x in it) - len(rwp)))

unused = sorted(p for p in defined if not any(r == 'right' for _, r in uses.get(p, [])))
print('INFO pins never the right answer anywhere:', unused)
check('every branch flag is set by some choice', flags_used <= flags_set | {''},
      str(flags_used - flags_set))

# Ledger: every clue the season map relies on must be in the episode the map says it is in
raw = {e['n']: open(os.path.join(SCRIPT, 'e%d.txt' % e['n']), encoding='utf-8').read() for e in eps}
ledger = [(1, "Ira's cloth tote", 'the tote'), (1, 'Dono ko apni tareekh se teen din pehle', 'hours, not three days'),
          (1, '— P', 'she signs with P'), (2, 'Paragraph numbers with a bracket', 'the bracket'),
          (3, 'Aap hamesha jali chhod jaate hain', 'the light'), (3, 'the waste-paper basket is full', 'the basket'),
          (4, 'batti to roz madam hi bujhati hain', 'a madam switches off his light'), (4, 'samay lagbhag 21.15', 'the minute is in the FIR'),
          (4, '29/2 Wadhwa N.H.', "the leap day is booked in the hospital's name"), (4, '13.05 Zarine madam OUT', "Zarine's lunch hour"),
          (4, 'Use laane wale ko kuch pata nahi hai', 'the carrier does not know'), (5, '1) Your Founder', 'the bracket returns'),
          (5, 'Datta bhai ne banaya tha', 'who built the sign'), (5, 'written by hand in blue ink', 'the only handwriting'),
          (5, 'Teesri qataar', 'row three'), (6, 'A. Sawant', 'the ticket'), (6, "B/o Sunanda K.", 'the child'),
          (6, 'initialled in ink: "— P"', 'the receipt'), (6, 'tablet ki strip', 'who supplies the tablet'),
          (1, 'Raju peda ki tray', 'the boy goes into the tent'), (2, "the caterer's boy takes a covered tray in", 'the boy in the camera log'), (4, 'Raju Gupta', 'the bottle is solved, falsely'), (4, 'Yahan Di ka kaam baaki hai', 'she refuses leave and stays'), (4, 'aapko pata tha ki yeh jhooth hai', 'she asks him the one question'), (4, 'upar ki qataar, baayen se daayen', 'her habit with the crate'),
          (6, 'Sits at the back. Ignore.', 'the uncle'), (6, "puts it into Mrs D'Mello's hand", 'her handwriting is kept'), (2, 'takes one from the top row, left end', 'her habit with the crate, early'), (4, 'Faisle mein wahi minute hai', 'the leak from the hospital is his'), (4, 'jhoothi gawahi ki saza, agar gawah khud bata de', "the search on a junior's phone"), (4, 'aur kuch nahi kiya', 'the court read it at 20.39'), (6, 'tester', 'the man who followed the nurse'), (6, '29 February 2016 ko chali gayi', 'the day the dancer died'),
          (4, 'Anjali Ashok Sawant', 'the name on paper'), (4, 'Jo intezaam bachav paksh dhoondh le', 'the defence is allowed to work'),
          (4, '13.10 Ganpat OUT, dak', 'the office boy and the post'), (5, 'Tumne maara', 'the verb'), (6, 'court mein wahi aapka expert bana', 'the doctor at Karjat'),
          (4, 'Di use naam se jaanti thi', 'Ira speaks for the boy'), (5, "Rhea D'Mello woh thi jo", 'the first line'),
          (6, 'reads four lines for Rhea', 'Ira reads in church')]
ledger += [
 (7, 'Yeh woh naam hai jo use diya gaya tha', 'the court rejects the police name'),
 (7, 'ab main apne naam se jiyungi', 'she went back to her own name'),
 (7, 'bal dafanbhoomi, Sewri', 'the one paper with the father on it'),
 (7, 'note kar liya: kal 4 baje Wadhwa sir, conference room', 'the bird he wrote back'),
 (7, "For S.K. Must be today.", 'his last page was for this lawyer'),
 (7, 'N.B. 1.15', "Zarine's lunches"),
 (7, 'Phone silent par tha', 'where the doctor was'),
 (7, 'Deep prajwalan by Dr Hemant Wadhwa', 'the lamp he lights himself'),
 (7, '28 ki raat meri aakhri night duty', 'the nurse is on the ward that night'),
 (7, '29 ko main bhi poochhunga', 'the father says he will come'),
 (7, 'One line only.', "Ira's small thing: the box of 2016"),
 (7, 'To us se poochh lena', 'Maa says how the season ends'),
 (8, 'Naam maine kaat diya hai', 'the name is blacked out'),
 (8, 'Ek ladki ne. Naam nahi pata.', 'the girl who held her hand'),
 (8, 'Linked 14 June 2021', 'the second channel'),
 (8, 'CA sahab ka ladka', 'the computer is read from outside'),
 (8, 'Gaadi gali ke bahar rukti hai', 'who recharges the number'),
 (8, 'client list', 'the box goes on a list that hangs on a board'),
 (8, 'har saal aapke hi daftar se aata hai', 'the thing leaves his own office'),
 (8, '29.2.2016, 6.05 pm', 'where he was on the leap day of 2016'),
 (8, 'Court: Ms ████, would you like some water?', 'the name, and who said it'),
 (8, 'Aaj uski barsi hai', 'the barsi'),
 (8, 'kal jab deep jale, to do kadam peeche rehna', 'the father warns the nurse'),
 (8, 'Barahven din uska naam Ganesh rakhna tha', 'the child is named'),
 (8, 'sava ek baje dhobi gate se', 'thirty-two minutes'),
 (8, 'mera kal utrega', "Ira's small thing: the nameplate"),
 (8, 'R. D\'Mello', "Rhea's appointment"),
 (9, 'Prosecution does not know', 'his expert was a guest'),
 (9, 'Roshan ka number', 'the second phone'),
 (9, 'Us par Raju Gupta ki ungliyon ke nishaan hain', "the boy's bottle was never picked up"),
 (9, 'woh paani thi', 'the decoy'),
 (9, 'Agli date 14 March', "Ira's small thing: the next date"),
 (9, 'Ban chuka hai', 'the ninth of March is already built'),
 (9, 'nayi strip Saturday ko', 'the strip for the last week'),
 (9, 'Adalat ke do haath hote hain', 'two hands'),
 (9, 'Aur jo dekh kar chup rahe?', 'the charge of Episode 12, said early'),
 (9, 'In chaaron ko main ek-ek baar chhod chuki hoon', 'four people at a table, each cleared once'),
]
ledger += [
 (10, 'Is baar doosra haath mehfil mein khud hoga', 'the other hand was at the function itself'),
 (10, 'baayen se chaar jagah khaali, paanchvin se bhari', "the constable's own note of 19.30"),
 (10, 'sabse neeche ki qataar mein aakhri jagah aaj khaali hai', 'one bottle in, one bottle out'),
 (10, 'Uski service book mangwayi hai', 'the constable is kept, and watched'),
 (10, 'Sabki nazar ek hi taraf thi', 'everybody at the table was looking at the camera'),
 (10, 'To parde wali line kyun chhod gaya?', 'the line that was left on the wall to be read'),
 (10, 'Khud dhoondh lunga', 'Ratan starts looking for her'),
 (10, 'Unees minute', 'the prosecutor moves in nineteen minutes'),
 (11, '18.55 se pehle bahar nahi nikli', 'she never left the building on 8 February'),
 (11, '11.20 se 12.25 tak High Court ke Court 37 mein khadi thi', "Zarine's alibi for the shop"),
 (11, 'aur ek gaadi jiska driver neeche nahi utarta', 'the woman who keeps the number alive'),
 (10, 'Guest of Miss Z. Engineer: Adv. N. Bhave', "Zarine's lunches"),
 (10, 'Thank you for telling me, Zarine', 'the prosecutor knew on the night'),
 (10, 'Madam boli: tum jao, ladki subah aayegi', 'what she told the driver'),
 (10, 'Rhea was the first', 'the same spoon, given to three interns'),
 (10, 'tasting on the 4th, as always', 'she fixes her own occasion'),
 (10, 'Is baar padh lijiyega', "Ira's small thing: the index he did not read"),
 (10, 'Hamare saamne unhone ghar phone kiya', 'both juniors were in the room when the spoon was sent for'),
 (10, 'Sarkari vakeel aayega aur mera naam galat padhega', 'the hand asks for the fifth chair'),
 (10, 'In twelve years nobody has asked what I said to the driver', 'the driver, said early'),
 (11, 'Mujhe mat batao.', 'what he told Ratan in 2016'),
 (11, 'Pehla tukda tumhara', 'the second card'),
 (11, 'pouch, velvet, with spoon, silver, 1', 'the thing is written down and let in'),
 (11, 'Teesri baar wahi tokri', 'the tray, a third time'),
 (11, 'Aankh wahi dekhti hai jo use dekhne ko bola gaya ho', 'the eye sees what it is told to look at'),
 (11, 'Aaj pehli baar darr laga', 'the carrier who knows nothing'),
 (11, 'Pehli posting: Karjat thana', "the constable's first posting"),
 (11, 'Gawde apne kamre par nahi hai', 'the constable is missing'),
 (11, 'apna jurm, apne kaagaz par', 'his signature does not strike his own name'),
 (11, 'we are waiting for her to choose the name', 'the child who is to be named'),
 (11, 'Samay usne khud chuna hai', 'she fixed the minute herself'),
 (11, 'Nayi strip aapke bag ki side pocket mein rakh di hai', 'the strip for the last week arrives'),
 (11, "Byculla, working women's hostel", "Ira's small thing: the new address"),
 (11, 'Us ladki ke ghar mein uske baad ek hi vyakti bacha', 'one person was left in that house'),
 (11, 'Subah saat honge', 'the seventh name is announced'),
 (11, 'pakde jaane ke liye hi bheja gaya tha', 'the box was the bait'),
 (12, '7. Ira Deshmukh — 6 March. Usne jaana, aur chup rahi.', 'the seventh name'),
 (12, '21 ki raat Di ne mujhe bataya tha', 'what she knew, in her own words'),
 (12, 'Maine bas ek baat poochhi thi: pakka?', 'the one thing she asked Rhea'),
 (12, 'Main camera ki taraf dekh rahi thi', 'her true answer about the table'),
 (12, 'Is adalat ne ilzaam mein koi saal nahi likha', 'no year in the charge'),
 (12, 'chaudah saal ki ladki likhna jaanti hai', 'a girl of fourteen who could write'),
 (12, 'Is adalat ne us samay ke baare mein kuch nahi poochha', 'the alibi is for the wrong time'),
 (12, 'woh naam is roznama mein nahi likha jayega', 'the court will not list the prosecutor'),
 (12, 'Bachav paksh apni daleel sambhal kar rakhe', 'he will need this argument'),
 (12, '2018 se pehle ke kaagaz mangwa rahi hoon', 'her papers before 2018 are sent for'),
 (12, 'Samar, ek ladki ko tumhare paas bhej raha hoon', 'who sent her'),
 (12, 'unatalis minute', 'thirty-nine minutes unseen'),
 (12, 'Gawde ka phone 19.20 par phir chalu hua tha', 'the missing constable is near'),
 (12, 'The ink has run in one corner', 'the page was written by hand'),
 (12, 'he used to think of that as tidiness', 'everything she gave him was typed'),
 (12, 'I keep her page in my prayer book', 'the one page in her own hand'),
 (12, 'apne aap likha kaagaz chahiye', 'the lab wants natural handwriting'),
 (12, 'Small upright letters, written fast', 'the page is in the hand of the cards'),
 (12, 'Kyunki usne bhi kisi ko ek hi din diya tha', 'why one day'),
 (12, 'Aap roz nahi padhte', 'the judge writes every morning'),
 (12, 'Yeh forward nahi hai', 'the judge types'),
 (12, 'Ira kal aayegi, sir?', "Philomena's Sunday call"),
 (12, 'Woh ladki jaanti hai ki yeh log kaun hain', "Ratan's reading of the charge"),
]
for n, s, label in ledger:
    if n in raw:
        check(f'EP{n} carries the clue: {label}', s in raw[n])
ledger13 = [
 (13, 'Naam badalne se nadi ka raasta nahi badalta', "the judge's forward answers the day"),
 (13, 'Is adalat ne aaj ke liye kuch nahi bheja hai', 'nothing comes'),
 (13, 'the iron spiral stair at the back', 'the back stair, said early'),
 (13, 'Aaj chhe tareekh hai. Aapki nau hai.', 'the tea'),
 (13, 'a pair of flat brown sandals, size five', 'three pairs on the landing'),
 (13, 'Is baar har goli par tareekh likhi hai', 'the dates on the tablets'),
 (13, 'ek haath, ek kalam', 'the lab on the page'),
 (13, 'chaandi ki muhar ka saal 2014', 'the second report: the hallmark'),
 (13, 'Pooja Kripalani: Mr Kapoor, it is done.', 'a child is named on the sixth'),
 (13, '"Godavari."', 'his mother asks the name'),
 (13, 'Nadi rukti nahi', 'a river'),
 (13, 'Jay ka niyam 13 · "Khoon."', 'rule thirteen'),
 (13, 'Dattak-patra, registered, Nashik, 6 March 2017', 'why the sixth'),
 (13, 'Pehla: V. S. Rege, nivrutt nyayadhish', 'the first witness to the deed'),
 (13, 'Aaj uska doosra janamdin hai', 'her second birthday'),
 (13, 'Maine tumhe pehle kahin dekha hai', 'Ratan has seen that face'),
 (13, 'Tareekh kisne likhi hai?', 'his mother asks who wrote the dates'),
 (13, 'even from your two juniors at Worli', 'who gave a child that name'),
 (1, 'The lamp goes on before he rises', 'the lamp, on the first morning'),
 (9, 'Batti maine nahi jalayi. Woh aapki hai.', 'his junior will not light it'),
 (12, 'with one hand on its lamp', 'the lamp, in the album'),
 (14, 'Kursi 2: V. S. Rege. Kursi 3: Nandini Bhave.', 'the defence puts two names in the record'),
 (14, 'chaar log reh jaate hain', 'why the bench keeps its own rule'),
 (13, 'Roz raat nau baje, mere haath se', 'the giver who knows nothing'),
 (13, 'Beeti tareekh ki goli nahi lete', 'a date that has passed'),
 (13, 'Jay ka niyam 14 · "Chup."', 'rule fourteen'),
 (13, 'Yeh number mera hai. Adalat ka nahi.', 'the number ending 417 is hers'),
 (13, 'aapne uska naam liya tha, isliye aapko likh rahi hoon', 'what a girl of fourteen wrote'),
 (13, 'Main maaf nahi karna chahti thi', 'why'),
 (13, 'Bottle maine rakhi', 'she says it'),
 (13, 'Main, Gauri Salunke', 'the one paper that strikes a name'),
 (13, 'Taameel nahi hui. Yeh adalat ek naam par do baar tareekh nahi lagati.', 'the date passes'),
 (13, 'Jagah: pitch chhe', 'the summons'),
 (13, 'katghare mein do din maine wahi chehra dekha tha', 'Ratan knows the face'),
 (14, 'Aaj forward nahi bhej raha', 'the judge types a third time'),
 (14, 'Darwaze ki patti: V. S. Rege', 'the thirty-nine minutes'),
 (14, 'Is baar use kisi ne nahi bataya tha ki kya dekhna hai', 'the constable watched the right thing'),
 (14, 'Jay ka niyam 15 · "Sawaal."', 'rule fifteen'),
 (14, 'Tumhe saboot chahiye, ya sach?', 'proof or truth'),
 (14, 'Paanch number par unki missus', 'the widow typed at table five'),
 (14, 'Panna angoothe se daba kar rakhti thin', 'the thumb'),
 (14, 'pitch 5 (Mrs Sawant)', 'the office paid her'),
 (14, 'Yahi baithta hai gaadi mein', 'the woman with the car'),
 (14, 'Aap phone dekh rahe the', 'the bench by the gate'),
 (14, 'Jo haare, woh chaar the', 'who made the court'),
 (14, 'ab main apne naam se jiyungi. Tab se woh sirf likhti hai', 'chair one, in the court\'s own words'),
 (14, 'Mulzima: Gauri Salunke, urf Ira Deshmukh', 'the court gives her name back'),
 (14, 'Haath tareekh nahi chunta. Usne chuni.', 'the charge'),
 (14, 'P.W. 1 ka naam Godavari Salunke tha', 'he says the name'),
 (14, 'Yeh is adalat ki chook hai', 'the bench owns 20.39'),
 (14, 'Yeh adalat aaj apne hi niyam se haari hai', 'he can still win'),
 (14, 'Khaali kursi bhi ek bayan hoti hai', 'an empty chair'),
 (14, 'Aunty ke haath se nau tareekh wali mat lena', 'the hand disarms her own thing'),
 (14, 'squares the pages against the table with the flat of her thumb', 'the typist'),
 (14, '01.10 ki aakhri Virar local', 'the last train to Vasai'),
 (14, 'lights the lectern lamp, as he has before every argument for twenty years', 'the place is on a card'),
 (14, 'Lights and sound: Kale Light & Truss', 'who wired the room'),
 (14, 'Khade hone se pehle mez ki batti jalate the', "his father's lamp"),
 (14, 'Aapka gown press ho kar aa gaya hai', 'she presses his gown'),
 (14, 'uski patni ka naam kya tha? Is baar subah chhe baje tak nahi', 'the first question again'),
 (15, 'Har subah ek nayi tareekh le kar aati hai', 'the forward of the first morning'),
 (15, '6. Samar Kapoor — 9 March. Raat nau baje.', 'his date carries the minute'),
 (15, 'Nau tareekh wali. — P', 'she reminds him of the ninth tablet'),
 (15, 'May 1997 to June 2011', 'fourteen years'),
 (15, 'Can start Monday.', 'he hired her in ten minutes'),
 (15, 'Ganesh Dattatray Kale', 'the child has a name on his plate'),
 (15, 'jis sawaal ka jawab kisi kaagaz mein na mile', 'the question was never for paper'),
 (15, 'Jawab aap roz dete rahe. Sawaal aaj pehli baar poochha hai.', 'he asks'),
 (15, 'The 9 is in blue: small, upright, written fast', 'the thing, found on the day'),
 (15, 'Nau ki jagah khaali chhodi', 'who left the ninth place empty'),
 (15, 'Batti ab jalegi hi nahi', 'the place, made safe'),
 (15, 'Subah tak aapne poochha nahi tha', 'why she reminded him that morning'),
 (15, 'Poochh kar diya jaata hai', 'how the first question is answered'),
 (15, 'Ek pech kholne ke liye ek pechkas', 'why the police need him to name the place'),
 (15, 'Sahi sawaal par ek sach jawab banta hai', 'the last rule'),
 (15, 'Yeh dekhne ke liye ki aap kab poochhenge', 'sixteen years'),
 (15, 'batti aap khud bujha dijiyega. — Philomena', 'she signs her name'),
 (15, 'Uska naam Godavari Salunke tha', 'the name, in Court Room 6'),
 (15, 'Nyay ne chhathi line apne haath se kaati hai', 'the judge strikes it himself'),
 (15, 'Jis haath ne di, use kuch pata nahi tha', 'the giver'),
 (15, 'Yeh wali kahan lagaun, ab samajh aa gaya', 'the album'),
 (15, 'Aur kal raat aapne phir tablet nahi li. — P', 'the typing has not changed'),
 (15, 'Is adalat mein paanchvi kursi nahi hai', 'a court of one'),
 (15, 'this number is no longer on WhatsApp', "the court's own date"),
]
for n, s13, label in ledger13:
    if n in raw:
        check(f'EP{n} carries the clue: {label}', s13 in raw[n])
import re as _re
for n in (4, 5, 6, 7, 8, 9, 10, 11):
    if n in raw:
        vis = [l for l in raw[n].split('\n') if not l.startswith('# ')]
        own = [l for l in vis if _re.match(r'\d\d:\d\d Ira:', l)]
        named = [l for l in vis if _re.search(r'\bIra\b', l)]
        check(f'EP{n} keeps Ira in sight', len(named) >= 1, str(len(named)))
        court = [l for l in vis if ('~Khata:' in l or '••001:' in l or '••417:' in l) and _re.search(r'\bIra\b|Deshmukh', l)]
        check(f'EP{n}: the court never names Ira', len(court) == 0, str(len(court)))
        tools = [l for l in vis if l.startswith('? ') and _re.search(r'COMPARE|GHADI|TALAASH|JIRAH', l) and _re.search(r'\bIra\b|Deshmukh', l)]
        check(f'EP{n}: Ira is not the subject of a puzzle', len(tools) == 0, str(len(tools)))
        case = [l for l in own if _re.search(r'police|Kamat|Kale|bottle|adalat|tareekh|lab |camera|Kunal|Sethi', l, _re.I)]
        check(f'EP{n}: Ira never asks about the case', len(case) == 0, str(len(case)))
        check(f'EP{n}: she is not written out', 'Nashik pahunch' not in raw[n] and 'your two juniors' not in raw[n] and 'ja rahi hoon' not in ' '.join(own))
if 12 in raw:                         # the court names her in Episode 12, once, and she still asks nothing
    vis = [l for l in raw[12].split('\n') if not l.startswith('# ')]
    own = [l for l in vis if _re.match(r'\d\d:\d\d Ira:', l)]
    court = [l for l in vis if ('~Khata:' in l or '••001:' in l or '••417:' in l) and _re.search(r'\bIra\b|Deshmukh', l)]
    check('EP12: the court names Ira exactly once, on the roznama', len(court) == 1 and '7. Ira Deshmukh' in court[0], str(len(court)))
    check('EP12 keeps Ira in sight', len(own) >= 6, str(len(own)))
    case = [l for l in own if _re.search(r'police|Kamat|Kale|bottle|adalat|tareekh|lab |camera|Kunal|Sethi', l, _re.I)]
    check('EP12: Ira never asks about the case', len(case) == 0, str(case[:2]))
    check('EP12: Ira asks nothing at all', not any('?' in l.split('Ira:', 1)[1] and 'pakka?' not in l for l in own), str([l for l in own if '?' in l][:2]))
    check('EP12: +91 ••417 is silent', '••417:' not in raw[12])
if 13 in raw:                         # her office phone is off all day; she writes at night from her own number
    vis = [l for l in raw[13].split('\n') if not l.startswith('# ')]
    check('EP13: nothing is typed from her office phone', not any(_re.match(r'\d\d:\d\d Ira:', l) for l in vis))
    w417 = [l for l in vis if _re.match(r'\d\d:\d\d \+91 ••417:', l)]
    check('EP13: +91 ••417 writes only at night, from the next room', len(w417) >= 8 and all(l[:2] in ('22', '23') for l in w417), str(len(w417)))
    court = [l for l in vis if ('~Khata:' in l or '••001:' in l) and _re.search(r'\bIra\b|Deshmukh|Gauri|Salunke', l)]
    check('EP13: the court does not name her on her date', len(court) == 0, str(court[:1]))
    check('EP13: she asks nothing in writing', not any('?' in l.split('••417:', 1)[1].replace('pakka?', '') for l in w417), str([l for l in w417 if '?' in l][:2]))
if 14 in raw:
    vis = [l for l in raw[14].split('\n') if not l.startswith('# ')]
    court = [l for l in vis if '~Khata:' in l and 'Gauri Salunke' in l]
    check('EP14: the court gives her own name back, at the hearing', len(court) >= 1 and court[0].startswith('00:'), str(court[:1]))
# Her sister's name: nobody's message ever carries it. It reaches the phone only when the defence says it.
typed = [(e['n'], x['line']) for e in eps for x in e['items'] if x['t'] == 'msg' and 'Godavari' in x['text']]
check("nobody ever sends the dancer's name in a message", not typed, str(typed[:3]))
first = min((n for n in raw if 'Godavari' in raw[n]), default=None)
check("the dancer's name is first heard in Episode 13", first in (13, None), str(first))
if 15 in raw:                         # the finale: every ending is a block that ends on its own lock screen
    it15 = [e for e in eps if e['n'] == 15][0]['items']
    locks = [i for i, x in enumerate(it15) if x['t'] == 'notif']
    check('EP15 has nine lock screens, one for each way it can end', len(locks) == 9, str(len(locks)))
    check('EP15: every lock screen closes its own ending', all(it15[i + 1]['t'] == 'branch_end' for i in locks))
for e in eps:
    if e['n'] != 2:
        check(f"EP{e['n']} shows the 21.00 tablet reminder", 'Reminder · "Tablet"' in raw[e['n']])
# Fair play: for each puzzle in Episodes 7 to 9, what answers it is on the phone before the question is asked
order = ''.join('\n@@EP%d@@\n' % n + raw[n] for n in sorted(raw))
fair = [
 # Episode 13
 ('? Swipe on the photograph of the page and attach a pin. The lab has been', ['Kunal ke liye. Satrah saal. Pehla ghoont tumhara.', 'Maya ke liye. Pachees saal. Pehla tukda tumhara.']),
 ('? GHADI · A silver tasting spoon, hallmarked 2014', ['I gave one like it to each of the three interns who lasted a year', 'Rhea was the first', 'chaandi ki muhar ka saal 2014']),
 ('? TALAASH · A name of eight letters', ['Deposition of P.W. 1: ████████ ███████', 'Naam maine kaat diya hai', '"Godavari."']),
 ('? TALAASH · "Woh zinda kyun hai?"', ['Is adalat ne aaj ke liye kuch nahi bheja hai', 'Adalat ke do haath hote hain', 'ek haath, ek kalam']),
 # Episode 14
 ('? TALAASH · "Pitch chhe."', ['pitch 6 (A. R. Sawant)', 'Jagah: pitch chhe']),
 ('? TALAASH · How did that judge answer a girl of fourteen', ['Dattak-patra, registered, Nashik, 6 March 2017', 'Pehla: V. S. Rege, nivrutt nyayadhish']),
 ('? JIRAH · The fifth chair.', ['Kabool kaafi nahi hota', 'Haath tareekh nahi chunta. Usne chuni.', 'Jo intezaam bachav paksh dhoondh le']),
 ('? JIRAH · "Usne jaana, aur chup rahi." She did. Who else knew', ['At 21.31 I rang Nandini from the car park', "Rhea's message of 20.39", 'Rhea, tum yeh nahi karogi']),
 ('? JIRAH · A rule that was never published.', ['Bachav paksh ke liye teen niyam', 'Haath tareekh nahi chunta. Usne chuni.']),
 # Episode 15
 ('? TALAASH · The first question, again.', ['Anjali Ashok Sawant, patni', 'Yeh woh naam hai jo use diya gaya tha', 'pitch 5 (Mrs Sawant)']),
 ('? TALAASH · The card for tonight.', ['lights the lectern lamp, as he has before every argument for twenty years', 'Lights and sound: Kale Light & Truss', 'Khade hone se pehle mez ki batti jalate the', 'Ban chuka hai']),
 ('? TALAASH · Every date had a thing', ['Roz raat nau baje, mere haath se', 'Tareekh kisne likhi hai?', 'Reminder · "Tablet"']),
 ('? TALAASH · "May 1997 to June 2011."', ['Ashok va Anjali. 11-5-97.', 'Dinank 03.06.2011', 'pitch 5 (Mrs Sawant)', 'ab main apne naam se jiyungi']),
 ('? "Us kamre mein aap apne haath se kya karte hain, har baar?"', ['lights the lectern lamp', 'Lights and sound: Kale Light & Truss']),
 ('? "Us din aapke ghar mein kya aaya, ya kya badla?"', ['Is baar har goli par tareekh likhi hai', 'Roz raat nau baje, mere haath se']),
 ('? JIRAH · "Us raat main hospital mein tha.', ['Calls to \'Dr HW\': 01.52, 02.05, 02.19']),
 ('? GHADI · "Upar cabin mein tha."', ['03.50 Called, attended', 'Calls to \'Dr HW\': 01.52, 02.05, 02.19, 02.40, 03.12, 03.40', 'four hundred metres']),
 ('? TALAASH · For whom did he type his last page?', ["For S.K. Must be today."]),
 ('? GHADI · Two birds went out by telephone', ['17:49 Advait: Sir, note kar liya', '17:56 Zarine: For the record', 'conference room mein hoga', 'treat everything on this phone as read']),
 ('? TALAASH · The card says 6.00 lamp, 6.10 felicitation.', ['6.00 pm: Deep prajwalan', '34 years']),
 ('? TALAASH · Thirty-eight pages came at 22.04.', ['in lines that begin "Court:"', 'five questions that begin "A.P.P.: Ms']),
 ('? GHADI · 01.12 at the dhobi gate', ['sava ek baje dhobi gate', 'the matron turns the key', 'Hall mein aaj raat Tambe aur Shinde rahengi']),
 ('? Swipe on "Karjat tak jaoge"', ['Jo mulzim apna jurm kanoon ke saamne likh kar maan le']),
 ('? Swipe on "Some entries in the chart were made retrospectively', ['02.00 to 02.20 Round: all six beds seen by me']),
 ('? TALAASH · Where does this man go on the morning after', ['Dafan: bal dafanbhoomi, Sewri. Patti: 117/2014']),
 ('? GHADI · The boy set his bottle in the second filled place', ['baayen se doosri bhari jagah', '19.30 PC Gawde looks over the crate', "20.53 to 20.57 D'Mello, Deshmukh, Anaya, the caterer's boy and PC Gawde at the crate table", 'Us par Raju Gupta ki ungliyon ke nishaan hain', 'In the crate at midnight: 19']),
 ('? TALAASH · Where were you at six in the evening on 29 February 2016?', ['29.2.2016, 6.05 pm']),
 # Episode 10
 ('? JIRAH · "The man who builds them is in a lock-up', ['wahan jagah nahi thi, cheez thi', 'Doosre ko maine bhi kabhi nahi dekha']),
 ('? JIRAH · "Photo ke samay main khambe ke paas thi."', ["a crate of water bottles, a constable's elbow", 'Photo ke samay main khambe ke paas thi. Crate meri peeth ki taraf thi.']),
 ('? GHADI · Her page, 19.30. The lab says the fifth bottle', ['baayen se chaar jagah khaali, paanchvin se bhari', 'Us par Raju Gupta ki ungliyon ke nishaan hain', "20.53 to 20.57 D'Mello, Deshmukh, Anaya, the caterer's boy and PC Gawde at the crate table", 'baayen se doosri bhari jagah']),
 ('? JIRAH · He has put two things on the table: your fingerprints', ['baayen se chaar jagah khaali', "20.53 to 20.57 D'Mello, Deshmukh, Anaya", 'Hotel ka camera, 21.22']),
 ('? JIRAH · "To lunch."', ['Guest of Miss Z. Engineer: Adv. N. Bhave']),
 ('? TALAASH · Zarine told Nandini Bhave at 21.31 on the 22nd.', ['maine diary agle din dekhi', 'At 21.31 I rang Nandini from the car park']),
 ('? TALAASH · One car, two people, two sentences.', ['Madam boli: tum jao, ladki subah aayegi', "'Dancer ko rok lena. Gaadi baad mein jayegi.'", "Party's signature: M. Kripalani"]),
 # Episode 11
 ('? Swipe on "I do not write" and attach a pin.', ['She only did what I told her to', '4) Faisla: doshi']),
 ('? Swipe on the photograph and attach a pin.', ['Kunal ke liye. Satrah saal. Pehla ghoont tumhara.']),
 ('? Swipe on "ladki ne khud kaha tha ki woh subah chali jayegi"', ['Madam boli: tum jao, ladki subah aayegi', 'Maine uska haath pakad kar roka tha. Woh apni marzi se nahi ruki thi.']),
 ('? TALAASH · Whom did Ratan Bhatia pay?', ['Ladki ka chacha maan gaya', '24 Feb 2016 ME: Mujhe mat batao.']),
 ('? TALAASH · The police have the thing the court tied a card to.', ['pouch, velvet, with spoon, silver, 1', 'that I did not taste first off it', 'aapke reception ki tokri mein rahin', 'Jo haath tumhe dikhaya jaye, woh kaam nahi kar raha hota', 'jo mulzim apni aadat se khud munh tak le jaata hai', 'Tomorrow at seven. Not before.', 'Aankh wahi dekhti hai jo use dekhne ko bola gaya ho']),
 ('? Seven minutes. Everything on that table was bought', ['a silver teaspoon lying on its velvet pouch', 'Mithai Tambe khud Khar ja kar counter se kharidegi']),
 # Episode 12
 ('? JIRAH · "Usne jaana, aur chup rahi." One plea, one paper.', ['21 ki raat Di ne mujhe bataya tha', 'Janm 14 August 2002', 'Card in 17.44. Door next opened 18.21', 'At 21.31 I rang Nandini from the car park', 'Tareekh khaali nahi rehti']),
 ('? "To aap kya karte?" Everybody left in that group is reading, and since this morning that includes her.', ['Rhea, tum yeh nahi karogi. Tumhe andaza hai mera kya hoga', 'Theek kar do, Rhea. Jo hoga, dekha jayega.']),
 ('? "To aap kya karte?" Everybody left in that group is reading, and since this morning she is one of them.', ['Rhea, tum yeh nahi karogi. Tumhe andaza hai mera kya hoga']),
 ('? TALAASH · A signature is not a hand.', ['Chaar line likh li hain', 'After communion Ira goes up with a folded page and reads four lines for Rhea', 'I keep her page in my prayer book', 'The ink has run in one corner', 'apne aap likha kaagaz chahiye', 'naya pata daftar ke register mein likhwa diya hai']),
 ('? Swipe on the photograph of the page and attach a pin.', ['Kunal ke liye. Satrah saal. Pehla ghoont tumhara.', 'Maya ke liye. Pachees saal. Pehla tukda tumhara.', 'small upright handwriting, fast', 'small upright letters, written fast']),
 ('? TALAASH · Who sent her to your office, and what did he send you at six this morning?', ['Samar, ek ladki ko tumhare paas bhej raha hoon', 'Chup rehna bhi ek jawab hota hai']),
]
for prompt, needs in fair:
    at = order.find('\n' + prompt) + 1
    missing = [x for x in needs if not (0 <= order.find(x) < at)]
    check('fair play: ' + prompt[2:52], at > 0 and not missing, str(missing) if at > 0 else 'prompt not found')
tools = sum(1 for e in eps for x in e['items'] if x['t'] == 'choice' and
            any(k in x['prompt'] for k in ('COMPARE', 'GHADI', 'TALAASH', 'JIRAH')))
check('COMPARE, GHADI, TALAASH and JIRAH are used 3+ times an episode on average', tools >= 3 * len(eps), str(tools))
cards = sum(x['t'] == 'event' and x['text'].startswith('Jay ka niyam') for e in eps for x in e['items'])
check('rule cards shown so far match the season map', cards == {3: 3, 6: 7, 9: 10, 12: 12, 15: 15}.get(len(eps), cards), str(cards))


# No passage is printed twice on one path. (On 24 December 2026 a patch that ran twice doubled three passages, and a test reader found them.)
for e in eps:
    seen, cond, dups = set(), 'MAIN', []
    for x in e['items']:
        if x['t'] == 'branch': cond = x['name']; continue
        if x['t'] == 'branch_end': cond = 'MAIN'; continue
        txt = x.get('text') or x.get('prompt') or ''
        if len(txt) < 60: continue
        if (cond, txt) in seen: dups.append(txt[:60])
        seen.add((cond, txt))
    check(f"EP{e['n']}: no passage is printed twice on one path", not dups, str(dups[:2]))

print()
print('EP  title                 words  msgs pins proof other-choices')
for r in rows:
    print(f'{r[0]:<3} {r[1]:<21} {r[2]:>5} {r[3]:>5} {r[4]:>4} {r[5]:>5} {r[6]:>6}')
print(f"ALL {'':<21} {sum(r[2] for r in rows):>5} {sum(r[3] for r in rows):>5} "
      f"{sum(r[4] for r in rows):>4} {sum(r[5] for r in rows):>5} {sum(r[6] for r in rows):>6}")
print('\nFAILS:', fails)

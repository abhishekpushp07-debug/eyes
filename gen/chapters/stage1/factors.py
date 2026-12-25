"""The 120 factors: ten parts of DNA-RULES part J, twelve factors each. Number, short name for the owner (Hinglish), what is asked."""
PARTS=["Suspense ka engine","Logic aur imaandari","Khiladi ka haath","Log jinse pyaar ho","Prem kahani aur teesra aadmi",
"Jagah: andheri par sundar","Glamour aur naach","Behaav: makkhan jaisa","Aakhri pal aur agla chapter","Phone, bhasha aur likhai"]
F={}
def add(part,rows):
    for i,(name,ask) in enumerate(rows): F[(part-1)*12+i+1]=(name,ask)
add(1,[
("Season ka ek sawaal","Is there one question that carries all fifteen chapters, and can the player say it in his own words from Chapter 1 to the last minute?"),
("Har chapter ka apna sawaal","Has every chapter a question of its own, twelve words or fewer, that really drives what the player does in it?"),
("Har jawab ek bada sawaal kholta hai","Does every answer cost something and open a larger question, so that he wants to know more and go deeper, chapter after chapter? Go through all fifteen."),
("Har chapter kuch sach me batata hai","Does every chapter truly answer something, or does one only postpone?"),
("Khule sawaal ginti me","At every point, are there at most four large questions in his head, with the smaller ones hidden inside them?"),
("Hamesha teen log shak me","At the end of every chapter, are at least three suspicions alive, the truth among them from the first third on, never the loudest name and never the one nobody mentions?"),
("Palat khiladi ke haath se","Do the reversals come from evidence that the player himself has touched, and not from somebody telling him?"),
("Palat jo koi soch na sake","Name the season's great turns. For each: what does every player expect, what does a clever player expect, and is the turn beyond both, with three earlier moments that now mean something else?"),
("Khiladi ko pehle pata","In each chapter, does the player see a danger or a truth before the people do, and does he then have to watch them talk about food?"),
("Khatra badalta hai","Does the danger grow by kind (a life, a name, a trust, what somebody believes about himself) and not only by size?"),
("Saamne wala bhi chaal chalta hai","In every chapter, does the other side do something of its own, for its own reason, that makes sense when one learns of it later?"),
("Ghadi jo dukhti hai","In every chapter something presses. Does he see it come closer in things, with something to do meanwhile and too little time for two good things?"),
])
add(2,[
("Har bade sach ke teen suraag","Take every great truth. Has it three clues that do not depend on each other, of different kinds, in different chapters?"),
("Suraag dikhta hai, dobara milta hai","Is every clue seen by the player before it is needed, in a place where he can find it again? Name each one that is not."),
("Kuch pehle se nahi khulta","Is any truth given away, in what the player sees, before the chapter that pays it?"),
("Doosra haath: imaandar aur chaunkane wala","The second hand. Could a good player have known, and is he sure no earlier than just before? At the reveal, does he say \"of course\"?"),
("Khata kaun hai: imaandar aur chaunkane wala","The one who keeps the court's book. Could a good player have known, and is he sure no earlier than just before? At the reveal, does he say \"of course\"?"),
("Plan bina kismat ke","Left alone, would the plan of the guilty succeed without luck and without the author's help? Where does luck carry it?"),
("Mujrim ka din","Hour by hour: can each of the guilty be where he or she has to be, in every chapter?"),
("Koi bewakoof nahi","At every turn: why do they not simply call, ask, leave, or go to the police? Is anybody blind or careless only because the plot needs it? And does chance ever help the heroes?"),
("Kisko kab se kya pata","Does anybody say or do something that he cannot know yet? Is the difference between what the player knows and what this person knows kept clean?"),
("Tareekh, ghante, umar, doori","Do the days of 2028, the hours, the ages, the years since each event and the ways across the city agree, everywhere?"),
("Wajah sachchi hai","For each of the guilty: is the reason clear, strong and human, so that a decent player says: in that place, I might have? Why this victim, why now, why in this way?"),
("Galat shak ka bhi apna sach","When a wrong suspect is cleared, does the player learn something true about that person instead, and does it matter?"),
])
add(3,[
("Pehle minute me kaam","In every chapter, does the player do something of his own within the first minute?"),
("Ek bada kaam jo uska apna hai","Has every chapter one central act of the player that matters and that nobody could do for him?"),
("Kaam badalte rehte hain","Across the season, do the acts differ (find, compare, prove, choose, call, search, listen, wait)? Do two chapters run on the same act?"),
("Faisle jo asli hain","Does something follow from every choice that he will feel, and is no choice false?"),
("Jeet jo jeet rehti hai","Does he keep what he wins? Is a victory ever taken back or made worthless later?"),
("Haar jo sikhati hai","When he is wrong, does the story go on, does it cost him something, and does he learn that he was wrong without feeling a fool?"),
("Bojh","How much must he hold in his head in one chapter: names, objects, times, places, rules? Count it for every chapter. Can an ordinary player in his twenties, after a day's work, carry it?"),
("Paheli jo dekhne se khulti hai","Can every puzzle be solved by looking and thinking with a thumb, and not by guessing or by knowledge from outside?"),
("Khiladi hoshiyar mehsoos kare","At least once in each chapter, does he understand something by himself, and does the story let him have that moment without explaining it?"),
("Teeno raaste poore","Follow a good, a middling and a bad road from Chapter 2 to the end. Is each a whole story, without a hole, and worth playing?"),
("Lambai aur saans","Is there room for each chapter in 42 to 45 minutes, with a rhythm of doing, reading and feeling?"),
("Ant usi ke haath ka","On each road, does he understand at the end which of his own deeds brought him there?"),
])
add(4,[
("Mysa","Her want, her fear, her contradiction, her habit, what she is good at. Does one love her although she did what she did? Does she earn her last evening?"),
("Abhishek","His want, his fear, his contradiction, his habit, what he is good at. Is he a man with a fault, or only charming?"),
("Vikrant","His want, his fear, his contradiction, his habit, what he is good at. Does one come to love the rudest man in the story, and by which steps?"),
("Ira","Does one love her before, during and after the truth? Is her care real and her deed unforgivable at the same time, and can one feel both?"),
("Maa","Is she a person with a will and a secret of her own, or a warm voice with a pressure cooker? What does the season owe her?"),
("Revaa","Does one miss her when she dies? Is she alive in the chapters before, by things that only she would do?"),
("Philomena","When it is known who she is: do all her small lines hurt now? Is she a person one could have been?"),
("Baaki log","Lata, Datta, Gawde, Kunal, Rege, Bhave, Zarine, Advait, Mini, Sai, Mrs Raizada, Ratan, Raju, Tanvi and the rest: has each one line of engine and one moment of grace? Is any of them a stock figure? Which could the player not tell apart?"),
("Pehle pyaar, phir khatra","Before each danger, is there a minute in which this person is funny, clumsy, generous or good at something?"),
("Badlaav","Are the three leads other people at the end, and can one name the step at which each of them changed?"),
("Gunaah aur izzat","The assault, the deaths, the guilt of the living: are they treated with truth and dignity, never shown, never used for shock, never preached about? Does the story leave the judgment to the player?"),
("Kiski yaad aayegi","When it is over, whom and what will the player miss? Will people in their twenties love these people, as the owner wants above everything else?"),
])
add(5,[
("Pandrah kadam","Has the road of love one clear, small, different step in each chapter? Name the ones that repeat or do nothing."),
("Har kadam ki keemat","Is every step paid for by somebody, with something that hurts?"),
("Woh bhi deti hai","Does she give as well as take? What does she do for him, and does it cost her enough?"),
("Uska jhooth aur toot","His silence about what he knew, the landing, the break: is it built from the beginning, does it hurt both, is it neither excused too fast nor blown up?"),
("Phone ki apni bhasha","Does love live in typing that stops, drafts, a deleted line, a photo that does not come, a missed call, and is each used once and well?"),
("Do baje ki thali aur \"khaya?\"","The daily habits of these two: the plate, the stars, \"Noted.\", the bill, the tea. Do they grow, change their meaning and break at the right moment?"),
("Jo kaha nahi jaata","Is what matters most never said aloud, and is the one time he says her name worth the wait?"),
("Teesra aadmi","Does the Inspector's love show as professional decisions that are slightly wrong, never as melodrama? Does he lose with dignity, and does it cost him something real?"),
("Do aadmi","Between the two men: from the needle to the lock-up to the seat in the last row. Is it as good as a love story of its own?"),
("Khiladi ka dil","Does the player hope for these two and fear for them? Has he a hand in it himself, by choices he feels in his stomach?"),
("Pyaar aur case ek hi dhaaga","Does every step of love change the case, and the case the love? Or do they run beside each other?"),
("Pyaar ke teen ant","Saath, Udhaar, Akeli: is each earned, honest and moving, and does one understand why one got it?"),
])
add(6,[
("Har chapter me do tasveerein","Has every chapter two places that stay in the mind as pictures, one of glamour and one intimate or decayed?"),
("Sabse bura, sabse sundar jagah","Does the worst thing in a chapter happen in its most beautiful place, or is it discovered there?"),
("Jagah hi saboot","Does something of every important place become evidence?"),
("Bombay jahan jaane ka mann kare","Is it this city and no other, true in its small things, a place one wants to walk into?"),
("Roshni ka safar","Is light used as part of the story: one warm light in the dark, the night without a moon and the almost full one, the first light and the last lamp?"),
("Andhera par sundar, taakatvar par naazuk","Dark, beautiful, powerful, graceful, all at once, across the whole season: the owner's own look. Where does it fall into the merely grim, and where into the merely pretty?"),
("Awaaz, khushboo, chhoti cheezein","Are the places more than sights? Sounds, heat, food, cloth, metal."),
("Ghar ke andar","The kitchen, the landing, the two-room quarter, the car, the cabin: are the small rooms as strong as the great ones?"),
("Court Room 6","The room that gives everything its name: is it there from the beginning, does it grow, and does the last evening get its power from it?"),
("Shehar ke asli din","Shivratri, Eid, the leap day, Women's Day, Holi: do the real days of the city change what happens, or are they only mentioned?"),
("Jagah jo laut ke aati hai","Do places that come back (the causeway, the rocks, the landing, the wedding lawn) mean something else the second time? Is any place only used again?"),
("Tasveer ban sakti hai","Can these places be made as pictures for a phone, by people who have only this page to go by?"),
])
add(7,[
("Har chapter me woh duniya","Is the world of film, parties and dance touched in every chapter?"),
("Bada scene jahan kahani palte","At least in every third chapter: a full set piece in that world in which the plot turns, because something is taken, hidden, exchanged or seen there. Name each and what turns in it."),
("Juhu ki shaadi ka hisaab","The wedding of Chapter 1: do its films, pictures and guests go on giving until the end?"),
("Beech ka naach","The night on the dance floor in the middle of the season: does the plot turn on it, and is it a joy?"),
("Naach hi saboot","Does a step, a count or a rehearsal prove something that nothing else could?"),
("Film ke andar suraag","Are the clues inside films, photographs, lists, playlists and costumes varied, findable and fun? The owner: \"clues ke videos\"."),
("Film line ke kaam wale log","The light men, dancers, assistants, set hands: are they seen from inside, with respect, and are they part of the story?"),
("Chamak ki keemat","Who is looked at and who is not: does the glamour itself carry the theme?"),
("Revaa ka Live","The thirty-one seconds and the hour before: power, pace, dread, and a picture nobody forgets?"),
("Sab apna banaya hua","No real person, film, song, lyric or brand; no scene, turn or line taken from another work. Does anything remind you too much of something?"),
("Party ke liye logic nahi muda","Is the logic of the mystery bent anywhere to make room for a party or for a fine picture?"),
("Dost ko dikhane layak","Which moments would a player in his twenties show to a friend on the phone? Are there enough, and where are the long stretches without one?"),
])
add(8,[
("Ek chapter se doosra","Does every chapter begin because of the one before?"),
("Chapter ke andar: isliye, magar","Inside each chapter, are the scenes joined by \"therefore\" and \"but\", and never by \"and then\"?"),
("Do padosi ek jaise nahi","Lay the fifteen side by side: do two neighbours have the same shape, the same curve, the same kind of rescue?"),
("Poore season ka utaar chadhaav","Are the rise, the false summit, the lowest point and the climax in the right places? Does the middle, Chapters 5 to 9, sag?"),
("Saans aur hansi","After two tight scenes a breath, after the worst moment something small and warm, one laugh in every chapter out of a person: is it so?"),
("Phone badalna","Is the player pulled to the other phone by something he wants to know, every time?"),
("Kuch bhi faltu nahi","What could go without being missed: scenes, objects, people, rules? The more you find, the lower the mark."),
("Saaf samajh aata hai","Who does what to whom, because of what: does the player understand it when it happens, without the workshop's help? Go through all fifteen."),
("Dhaage band hote hain","Is every thread that is opened closed? Do clues from long ago come back before they are needed?"),
("Chapter 1 ke vaade","List every promise that Chapter 1 as written makes, large and small. Which chapter keeps each, and which does nobody keep?"),
("Purani kahani se behtar","For each large change against the book and the spine: is the season clearly stronger by it? What was alive in the old form and is gone?"),
("Beech me chhodne ka mann","Where would a player put the phone down and not take it up again? Name the places in order of danger."),
])
add(9,[
("Dost ko batane wali line","Has each chapter one line that a player tells a friend the next day, and would the friend, who knows nothing, want to play?"),
("Pandrah aakhri pal","Is each last moment a picture or a line that bends something earlier in its chapter?"),
("Ek jaise do nahi, dhokha nahi","Are never two last moments of one kind in a row? Is none a mere interruption, and is none taken back by the next chapter?"),
("Agla chapter aaj hi raat","At the end of each of the fourteen chapters: would he open the next one tonight, and why? Go through them one by one."),
("Shuruaat","Does the first half minute of every chapter pull?"),
("Pehle teen chapter","Do Chapters 1 to 3 hold a new player who has a hundred other games on his phone?"),
("Chapter 10 ka waar","Is the greatest blow of the season prepared, placed and followed as it deserves?"),
("Chapter 12: Ira ka sach","The kitchen, the landing, the seven minutes with her phone: is it the scene of which everybody will talk?"),
("Papa ki list","The page in the father's hand, the minute of her own message, the woman at the desk: do these truths arrive in the right order, with the right weight?"),
("Aakhri ghanta","The last hour: is it clear what waits at nine, who prepared it, which deed of the day takes it away, and what she chooses between?"),
("Aath ant","Has each of the endings (the page says how many there are, and what gives each its second face) its own meaning, its own price and its own last picture? Which two are the same?"),
("Khatam hone ke baad","What stays in the player when the screen is dark? Does he want to play it again, and does the second time give him something new?"),
])
add(10,[
("Sirf phone se","Is everything told only through what a phone can hold? Name each thing that is not."),
("Jo sirf phone kar sakta hai","In each chapter, is there one thing that only a phone in the hand can do, and does the chapter turn on it?"),
("Teen phone, teen aankhein","Do the three phones differ in tone, in tools and in what they see? Is it a joy to be three people, and never a confusion?"),
("Ek phone doosre se chhupata hai","Does the player hold something on one phone that the owner of another must not know, and is that used?"),
("Asli Hinglish","Does everybody type as such people really type, each in his own way? Which lines sound translated, or could be anybody's?"),
("Koi sirf samjhata nahi","Is there a message, a scene or a paper that only explains to the player what both sides already know?"),
("Hindi, English, Hinglish","Can everything be played in all three? Does any clue hang on one language?"),
("Sirf awaaz, rang ya asli waqt nahi","Does anything essential exist only in sound, in colour or in real time?"),
("App yeh kar sakta hai","By WRITER.md: can the app do what each chapter asks in the phase in which it enters? Name each thing that it cannot."),
("Asli waqt aur call","Are calls and real time used sparingly and well? Does the player ever have to wait for nothing?"),
("Workshop poora hai","Could fourteen writers plan their chapters from these two pages without inventing an event and without contradicting each other? Do the two pages agree?"),
("Maalik ek baar me samjhe","The page the owner reads once, on his phone, in simple Hinglish: can he follow every line and say an honest yes? Take your own first reading as the measure: how many lines needed a second look, which chapters could you not tell back?"),
])
assert sorted(F)==list(range(1,121))
VITAL=[3,20,31,48,58,66,74,92,100,120]          # one of every part: all four judges
SHARED={8:(1,4),13:(1,3),16:(1,2),17:(1,4),23:(1,2),36:(2,3),40:(2,4),52:(2,3),106:(4,3),88:(4,3)}  # two judges
OWN={
1:[1,2,4,5,6,7,9,10,11,12, 14,15,18,19,21,22,24, 85,86,93,94, 98,99,103,105],
2:[37,38,39,41,42,43,44,45,46,47, 49,50,51,53,54,55,56,57,59,60, 68,80,89,104,108],
3:[25,26,27,28,29,30,32,33,34,35, 109,110,111,112,113,114,115,116,117,118,119, 78,90,97,102],
4:[61,62,63,64,65,67,69,70,71,72, 73,75,76,77,79,81,82,83,84, 87,91,95,96,101,107],
}
FIELD={1:"suspense and logic",2:"people and love",3:"the player's hand, the phone, the language",4:"places, glamour, flow and endings"}
def sheet(j): return sorted(set(VITAL)|{k for k,v in SHARED.items() if j in v}|set(OWN[j]))
if __name__=='__main__':
    from collections import Counter
    c=Counter()
    for j in OWN:
        s=sheet(j); print(j,FIELD[j],len(s),'own',len(OWN[j]),'shared',sum(j in v for v in SHARED.values())); c.update(s)
    print('factors covered',len(c),'by four',sum(v==4 for v in c.values()),'by two',sum(v==2 for v in c.values()),'by one',sum(v==1 for v in c.values()),'slots',sum(c.values()))
    print('missing',[i for i in range(1,121) if i not in c]); print('odd',[(i,v) for i,v in c.items() if v==3])

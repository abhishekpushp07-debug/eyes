// Version 1.1
TAREEKH.plus(15,({c,at,act,addSet,quiet,after,before,keep,turn,echo,every}) => {
  at('dono').hints = [['Syaahi waali line par ungli ragdo.','Rub your finger over the inked line.'],['Kaali patti ke ek sire se doosre sire tak.','From one end of the black strip to the other.']]
  at('phata').hints = [['Chhape hue sire dhoondho, phir line jodo.','Match the printed edges, then the lines.'],['Pehli line “Advance” se shuru hoti hai.','The first line starts with “Advance”.']]
  // who said her name first
  echo('naam',['c12_naamliya',{not:'LEFT12'}],'Ira|Ek baar toh aap mera naam bol chuki hain, Ma’am. Mujhse pehle.','Ira|You have said my name once already, Ma’am. Before I could.')
  echo('naam',['c12_poochha',{not:'LEFT12'}],'Ira|Us din aapne mujhe pehle bolne diya tha. Isliye phir se poochh sakti hain.','Ira|That day you let me say it first. So you may ask me again.')
  // the page you gave back to Kadam
  echo('dono','c11_kept','Kadam|19:55. 5 March ko aapne mujhe ek panna lauta diya tha. Ye aapka hai.','Kadam|19:55. On 5 March you gave me back a page. This one is yours.')
  echo('dono','c11_burn','Kadam|19:55. 5 March ka hisaab main nahi rakhta.','Kadam|19:55. I’m not keeping accounts about 5 March.')
  // “Print it”
  at('sasta').actions.push({label:['“Pichhla bhi chhapa tha, Ratan uncle. Ye bhi chhaap dijiye.”','“They printed the last one, Ratan uncle. Print this too.”'],goto:'maa',set:'c15_bina',if:'c10_print'})
  // the promise of 1 March, counted
  echo('draft',['c8_vaada',{not:{flag:'n_lies',min:1}}],'Abhishek|1 March ko tumne vaada kiya tha, jhooth nahi bologi. Nibhaya. Maine gina hai.','Abhishek|On 1 March you promised you wouldn’t lie to me. You kept it. I counted.',{at:1})
  echo('draft',['c8_vaada',{flag:'n_lies',min:1}],'Abhishek|1 March ke vaade ke baad jhooth: {n_lies}. Maine gina hai. Phir bhi, bolke seedha yahin aana.','Abhishek|Lies since the promise on 1 March: {n_lies}. I counted. Come straight back here anyway.',{at:1})
  // more of the sixteen, for the days you were good to him
  // all sixteen. three are always there, the rest are for the days you were good to him
  const more = (n,f,a,b) => ({n,label:[''+n,''+n],goto:null,unless:'c15_d',if:f,set:['c15_d'],say:['Abhishek|'+a,'Abhishek|'+b]}), list = at('draft').actions, last = list.pop(), first = [1,4,16]
  list.forEach((a,i) => { a.n = first[i]; a.label = [''+a.n,''+a.n] })
  list.push(
    more(2,'c2_open','23 February: “Pehli baar tumne bola ki theek nahi ho. Maine tareekh likh li.”','23 February: “You said you weren’t okay. First time ever. I wrote the date down.”'),
    more(3,'c3_notalone','24 February: “Kunal ne poochha akeli ho? Tumne ‘nahi’ likha. Matlab main ginti mein hoon.”','24 February: “Kunal asked if you were alone. You typed no. So I count.”'),
    more(5,'c5_maana','26 February: “Naraaz hoon. Kal bhi aaunga.”','26 February: “I’m cross with you. I’ll still come tomorrow.”'),
    more(6,'c6_SIX','27 February: “Saatvin ghanti meri thi. Ab poori building ko bata doon?”','27 February: “The seventh ring was mine. Can I tell the whole building now?”'),
    more(7,{flag:'bond_abhishek',min:4},'28 February: “Kal 29 hai. Chaar saal mein ek baar aati hai. Main roz aata hoon.”','28 February: “Tomorrow’s the 29th. It turns up once in four years. I turn up daily.”'),
    more(8,'c7_dabba','29 February: “Maa ke dabbe ka aadha mera tha. Bada aadha tumhare liye chhoda.”','29 February: “Half of Maa’s tiffin was mine. I left you the bigger half.”'),
    more(9,['c8_vaada',{not:{flag:'n_lies',min:1}}],'1 March: “Tumne vaada kiya. Maine screenshot nahi liya. Yaad rahega.”','1 March: “You promised. I didn’t take a screenshot. I’ll remember.”'),
    more(10,'c9_thaama','2 March: “Andhere mein tumne haath wahin rehne diya. Film kaisi thi, mujhe nahi pata.”','2 March: “In the dark you left your hand where it was. I couldn’t tell you what the film was about.”'),
    more(11,'c9_sign','3 March: “Copy fridge par laga di. Mera naam, neeche tumhara. Aaj fridge chaar baar khola.”','3 March: “I put our copy on the fridge. My name, yours under it. I’ve opened the fridge four times today.”'),
    more(12,'c10_q_food','4 March, baad mein likha: “Mujhe le ja rahe the. Tumne poochha, khaaya? Jawaab hi bhool gaya.”','4 March, written later: “They were taking me away. You asked if I’d eaten. I forgot the answer.”'),
    more(13,{any:['c11_bola','c11_bhookhi','c11_kadam']},'5 March: “Phone police ke paas tha. Ye wala deewar dekh kar yaad kiya.”','5 March: “The police had my phone. I learnt this one by heart, looking at a wall.”'),
    more(14,'c12_khula','6 March: “Kundi ki awaaz ka intezaar kiya. Nahi aayi. Das minute seedhi par baitha raha.”','6 March: “I waited for the sound of the bolt. It never came. I sat on the stairs for ten minutes.”'),
    more(15,'c13_bhookhi','7 March: “Aaj tumne sach bola: nahi khaya. Paanch star.”','7 March: “You told me the truth today: you hadn’t eaten. Five stars.”'))
  list.sort((a,b) => a.n-b.n).forEach(a => { delete a.n }); list.push(last)
  echo('chai','c14_na','Abhishek|Vaada nahi tha. Main phir bhi do baje aaya.','Abhishek|You never promised. I came at two anyway.')
  // the line you saw for two seconds
  echo('k2','c8_padha','Pehla naam tum pehchaanti ho. 1 March ko Philo ke panne par do second dikha tha: “31. Nayi vakeel.”','You know the first name. It showed for two seconds on 1 March: “31. Young lawyer.”')
  // the last line of the Ledger is in your own hand
  for (const a of act('k3','Recorded')) a.goto = 'panna15'
  after('k3',{id:'panna15',time:'06:01',day:1,threat:null,place:['Dadar','Dadar'],mood:'still',hush:true,title:['Ledger ka tumhara panna','Your page of the Ledger'],text:[['Solah raatein. Har raat ek line.','Sixteen nights. One line each.']],book:{name:'led',from:1,to:12,at:0,max:1,days:true},actions:[{label:['Aakhri line khud likho','Write the last line yourself'],goto:'likho15'}]},
   {id:'likho15',time:'06:01',day:1,threat:null,place:['Dadar','Dadar'],mood:'still',hush:true,title:['Ab kalam tumhare haath mein hai','The pen is in your hand now'],goal:['Ungli se likho.','Write it with your finger.'],play:{type:'pen',tall:true,ink:'darj',word:['Darj.','Recorded.'],at:1,paper:{style:'register',head:['Ledger · panna 31','The Ledger · page 31'],lines:[['Nayi vakeel. Pehla bada case.','Young lawyer. First big case.'],[' ',' ']]},tip:['Halke aksharon ke upar likho','Write over the faint letters'],pause:['Kalam ruka hai. Usse koi nahi dekh raha.','The pen has stopped. Nobody is watching.']},win:{label:['Kitaab band karo','Close the book'],goto:'end_k',quiet:true,learn:['Philo ki likhaai ke neeche ab tumhari likhaai hai.','Under Philo’s handwriting there is now yours.']}})
  Object.assign(at('end_k'),{ink:'darj',inkIf:'c15_darj'})
  // one reply under all of your own lines
  turn('chhe','papachat',['p6'])
  before('chhe',{id:'papachat',time:'07:10',day:1,threat:null,place:['Dadar · Rasoi','Dadar · The kitchen'],mood:'quiet',hush:true,title:['Papa · 1 naya','Papa · 1 new'],play:{type:'chat',quick:true,with:'papa',head:['Papa','Papa'],waits:[],lines:[['9 March, 20:59','9 March, 20:59'],['Papa|Vakeel sahab, jis din tum kisi witness ka naam poochhogi, us din main court aaunga.','Papa|Vakeel sahab, the day you ask a witness their name, I’ll come to court.']]},book:{name:'papa',from:1,to:13,at:0,by:'Mysa|'},actions:[{label:['Phone Maa ko dikhao','Show Maa the phone'],goto:'chhe'}]})
})

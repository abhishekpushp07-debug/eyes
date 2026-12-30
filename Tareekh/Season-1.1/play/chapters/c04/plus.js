// Version 1.1
TAREEKH.plus(4,({c,at,act,addSet,after,before,keep,turn,echo,part,papa,every}) => {
  echo('line','c3_told','Kunal|akeli likha tha maine. tune kadam ko bata diya na','Kunal|i wrote alone. you told kadam, didn’t you',{at:1})
  echo('line','c3_alone','Kunal|ise tu nahi laayi. ye pehle se yahin khada tha','Kunal|you didn’t bring him. he was already here',{at:1})
  // he hums if you ask him to
  at('line').variants.find(v => v.if === 'c4_sing').sfx = 'dhun2'
  // the whole trap in one sentence
  turn('p4','plan',['invite'])
  after('invite',{id:'plan',time:'19:26',place:['Stage ke peechhe','Behind the stage'],art:{draw:'c04_tables',when:'set'},mood:'tense',title:['Poora jaal, ek line mein','The whole trap in one line'],text:[['Kadam|19.26. Char cheezein mili hain. Ek line mein jodiye, tabhi Shinde ko sahi jagah khada karunga.','Kadam|19.26. We’ve found four things. Put them in one line and I’ll know where to stand Shinde.']],
    goal:['Teen khaali jagah bharo.','Fill the three gaps.'],hints:[['21:15 par Kunal ka haath kis cheez par jaata hai? Film mein dekha tha.','What does Kunal’s hand come down on at 21:15? You saw it in the video.'],['Dibba asli card se nahi, nakli card se aaya tha.','The box came with the fake card, not the real one.']],
    play:{type:'build',tall:true,line:['21:15 par Kunal ka haath {0} par jaayega. Use {1} ne rakha hai. Aur {2} Seema se dilwaya jaayega, kyunki Kunal use mana nahi karega.','At 21:15 Kunal’s hand comes down on {0}. It was put there by {1}. And {2} comes from Seema, because Kunal won’t say no to her.'],
      chips:[['mic','the mic'],['switch','the switch'],['Tanvi','Tanvi'],['Kale ki company','Kale’s company'],['ek saal ka sikka','the one-year coin'],['woh dibba','that box']],ok:[1,3,5],
      why:{0:['Kadam|Mic nayi company ka hai. Register dekhiye.','Kadam|The mic’s from the new company. Look at the register.'],2:['Kadam|Tanvi ne sirf ek card bheja tha.','Kadam|Tanvi only sent one card.'],4:['Kadam|Sikka Kunal deta hai, leta nahi.','Kadam|Kunal gives the coin. He doesn’t get one.']},wrong:['Kadam|Iska kaagaz dikhaiye.','Kadam|Show me the paper for that.']},
    win:{label:['Kunal ke paas jao','Go to Kunal'],goto:'p4',quiet:true,learn:['Do khatre hain, ek hi waqt par. Ek mez par pada hai, ek Seema ke haath mein aayega. Shinde ab mez ke paas khada hai.','Two dangers at the same moment. One’s sitting on a table and one will be in Seema’s hands. Shinde is by the table now.']}})
  // the ring he taps when he is frightened (chapter 2) is heard again, on the line that is a lie
  for (const v of [at('story'),...at('story').variants || []]) if (v.play) v.play.tap = {sound:'ringtap',t:['Tak. Tak. Uski angoothi.','Tap. Tap. His ring.']}
  // the player's own thumb over the slip
  at('finger').play = {type:'cover',art:{draw:'c04_envelope',slip:true},x:76,y:70,sec:7,label:['Angootha yahan rakho','Keep your thumb here'],reads:[['Kunal padh raha hai: “Paise waapas.”','Kunal reads: “Money returned.”'],['Uski nazar neeche aa rahi hai.','His eyes are moving down.'],['Woh kone ki taraf dekh raha hai.','He’s looking at the corner.'],['Kunal|yahaan kya hai','Kunal|what’s under there']]}
  at('finger').goal = ['Apna angootha chit par rakho. Hataoge, toh woh padh lega.','Put your thumb on the slip. If you lift it, he’ll read it.']
  // when a hidden number decides, somebody says why
  const late = {any:['c4_late']}
  echo('walk',['c4_late','c2_maa'],'Kunal|23 ko maine phone kiya tha. tune bajne diya','Kunal|i rang you on the 23rd. you let it ring',{at:1})
  echo('walk',['c4_late','-c2_maa','c3_a'],'Kunal|kal do phone baje the. tune mera nahi uthaya','Kunal|two phones rang yesterday. you didn’t pick mine',{at:1})
  echo('pen',['c4_late','c3_k'],'Kunal|kal do phone baje the. tune mera uthaya tha','Kunal|two phones rang yesterday. you picked mine',{at:1})
  // an honest receipt counts for something
  for (const a of act('sent','Poori raseed')) a.bond = {kadam:1}
  // one clock to 21:15
  turn('brass','p4b',['struck','walk'])
  before('brass',part('p4b','brass',{nobreak:true,at:3,time:'21:05',place:['Stage ke peechhe','Behind the stage'],art:{draw:'c04_tables',when:'set'},mood:'tense',jump:['Stage ke peechhe','Behind the stage'],title:['21:15 tak','Until 21:15'],ask:['Kunal ke haath kahaan jaayenge?','Where will Kunal’s hands go?'],go:['Bhaago','Run'],
    text:[['Ab ghadi nahi rukegi. Ek jagah jo waqt bachaogi, woh agli jagah kaam aayega.','The clock won’t stop now. Time you save in one place is yours in the next.'],['Do cheezein hain: mez par switch, aur Seema ke haath mein dibba.','There are two things: the switch on the table, and the box in Seema’s hands.'],['Hall bhar gaya hai. Kunal tumhe kaan mein sun sakta hai.','The hall is full. Kunal can hear you in his ear.']],
    variants:[{if:'KUNAL_WROTE',time:'21:11'}]}))
  for (const id of ['brass','box']) for (const v of [at(id),...at(id).variants || []]) if (v.timer) Object.assign(v.timer,{run:'c4',till:id === 'box' ? '21:14' : v.if === 'KUNAL_WROTE' ? '21:14' : '21:10'})
  at('mirrors').sfx = 'dhun2'; at('mirrors').goal = ['Ek, do, taali. Teesre sheeshe par taali: do angoothe ek saath, ya button.','One, two, clap. On the third mirror, bring down two thumbs together, or press Clap.']
  turn('ticket','papa4',['home'])
  after('home',papa('papa4','ticket',{time:'22:58',place:['Tumhari aur Papa ki chat','Your chat with Papa'],text:[['Ghar. Joote abhi utaare nahi hain.','Home. You haven’t even taken off your shoes.']],variants:[{if:'KUNAL_HURT',text:[['Ghar. Aspataal se koi phone nahi aaya.','Home. No call from the hospital.']]}]}))
  keep('c4_full','c4_denied')
})

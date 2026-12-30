// Version 1.1. Opens on the door that shut on 4 March.
TAREEKH.plus(11,({c,at,act,addSet,quiet,after,before,first,keep,turn,echo,every}) => {
  before(c.scenes[0].id,{id:'lafz',time:'22:14',place:['Unit 9 · kal raat','Unit 9 · last night'],art:{art:'c11_lockup',x:62,y:18,zoom:1.45,tint:'cold'},mood:'still',title:['Woh kya bol raha tha?','What was he saying?'],text:[['Lock-up ka darwaaza band ho gaya. Shor bahut tha.','The lock-up door shut. It was too loud to hear.'],['Abhishek ke honth hile. Do hi shabd the.','Abhishek’s lips moved. Only a word or two.']],
    play:{type:'bet',key:'c11_lafz',ask:['Darwaaza band hone se pehle usne kya kaha?','What did he say before the door closed?'],options:[['“Tumne khaya?”','“Have you eaten?”'],['“Maine nahi kiya.”','“I didn’t do it.”'],['“Darna mat.”','“Don’t be scared.”']],seal:['Band. Ye uske bahar aane par khulega.','Sealed. This opens when he’s out.']},win:{label:['Agli subah','The next morning'],goto:c.scenes[0].id}})
  at('sadak').reveals = [{key:'c11_lafz',right:'0',yes:['Kal raat darwaaze ke peechhe se bhi usne yahi kaha tha. Tum samajh gayi thi.','That’s what he said through the door last night. You knew.'],no:['Kal raat darwaaze ke peechhe se bhi usne yahi kaha tha: “Tumne khaya?”','That’s what he said through the door last night: “Have you eaten?”']}]
  // “I'm downstairs” reached a phone in an evidence bag
  echo('khaya','c10_sent','Kadam|14.02. Raat ko uske phone par aapka message aaya: “Main neeche hoon.” Maine use padh kar suna diya.','Kadam|14.02. Your message reached his phone last night: “I’m downstairs.” I read it out to him.')
  echo('sadak','c10_sent','Phir usne ungli se footpath dikhaya: neeche.','Then he points down at the pavement: downstairs.')
  echo('bolo','c10_pin_light','Kazi|Kal inhone ek comment bachaya tha, sir. 00:04: “light aankh mein thi, ab theek hai.”','Kazi|She kept a comment from last night, sir. 00:04: “the light was in her eyes, that’s better.”',{at:0})
  echo('bolo','c6_FILM','DCP|27 February ki film bhi dekhi hai. Aap uske saath naach rahi thin.','DCP|I’ve seen the film from the 27th too. You were dancing with him.',{at:2})
  // the S on the card has to be seen by everybody
  act('phool','The writing')[0].set = 'c11_likhaai'; for (const a of act('phool',a => a.goto === 'gate')) a.if = 'c11_likhaai'
  at('phool').goal = ['Phool par likhi likhaai dekho, phir niklo.','Look at the writing on the flower, then go.']
  // one clock to ten
  for (const [id,till] of [['flip','21:44'],['das','22:00']]) for (const v of [at(id),...at(id).variants || []]) if (v.timer) Object.assign(v.timer,{run:'c11',till})
  // the private envelope from the night before
  at('nau').reveals = [{key:'c10_haath',right:'0',yes:['4 March ki raat tumne likha tha: woh glass ko light se hata raha tha. Tum sahi thi.','On the night of the 4th you wrote that he was moving a glass out of the light. You were right.'],no:['4 March ki raat tumhe us par poora yakeen nahi tha. Ye lifaafa kisi ko mat dikhana.','On the night of the 4th you weren’t sure of him. You don’t have to show anyone this envelope.']}]
  // the closing argument
  turn('chhoota','jod',['nau'])
  after('nau',{id:'jod',time:'21:55',place:['Unit 9, DCP ki mez','Unit 9, the DCP’s desk'],art:{art:'c11_wood',x:50,y:50},mood:'still',title:['Aakhri baat','The closing argument'],text:[['Kazi|Tasveerein dekh li. Ab seedhi seedhi kahani chahiye, sir ko sign karne ke liye.','Kazi|We’ve seen the pictures. Now sir needs the story, start to end, before he signs.']],goal:['Chaar baatein sahi order mein lagao.','Put the four moments in order.'],hints:[['Pehle chamak hatayi gayi, tab glass khaali tha.','First the glare was fixed. The glass was empty then.'],['Light hilne ke baad glass bhara. Uske baad Revaa tak gaya.','The glass was filled after the light swung. Then it went to Revaa.']],
    play:{type:'order',items:[['Abhishek khaali glass ko light se hataata hai.','Abhishek moves the empty glass out of the light.'],['Light hilti hai. Khaaki haath Tambe ka hai.','The light swings. The khaki arm is Tambe’s.'],['Glass bharta hai. Abhishek ke dono haath light par.','The glass is filled. Both of Abhishek’s hands are on the light.'],['Bhara glass Revaa tak jaata hai. Light nahi hilti.','The full glass goes to Revaa. The light doesn’t move.']],wrong:['Kazi|Aise nahi hua tha. Film dobara yaad kijiye.','Kazi|That isn’t how it went. Think of the film.']},
    win:{label:['Kazi padhti hai','Kazi reads it out'],goto:'chhoota',quiet:true,learn:['Kazi khadi hokar chaaron line ek saath padhti hai. Aakhri line par tumhe dekhti hai. Phir apna pen band kar deti hai.','Kazi stands and reads all four as one. On the last line she looks at you. Then she caps her pen.']},variants:[{unless:'EARLY11',time:'22:08'}]})
  // sixty-one messages in three seconds
  at('aakhri').play.burst = 61
  keep('c11_bola','c11_bhookhi','c11_kadam','c11_told','c11_chhupa','c11_kept','c11_burn','c11_khola','c11_band')
})

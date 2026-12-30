// Version 1.1
TAREEKH.plus(9,({c,at,act,addSet,after,before,keep,turn,echo,part,papa,every}) => {
  at('seat').hints = [['Kaanch mein uski aankhein dekho, joote nahi.','Watch his eyes in the glass, not his shoes.'],['Ghera bharne tak ungli mat uthao.','Don’t lift your finger until the ring is full.']]
  // how long you wait in the dark depends on him
  const p = at('peechhe'), slow = {...p.play,sec:7}, quick = {...p.play,sec:2}, said = {...p.win,learn:['Pehle do ungliyaan. Phir poora haath.\nAbhishek|Saatvin.','Two fingers first. Then the whole hand.\nAbhishek|Seventh.']}
  p.variants = [...p.variants || [],{if:{flag:'bond_abhishek',min:4},play:quick},{if:{not:{flag:'bond_abhishek',min:1}},play:slow},{if:'c6_SIX',win:said}]
  // the sentence from the first night
  const mine = {c1_t_nau:['17:59 se 18:08 ke beech','between 17:59 and 18:08'],c1_t_show:['show shuru hone ke baad','after the show began'],c1_t_nahi:['pata nahi kab','at a time I can’t be sure of']}
  for (const [k,x] of Object.entries(mine)) { echo('domin',k,'22 February ko tumne likhwaya tha: “Peti tak koi pahuncha, '+x[0]+'.”','22 February, your line: “reached '+x[1]+'.”',{at:1}); echo('haath',k,'Tumhari 22 February waali line kat gayi.','That crosses out your 22 February line.') }
  // Ira's glass of water is the rest in this part
  Object.assign(at('paani'),{hush:true,mood:'quiet'})
  turn('khunti','p4b')
  before('khunti',part('p4b','khunti',{at:3,time:'21:54',place:['Dadar, tumhara ghar','Dadar, your home'],art:{art:'c09_kursi',x:40,y:60,zoom:1.3},mood:'still',jump:['21:54. Do minute mil gaye.','21:54. You have the two minutes.'],title:['Doosra jhola','The other bag'],ask:['Mez par kiska jhola tha?','Whose bag was on the table?'],go:['Call par wapas jao','Go back to the call'],
    text:[['20:54 aur 20:56 ke beech kisi ne peti ki bottle badli.','Between 20:54 and 20:56 somebody switched a bottle in that crate.'],['Gawde us waqt peti ko nahi, pede ko dekh rahi thi. Ab usne ye maan liya hai.','Gawde was watching the sweet, not the crate. Now she’s admitted it.'],['Bottle laane ke liye jhola chahiye. Wahaan do jhole the.','You’d need a bag to bring a bottle in. There were two bags there.']]}))
  // why he asks you first
  echo('doosri','c5_likha','Kadam|26 ko aapne apna jhooth khud likha tha. Isliye pehle aapse.','Kadam|On the 26th you wrote your own lie down. So I’m asking you first.',{at:4})
  echo('doosri','c5_latalikhe','Kadam|26 ko Lata ne likha tha, aapne nahi. Aaj aap boliye.','Kadam|On the 26th Lata did the writing, not you. Tonight it’s you.',{at:4})
  echo('doosri',['c2_phone','-c5_likha','-c5_latalikhe'],'Kadam|23 ko aapne phone ka lock nahi khola tha.','Kadam|On the 23rd you wouldn’t unlock your phone.',{at:4})
  act('takiya',a => a.goto === 'aajnahi').forEach(a => { a.goto = 'papa9' })
  after('takiya',papa('papa9','aajnahi',{time:'22:33',place:['Dadar, kamra','Dadar, the bedroom'],text:[['Takiya theek kar diya. Phone ki roshni kam kar di, taaki Ira na jaage.','You’ve fixed the pillow and turned your screen down so it won’t wake Ira.']]}))
  at('jhooth2').play.count = {key:'n_ruki',max:6,min:0}
  keep('c9_khola','c9_nahikhola','c9_piya','c9_bhara','c9_poochha','c9_sach','c9_taala')
})

// Version 1.1
TAREEKH.plus(3,({c,at,act,addSet,after,before,keep,turn,echo,part,papa}) => {
  // a rest after the jug smashes
  turn('pen','p3b',['raju'])
  before('pen',part('p3b','pen',{at:2,time:'18:21',place:['Sewri / Studio, Floor 3','Sewri / Studio, Floor 3'],art:{art:'c03_set'},mood:'tense',jump:['18:21 · Raju ke saath','18:21 · With Raju'],title:['Khidki waala haath','The hand at the window'],ask:['Peti mein bottle rakhne waala haath kiska tha?','Whose hand put that bottle in the crate?'],go:['Raju se poochho','Ask Raju'],
    text:[['Raju ne maan liya: phool camera band karne ke liye gire the.','Raju has admitted it: the flowers came down to blind the camera.'],['Us beech ek haath khidki se andar aaya. Uski aasteen safed thi.','While it was blind, a hand came in at the window. The sleeve was white.'],['Raju ke kaan par ek neela pen hai. Usi rang ka pen us haath mein bhi tha.','There’s a blue pen behind Raju’s ear. The hand was holding a pen that colour.']]}))
  // typed addresses arrive too
  at('gateT').text = [...at('gateT').text,['Phone par, tumhari 14:31 waali line ke neeche do neeli tick aa gayi.','On your phone, two blue ticks appear under the line you sent at 14:31.']]
  // whoever repeated the lie is one question; who read it is another
  const r = at('pul').reveal; for (const k of ['yes','no']) r[k] = [r[k][0]+'\nPar use padha kisne? Woh lifaafa abhi band hai.',r[k][1]+'\nBut who read it out to them? That envelope stays shut.']
  act('ghar',a => a.goto === 'khata').forEach(a => { a.goto = 'papa3' })
  after('ghar',papa('papa3','khata',{time:'22:20',place:['Tumhari aur Papa ki chat','Your chat with Papa'],text:[['Shinde kehta hai, Kunal ke ghar ki batti jal rahi hai. Bas woh phone nahi utha raha.','Shinde says the light’s on at Kunal’s place. He just isn’t answering.'],['Aaj ki line baaki hai.','You still owe tonight’s line.']]}))
  keep('c3_notalone','c3_name','c3_show','c3_told','c3_alone','c3_a','c3_k','c3_chhatri','c3_patti')
})

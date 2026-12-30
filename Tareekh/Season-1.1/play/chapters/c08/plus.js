// Version 1.1
TAREEKH.plus(8,({c,at,act,addSet,quiet,after,before,keep,turn,echo,papa,every}) => {
  // chapter 7's envelope opens all the way
  at('sawaal').reveals = [{key:'c7_gin',right:'2',yes:['Raat ko Datta paanch tak gin raha tha. Ginti kursiyon ki thi. Paanchvi tumhari.','Datta was counting to five that night. He was counting chairs. The fifth is yours.'],no:['Raat ko Datta paanch tak gin raha tha. Ginti kursiyon ki thi. Paanchvi tumhari.','Datta was counting to five that night. He was counting chairs. The fifth is yours.']}]
  echo('datta','c7_yash','Datta|Us raat aapne maana tha ki Yash ka message padha tha. Isliye aapse baat kar raha hoon, police se nahi.','Datta|You owned up about Yash’s message that night. That’s why I’m talking to you and not to them.',{at:1})
  echo('datta','c7_chup','Datta|Yash ka message kisne padha, ye aapne police ko nahi bataya. Mujhe pata hai.','Datta|You never told the police who read Yash’s message. I know that.',{at:1})
  // what the bait cost
  echo('ban','c8_asli','Datta|Dabbe mein asli register tha. Mere liye daanv par lagaya.','Datta|You risked the real register. For me.',{at:0})
  echo('ban','-c8_asli','Datta|Dabba khaali tha. Aapne toh kaagaz bhi daanv par nahi lagaya.','Datta|The box was empty. You didn’t even risk the paper.',{at:0})
  // one clock from the bench to the gate
  for (const v of [at('farq'),...at('farq').variants || []]) if (v.timer) Object.assign(v.timer,{run:'c8',till:'17:38'})
  // Sai types like a child
  const s = at('sai').play; s.lines = [['Sai|BABA MAUSHI KO PHONE DO','Sai|BABA GIVE MAUSHI THE PHONE'],['Sai|MERI SCHOOL KI CHABI NAI MIL RHI','Sai|I CANT FIND MY SCHOL KEY'],['Sai|SCHOOL KI CHAABI*','Sai|SCHOOL*'],['Sai|SAARE DRAWER KHOLE. EK MOZA MILA. GULAABI.','Sai|OPENED ALL THE DRAWERS. FOUND ONE SOCK. PINK.'],['Sai|MAUSHI KO PATA HOGA. USKO SAB PATA HOTA HAI','Sai|MAUSHI WILL KNOW. SHE KNOWS EVERYTHING']]; s.waits = [0,1.4,2.2,1,1.6]
  // ask for the names, and for two seconds you can read one
  act('khata','Pehle un pandrah').forEach(a => { a.goto = 'pandrah' })
  after('khata',{id:'pandrah',time:'20:13',place:['Group · Court Room 6','Group · Court Room 6'],mood:'still',title:['~Khata ne ek photo bheji','~Khata sends a photo'],text:[['Kisi ledger ka ek panna. Photo itni door se li gayi hai ki padha nahi jaata.','One page of a ledger. It was taken from too far away to read.']],goal:['Ek line ek pal ke liye saaf hogi. Use chhu lo.','One line will come clear for a moment. Tap it.'],
    play:{type:'glimpse',set:'c8_padha',at:0,wait:2,sec:2.6,paper:{style:'register',hand:true,head:['Agle panne','The next pages'],lines:[['31. Nayi vakeel. Pehla bada case.','31. Young lawyer. First big case.'],['32. Naam. Kaam. Tareekh khaali.','32. Name. Job. No date yet.'],['33. Naam. Kaam. Tareekh khaali.','33. Name. Job. No date yet.'],['34. Naam. Kaam. Tareekh khaali.','34. Name. Job. No date yet.'],['35. Naam. Kaam. Tareekh khaali.','35. Name. Job. No date yet.']]},got:['31. Nayi vakeel. Pehla bada case. Kabhi tum bhi yahi thi.','31. Young lawyer. First big case. You were that, once.'],gone:['Photo phir dhundhli ho gayi.','The photo blurs again.']},
    win:{label:['Phone rakh do','Put the phone away'],goto:'p6',quiet:true,learn:['~Khata|Baaki naam baithne ke baad. Darj.','~Khata|The other names after you sit. Recorded.']}}); quiet('pandrah')
  for (const a of act('jhooth',x => [].concat(x.set).includes('c8_jhooth'))) addSet(a,'c8_jhooth')
  // one line to Papa
  const go = act('naya',a => a.goto === 'darwaaza'); go.forEach(a => { a.goto = 'papa8' })
  after('naya',papa('papa8','darwaaza',{time:'23:31',place:['Dadar · Papa ki chat','Dadar · Your chat with Papa'],text:[['Naya number band kiya. Purana phone khola. Papa ki chat usi mein hai.','You put away the new number and open the old phone. Papa’s chat is on that one.']]}))
  keep('c8_vaada','c8_asli','c8_padha','c8_naa','c8_jhooth')
})

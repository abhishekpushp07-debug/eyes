// Version 1.1
TAREEKH.plus(2,({c,at,act,addSet,after,keep,turn,echo}) => {
  // ~Khata and Kadam remember the first night
  echo('rule1','c1_wrong','~Khata|22 February ko tumne kaha tha, galat number. Number sahi tha. Darj.','~Khata|On 22 February you said we had the wrong number. We did not. Recorded.',{at:2})
  echo('rule1','c1_left','~Khata|22 February ko tumne ye group chhoda tha. Tum abhi bhi yahin ho.','~Khata|On 22 February you left this group. You are still in it.',{at:2})
  echo('rule1','c1_quiet','~Khata|22 February ko tumne list ka screenshot liya tha. Sambhaal kar rakhna.','~Khata|On 22 February you took a screenshot of the list. Keep it safe.',{at:2})
  echo('call1','c1_owned','Kadam|Kal raat aapne maana ki shabd aapke hain. Isliye pehla phone aapko.','Kadam|Last night you admitted the words were yours. That’s why I’m ringing you first.',{at:0})
  echo('call1','c1_mum','Kadam|Kal raat aap chup rahi thi. Aaj main chup nahi likhna chahta.','Kadam|Last night you said nothing. I’d rather not write down “nothing” again.',{at:0})
  at('face').hush = true
  // no clock on a search
  for (const v of [at('prove'),...at('prove').variants || []]) delete v.timer
  // four faces, struck off one by one
  const who = [['kunal','c2_s1'],['lata','c2_s1'],['ratan',false],['revaa','c2_s2']]; for (const id of ['style','bait','ratan','ratan2','oldthree']) at(id).suspects = {key:'c2who',who}
  addSet(at('style').win,'c2_s1'); addSet(at('ratan').win,'c2_s2')
  // the player says what the glasses prove
  turn('ratan2','sabak',['glass']); act('glass',a => a.goto === 'sabak' && a !== at('glass').win && !(at('glass').variants || []).some(v => v.win === a)).forEach(a => { a.goto = 'ratan2' })
  at('glass').win.learn = ['Unhone ek baar khidki se bahar dekha. Glass badal gaye. Unhe pata nahi chala.','He looked out of the window once. The glasses changed places. He never noticed.']
  after('glass',{id:'sabak',time:'10:26',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'c02_lakdi',x:0,y:30},mood:'tense',title:['Ye tumne abhi khud kiya','You just did it yourself'],text:[['Kal raat kisi ne Daksh ki bottle bhi aise hi badli thi.','Last night somebody switched Daksh’s bottle like that too.']],
    goal:['Isse Daksh ki bottle ke baare mein kya pata chala?','What does that tell you about Daksh’s bottle?'],hints:[['Tumhe kitna waqt laga?','How long did it take you?'],['Ek nazar hatne jitna.','About as long as one glance away.']],
    play:{type:'pick',need:1,button:['Yahi','This'],cards:[{t:['Uske liye kai minute ka andhera chahiye tha.','It needed several minutes of darkness.'],why:['Tumhe toh andhera nahi mila. Phir bhi ho gaya.','You didn’t get any darkness. You managed.']},{t:['Bas ek pal ke liye kisi ka dhyaan hatna chahiye tha.','It only needed somebody to look away for a moment.'],ok:true},{t:['Bas police waala hi ye kar sakta tha.','Only a policeman could have done it.'],why:['Tum police nahi ho. Tumne abhi kiya.','You’re not the police. You just did it.']}]},
    win:{label:['Ratan uncle ko dekho','Look at Ratan uncle'],goto:'ratan2',quiet:true,learn:['Bottle badalne ke liye nau minute nahi chahiye. Ek nazar hatna kaafi hai. Ye yaad rakhna.','You don’t need nine minutes to switch a bottle. One look away is enough. Remember that.']}})
  act('papa','').forEach(a => { const i = ['c2_papa1','c2_papa2','c2_papa3'].indexOf(a.set); if (i >= 0) addSet(a,{papa_2:String(i)}) })
  at('naam').play.count = {key:'n_naam',min:1,max:60}; for (const v of at('naam').variants || []) if (v.play) v.play.count = at('naam').play.count
  keep('c2_open','c2_phone','c2_maa','c2_kunal','c2_forgot','c2_infile','c2_named','c2_hid')
})

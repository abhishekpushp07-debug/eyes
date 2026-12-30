// Version 1.1
TAREEKH.plus(7,({c,at,act,addSet,after,before,keep,turn,echo,part,papa,every}) => {
  // the breath is felt in the hand
  at('cold').play.breath = true; at('cold').play.sec = 9
  // half of the envelope opens here, the other half in chapter 8
  const r = at('paanch').reveal; for (const k of ['yes','no','none']) if (r[k]) r[k] = [r[k][0]+'\nPar chaar staff, aur paanchvi tum? Ye ginti kis cheez ki hai, woh Datta ne nahi bataya.',r[k][1]+'\nBut four staff, and you’re the fifth? He hasn’t said what he is counting for.']
  // the small envelope inside the one from chapter 3
  at('desk').reveals = [{key:'c3_kaun',right:[],yes:['Doosra lifaafa: use padha kisne? Padhne waala yahin baitha tha. Naam ab bhi khaali hai.','The second envelope: who read it? The reader was sitting right here. The name is still blank.'],no:['Doosra lifaafa: use padha kisne? Padhne waala yahin baitha tha. Naam ab bhi khaali hai.','The second envelope: who read it? The reader was sitting right here. The name is still blank.']}]
  // the lights go out: a new part, on both nights
  turn('andhera','p4b'); before('andhera',part('p4b','andhera',{nobreak:true,at:3,time:'01:57',day:1,place:['Matunga / Ward','Matunga / Ward'],art:{draw:'c07_shot',v:'khaali'},mood:'still',jump:['01:57. Do minute baaki.','01:57. Two minutes to go.'],title:['Batti jaane se pehle','Before the lights go'],ask:['Andhere mein kaun bolega?','Who will speak in the dark?'],go:['Sheeshe ki taraf dekho','Look at the glass'],
    text:[['Datta ne jawaab de diya. Ab woh sheeshe se hat raha hai.','Datta has given his answer. He’s stepping back from the glass.'],['Seedhi par police ke boot hain. Woh sunn raha hai.','There are police boots on the stairs. He can hear them.'],['Lata corridor ke us paar hai, parde ke peeche. Akeli.','Lata is across the corridor, behind the curtain. Alone.']]}))
  // sixteen seconds: the place where she gave up in 2014
  at('b_ring2').play.marks = [{at:.78,t:['Solah. Us raat yahin Lata ne phone rakh diya tha.','Sixteen. This is where Lata put the phone down that night.']}]
  // the same worn heel, never pointed out
  at('steps').sfx = 'heel'; at('camera').sfx = 'heel'
  Object.assign(at('p1'),{ink:'doctor',inkIf:'DOCTOR'})
  act('office',a => a.goto === 'khata2').forEach(a => { a.goto = 'papa7' })
  after('office',papa('papa7','khata2',{time:'22:50',day:1,place:['Dadar / Papa ki chat','Dadar / Your chat with Papa'],text:[['132 waala panna office ki almari mein band hai. Usmein jawaab ki jagah khaali hai.','The page with 132 is locked in your office cupboard. The space for the answer is empty.']]}))
  keep('c7_dabba','c7_yash','c7_chup','c7_gin')
})

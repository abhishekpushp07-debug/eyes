# Never run. Needs title.py on beside it.
# The practice title p70 as a careless writer would leave it. title.py runs every one of these with the tests of the title.
S1,B1,S2,B2='e1.story','e1.bind.toml','e2.story','e2.bind.toml'
BREAKS=[
('an option nobody reaches: the second table opens only for whoever has signed already',[(S1,'% IF -EARLY |','% IF -EARLY+PART |')]),
('an option nobody reaches: the question before it is asked only after the ruling',[(S1,'? Anything else for this witness?','% IF PART | Late\n? Anything else for this witness?'),(S1,'* 10:26 · Fenn: "Then','% END\n* 10:26 · Fenn: "Then')]),
('a paper that is never held: nobody hands him the house rules',[(S1,'+ P04 | House rules | Rule 4: the clerk sets the stamp by the station clock. Rule 6: from the stamp on, a parcel is the counter\'s.\n','')]),
('a paper that comes too late: the label is handed over when the bench has risen',[(S1,'+ P03 | Label, carbon copy | Parcel 4471. Declared value 90.\n',''),(S1,'* The bench rises\n','* The bench rises\n+ P03 | Label, carbon copy | Parcel 4471. Declared value 90.\n')]),
('the right paper is missing on one road: the receipt is his only when he asked about the clerk',[(S1,'+ P01 | Counter receipt | Parcel 4471. Stamped at counter two, 2 February, 21.12.\n',''),(S1,'% IF PROUD | What Tobin said about the stamp\n','% IF PROUD | What Tobin said about the stamp\n+ P01 | Counter receipt | Parcel 4471. Stamped at counter two, 2 February, 21.12.\n')]),
('the second voice is missing on one road: Bea writes only to whoever asked about the label',[(S1,'@ SMS · Bea\n','% IF NINETY | Bea writes\n@ SMS · Bea\n'),(S1,'* 10:00 · Room Four','% END\n* 10:00 · Room Four')]),
('the wrong paper is the right one: the register breaks the sentence and the receipt does not',[(B1,'targets = ["against(stamp, pin(P01))"]','targets = ["against(stamp, pin(P02))"]')]),
('the claim is a line that lies far back, so nothing takes a paper the moment the words are said',[(B1,'id = "stamp"\nfrom = \'text("It has never been a minute out.")\'','id = "stamp"\nfrom = \'text("Nobody. Me and the radio.")\'')]),
('the claim is a line of a pin and stands nowhere on the record',[(B2,'text("Friday night, a quarter past ten.")','text("released to bearer")')]),
('the last words before the chain are the old ones, without the claim',[(S1,'"Then it stands. The counter was shut at nine."','"Then it stands."'),(B1,'text("The counter was shut at nine.")','text("At nine. Shutter down, light off, coat on.")')]),
('the silence that wins is forgotten: the receipt leaves no flag',[(S1,'that you never got to see. {QUIET}','that you never got to see.')]),
('two papers of hers are two voices',[(B1,'P02 = "odell"','P02 = "tobin"')]),
('a chain of one paper',[(B1,'kind = "chain", voices = 2','kind = "chain", voices = 1')]),
('the breath has no end: no clock at the objection',[(B1,'deadline = 8\n','')]),
('the clock runs out into nothing',[(B1,'[[choice.option]]\nat = "Let her answer"\nonTimeout = true\n','')]),
('the outcomes in the wrong order: put off is what everybody gets who is not struck',[(B1,'when = "PART" }','when = "PART+TWO" }')]),
('the objection strikes when he lets her answer',[(B1,'strikes = ["Object"]','strikes = ["Let her answer"]')]),
('Fenn lays his note down after the label and not after the receipt',[(B1,'option = "The counter receipt", by','option = "The label", by')]),
('his silence is written down as words',[(B1,', silent = ["Say nothing"]','')]),
('Fenn\'s note lies in his files before Fenn has shown it',[('files.toml','visibleFrom = { episode = 1, anchor = "event(\\"Miss Odell: \\"So you see\\")" }','visibleFrom = "always"')]),
('E2: the custody sheet answers and nothing comes of it',[(S2,'You brought me soup." {CHAIR}','You brought me soup."')]),
('E2: the day of the custody ends an hour too late',[(B2,'until = "4 Mar 2028, 06:00"','until = "4 Mar 2028, 07:00"')]),
('E2: it is never his turn to show something',[(B2,'  { from = \'event("05:34 · Dunne:")\', who = "pell" },\n','')]),
('E2: the slip is his before the inspector lays it down',[(S2,'+ P07 | Release slip | Parcel 4471, released to bearer. 3 March, 22.15. Signed I. Odell.\n',''),(S2,'* 05:14 · Dunne switches','+ P07 | Release slip | Parcel 4471, released to bearer. 3 March, 22.15. Signed I. Odell.\n* 05:14 · Dunne switches')]),
]

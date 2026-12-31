src=open('/tmp/claude-0/s/204040053741/scratchpad/b3/l24.py').read()
exec(src)
CH='script/compiler/src/main/kotlin/studio/script/compiler/check/'
SEAL=":script:compiler:test --tests '*Seal*'"
PH=":script:compiler:test --tests '*Picture*' --tests '*FairPlay*' --tests '*PhotoBinding*' --tests '*PhoneReach*' --tests '*PhoneCheck*' :sim:test --tests '*Proof*' --tests '*Picture*' --tests '*HeldPapers*' --tests '*FairMedia*'"
EN=":engine:test --tests '*.query.*' --tests '*Laid*' --tests '*Table*' :sim:test --tests '*Proof*' --tests '*Picture*' --tests '*HeldPapers*' --tests '*FairMedia*'"
def fix(b):
    n,f,a,c=b
    if n.startswith('07d'): return (n,f,'''it.shelf !=
                PhotoTable.Shelf.Gone''','it.shelf != null || it.shelf != PhotoTable.Shelf.Gone')
    if n.startswith('07m'): return (n,f,'sent.filter { op(it) is Op.Say && isPicture(it) }','sent.filter { isPicture(it) }')
    return b
OLD=[fix(b) for b in B]
NEW=[
('09B a hearing in a branch closes for those outside too',CH+'HearingReaders.kt','behind > last && sitting.from.pc < jump','behind > last',SEAL),
('09C a line struck after every answer tells him',CH+'HearingReaders.kt','.takeIf { marks.distinct().size > ALIKE }','.takeIf { marks.size > ALIKE }',SEAL),
('09D what is open hides what is sure',CH+'SealLeaks.kt','listOfNotNull(sure ?: open.firstOrNull())','listOfNotNull(open.firstOrNull() ?: sure)',SEAL),
('09E a paper put in after one answer is not asked',CH+'HearingReaders.kt','.map { it.by to it.item }','.map { it.by }.take(0)',SEAL),
('07n the robot sees the chats of every phone',Q+'InHand.kt','held == null || (phones?.deviceOf(it)?.id ?: held) == held','held == null || phones?.deviceOf(it) != null || true',EN),
('07o the robot sees the gallery of every phone',Q+'InHand.kt','held in listOf(null, it.phone) && ','',EN),
('07p the check looks at every phone',K,') = held == null || phone == null || phone == held',') = held == phone || true',PH),
('07q an answer on the other phone is let through',CH+'PhoneReach.kt','pictureAway(target) == null && target.parts()','target.parts()',PH),
('07r a film in a chat has a page',K,'op(it) is Op.Say && isPicture(it)','op(it) is Op.Say',PH),
('07s the table shows the words of then',Q+'OpenCase.kt','onTable(paper) ?: laid(thread, seq)','laid(thread, seq) ?: onTable(paper)',EN),
('07t the picture on the other phone is said twice',CH+'FairPlay.kt','ways.takeIf { all -> all.any { way -> way.none { it.away } } }','ways.ifEmpty { null }',PH),
('07u nobody can point into a film in a chat',Q+'InHand.kt','target.asset in view.broughtFiles(chats) ||\n','false ||\n',EN),
]
TT.update({b[0].split()[0]:b[4] for b in NEW})
for k in list(TT):
    if ':sim:test' in TT[k]: TT[k]=TT[k].replace("'*PictureInHand*'","'*Picture*'")
B=[b[:4] for b in NEW[:4]]+[b for b in OLD if b[0][:2]=='07']+[b[:4] for b in NEW[4:]]+[b for b in OLD if b[0][:2]!='07']
KNOWN=[]

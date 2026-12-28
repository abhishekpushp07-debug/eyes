"""Derive QA indexes from the fully edited manuscripts. Headers are stable, indexes start at zero."""
from pathlib import Path as P
import csv,json,collections
home=P(__file__).resolve().parent
def table(name,header,records):
 with (home/(name+'.csv')).open('w',encoding='utf-8-sig',newline='') as f:
  w=csv.writer(f)
  w.writerow(header)
  for row in records:w.writerow([("'"+v if isinstance(v,str) and v[:1] in ('=','+','-','@') else v) for v in row])
 to=home/(name+'.csv')
 assert sum(1 for _ in csv.reader(to.open(encoding='utf-8-sig')))==len(records)+1
def pack(x):return json.dumps(x,ensure_ascii=False,separators=(',',':'))
choices=[];docs=[];stats=[];phones=[]
for n in range(1,16):
 c=json.loads((home/f'{n:02}.json').read_text())
 refs=collections.defaultdict(list)
 opts=0
 for v in c['ev']:
  if v['k']=='phone':phones.append([n,v['i'],v.get('time'),v['t'],c.get('aim',{}).get(v['i'],'See oldart.js' if n<4 else '')])
  for k in (v.get('m',[])+v.get('ref',[])+([v['t']] if v['k']=='paper' else [])):refs[k].append(v['i'])
  for j,o in enumerate(v.get('o',[])):
   opts+=1
   for k in o.get('p',[]):refs[k].append(str(v['i'])+'/'+str(j))
   choices.append([n,v['i'],v.get('g',''),v.get('retry'),v.get('mode'),v['t'],j,o.get('a'),o.get('r'),pack(o)])
 for key in ('p','media'):
  for k,d in c[key].items():docs.append([n,k,d.get('kind','paper'),d.get('title') or d.get('t'),', '.join(refs[k]),pack(d)])
 stats.append([n,'Shaadi mein qatl' if n==1 else c['title'],c['date'],len(c['ev']),sum(v['k']=='q' for v in c['ev']),opts,len(c['p']),len(c['media'])])
table('Decisions',['Chapter','ID','Condition','Retry','Mode','Prompt','Index','Action','Response','Option as JSON'],choices)
table('Evidence',['Chapter','ID','Kind','Title','References in this chapter','Record as JSON'],docs)
table('Chapters',['Chapter','Title','Date','Events','Prompts','Options','Documents','Media records'],stats)
table('Phones',['Chapter','ID','Clock','Perspective','Player aim'],phones)
print(len(choices),'options,',len(docs),'chapter records,',len(phones),'perspective cues')

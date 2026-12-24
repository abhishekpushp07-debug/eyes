import gzip,json,tomllib,math,collections
z=json.loads(gzip.decompress(open("build/titles/tareekh/s1/e01.pack","rb").read()[5:]))
cast=tomllib.load(open("titles/tareekh/cast.toml","rb"))
contacts={i['id']: i for i in cast['contacts']}
items=[];flags=set();waits=collections.Counter();clock=None;context=None;last=None
def emit(o):
 global clock,context,last
 kind=o['type']
 if kind=='enter':
  context=str(o['context'])
  return
 if kind=='hold':
  waits["silence"]+=6000
  return
 if kind=='sys' and o['event']['kind']=='draft.deleted': waits["draft"]+=5300
 prev=clock
 if o.get('at') is not None: clock=o['at']
 delta=0 if clock is None or prev is None else clock-prev
 delay=300 if delta<=0 else min(4200,450+round(650*math.log1p(delta)))
 if kind=='say':
  c=contacts[o['from']]
  cps=c.get("typing",{}).get("cps",18)
  n=len(o['body'].get("text",""))
  automatic=0 if c.get("kind") in ("ME","SYSTEM") or not c.get("typing",{}).get("indicator",True) else (max(350,min(3600,round(1000*n/cps))) if n else 350)
  waits["typing"]+=automatic
  if delta==0 and last==o["from"]:delay=c.get("typing",{}).get("burstGapMs",300)
 if items and items[-1][1]!=context or not items: waits["focus"]+=1000
 waits["gap"]+=delay
 items.append((clock,context,kind,delay))
 last=o.get('from')
i=0
while i<len(z['ops']):
 o=z['ops'][i];i+=1;k=o['type']
 if k=='jumpUnless':
  if o["expr"] not in ['ASKED','RIG','WHY','WENT','LEAVE']: i=o['to']
 elif k=='ask':
  c=z["interactions"][o["interaction"]];op=c["options"][0]
  waits["choice"]+=2000
  if op.get('say') is None: emit({"type":"action"})
  for e in op["outcome"]: emit(e)
 elif k=='page': waits["page"]+=2000
 elif k=='lock': waits["lock"]+=2000
 else:
  if k=='say' and contacts[o['from']].get("kind")=="ME":
   waits["send"]+=1000
   waits["compose"]+=round(1000*len(o['body'].get('text',''))/18)
  emit(o)
print(len(items),waits,sum(waits.values())/60000)
print(sum(v*(.55 if k in ("typing","draft","compose") else .45 if k in ("gap","lock","silence") else 1) for k,v in waits.items())/sum(waits.values()))

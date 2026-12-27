"""Original foley, no sample library. Python standard library."""
import random,math,wave,array,sys
random.seed(302)
rate=44100
def save(path,vals):
 with wave.open(path,'wb') as f:
  f.setparams((1,2,rate,0,'NONE','NONE'))
  x=array.array('h',(int(max(-1,min(1,v))*31000) for v in vals))
  if sys.byteorder!='little': x.byteswap()
  f.writeframes(x.tobytes())
def snap(t,f):
 if t<0 or t>.12:return 0
 return math.exp(-95*t)*(.35*math.sin(6.28*f*t)+.14*math.sin(6.28*f*1.7*t)+random.uniform(-.5,.5))
def kat():
 for i in range(11025):
  t=i/rate
  yield .24*snap(t-.02,1240)+.43*snap(t-.048,1680)+.12*snap(t-.066,758)+.045*snap(t-.13,430)
def morning():
 low=0
 for i in range(30*rate):
  t=i/rate
  low=.964*low+.036*random.uniform(-1,1)
  bed=.28*low+.009*math.sin(2*math.pi*50*t)
  train=math.exp(-.064*(t-14)**2)
  bed+=train*(.49*low+.024*math.sin(2*math.pi*(89*t-.58*t*t))+.045*snap(t%.48,680)+.06*snap((t+.12)%.48,390))
  if t<4:bed+=.15*snap((t+.1)%.7,1650)+.09*snap((t+.24)%.7,600)
  for at in (6.28,12.28,19.07,23.96,26.92):
   if at<t<at+.33:bed+=.085*math.sin(6.28*143*t)*min(1,80*(t-at))*max(0,min(1,25*(at+.33-t)))*(.9+.1*math.sin(t*80))
  yield bed*min(1,t*4,(30-t)*2)
save('../assets/kat.wav',kat())
save('morning.wav',morning())

import math,random
def run(S,W,freq,amp=1.5,step=.02,held=45,right=20,phase=0,pre=2,post=2):
    # returns (max drift before raising, swing in last second after, mean, time to reach 90%)
    ax=[0,0,0];prev=None;out=None;aim=[0,0];lamp=[0,0];over=None;res=[]
    n1=int(pre/step);n2=int(post/step);trem=.010472;reach=.436332-trem
    el=0
    for i in range(n1+n2):
        up=math.radians(held);s=math.radians(0 if i<n1 else right)
        p=[math.cos(up)*math.sin(s),math.sin(up),math.cos(up)*math.cos(s)]
        a=amp*math.sin(2*math.pi*freq*i*step+phase)
        p=[v*9.81+a for v in p]
        el=i*step
        st=1 if i==0 else step
        lp=1-math.exp(-st/S)
        mean=st/(el+st) if i else 1
        t= mean if el<W else lp
        t=max(t,lp) if mode=='max' else t
        for k in range(3): ax[k]+=(p[k]-ax[k])*t
        x,y,z=ax;g=math.sqrt(x*x+y*y+z*z);e=.35*g
        r=math.atan(-x*z/max(z*z,e*e));pi=math.atan2(y,z*math.cos(r)-x*math.sin(r))
        T=[math.cos(r),0,math.sin(r),math.sin(pi)*math.sin(r),math.cos(pi),-math.sin(pi)*math.cos(r),-math.cos(pi)*math.sin(r),math.sin(pi),math.cos(pi)*math.cos(r)]
        if el<W: res.append(tuple(lamp));continue
        if over is None: over=[T[2],T[5],T[8]];res.append(tuple(lamp));continue
        l=lambda c:sum(T[q*3+c]*over[q] for q in range(3))
        o=l(2)
        if o>0:
            R=math.atan2(l(0),o);D=-math.atan2(l(1),o)
            aim=[min(max(aim[0],R-trem),R+trem),min(max(aim[1],D-trem),D+trem)]
        tr=1-math.exp(-step/.08);rr=max(reach,math.hypot(*aim))
        lamp=[lamp[k]+(aim[k]/rr-lamp[k])*tr for k in (0,1)];res.append(tuple(lamp))
    d=max(math.hypot(*q) for q in res[:n1]);last=[q[0] for q in res[-50:]]
    m=sum(last)/50
    t90=next((i-n1)*step for i in range(n1,n1+n2) if res[i][0]>.9*m)
    return d,max(last)-min(last),m,t90
if __name__=='__main__':
  for mode in('max','mean'):
    for S in(.2,.25,.3):
      for W in(.2,.3,.4,.5):
        row=[]
        for f in(10,5,3,7,13):
            rs=[run(S,W,f,phase=ph) for ph in(0,.8,1.6,2.4,3.2,4,4.8,5.6)]
            row.append('%.0fHz d%.3f sw%.3f'%(f,max(r[0] for r in rs),max(r[1] for r in rs)))
        print(mode,S,W,'t90 %.2f'%rs[0][3],' | '.join(row))

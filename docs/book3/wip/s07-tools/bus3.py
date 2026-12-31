import math,itertools
D=math.radians; STEP=.02; N=150; SM=.08
def run(cfg,f,ph,amp=1.5,held=45,poses=((0,0),(20,0),(0,0),(0,20))):
    """middle, right raised, back to the middle, top raised: three seconds each, as the test holds it"""
    W,win,order,S,lead,box=cfg; lead=D(lead); R=D(25)-lead
    st=[[0.]*3 for _ in range(order)]; acc=[0.]*3; ws=0; over=None; aim=[0.,0.]; lamp=[0.,0.]; out=[]; hist=[[] for _ in range(2)]; n=0
    for (r,t) in poses:
        for i in range(N):
            el=n*STEP; u=D(held+t); s=D(r); a=amp*math.sin(2*math.pi*f*i*STEP+ph); n+=1
            p=[math.cos(u)*math.sin(s)*9.81+a,math.sin(u)*9.81+a,math.cos(u)*math.cos(s)*9.81+a]
            if box:
                q=p
                for h in hist:
                    h.append(q); del h[:-box]
                    q=[sum(v[k] for v in h)/len(h) for k in range(3)]
                src=q
                if el<W-1e-9: out.append(tuple(lamp)); continue
            elif el<W-1e-9:
                w=math.sin(math.pi*(el+STEP/2)/W)**2 if win else 1; ws+=w
                for k in range(3): acc[k]+=(p[k]-acc[k])*w/ws
                for q in st: q[:]=acc
                out.append(tuple(lamp)); continue
            else:
                tr=1-math.exp(-STEP/S); q=p
                for m in st:
                    for k in range(3): m[k]+=(q[k]-m[k])*tr
                    q=m
                src=q
            x,y,z=src; e=.35*math.sqrt(x*x+y*y+z*z)
            ro=math.atan(-x*z/max(z*z,e*e)); pi=math.atan2(y,z*math.cos(ro)-x*math.sin(ro)); c,sn,cp,sp=math.cos(ro),math.sin(ro),math.cos(pi),math.sin(pi)
            T=[c,0,sn,sp*sn,cp,-sp*c,-cp*sn,sp,cp*c]
            if over is None: over=[T[2],T[5],T[8]]; out.append(tuple(lamp)); continue
            l=lambda ax:sum(T[q*3+ax]*over[q] for q in range(3)); o=l(2)
            if o>0:
                A=math.atan2(l(0),o); B=-math.atan2(l(1),o)
                aim=[min(max(aim[0],A-lead),A+lead),min(max(aim[1],B-lead),B+lead)]
            tr=1-math.exp(-STEP/SM); rr=max(R,math.hypot(*aim)); lamp=[lamp[k]+(aim[k]/rr-lamp[k])*tr for k in (0,1)]; out.append(tuple(lamp))
    a,b,c,d=[out[k*N:(k+1)*N] for k in range(4)]
    last=[q[0] for q in b[-50:]]; m=sum(last)/50
    off=max(abs(m-.8),abs(c[-1][0]),abs(c[-1][1]),abs(d[-1][0]),abs(d[-1][1]+.8))
    t90=next((i*STEP for i in range(N) if b[i][0]>.72),9)
    return max(math.hypot(*q) for q in a),max(last)-min(last),off,t90
if __name__=='__main__':
    PH=[k*math.pi/4 for k in range(8)]; F=(3,4,5,7,10,13); rows=[]
    cfgs=[(W,win,o,S,l,0) for W in(.6,.8) for win in(0,1) for o in(2,3) for S in(.12,.15,.2) for l in(.6,.9)]+[(W,0,0,0,l,b) for W in(.64,.7) for b in(16,17,18) for l in(.6,.9)]
    for cfg in cfgs:
        rs=[run(cfg,f,ph) for f in F for ph in PH]; q=run(cfg,3,0,amp=0)
        rows.append((max(r[0] for r in rs)<.02 and max(r[1] for r in rs)<.02 and max(r[2] for r in rs)<.04 and q[2]<.04,cfg,[round(max(r[k] for r in rs),3) for k in range(3)],'calm off %.3f t90 %.2f'%(q[2],q[3])))
    for r in sorted(rows,key=lambda r:(-r[0],r[3][-4:])): print(*r)

# role, dark, light
tokens = '''
surface0 0E1518 F5F7F6
surface1 151E21 FFFFFF
surface2 1E282C EBF0EF
surface3 283337 E0E8E7
onSurfaceHigh F2F7F6 111D20
onSurfaceMedium CFDAD9 334444
onSurfaceLow B0C1C1 495858
outline 536566 9FADAD
accent 83D9C7 006858
onAccent 082D28 FFFFFF
danger FFADA4 9F2D27
bubbleIn 202B30 FFFFFF
bubbleOut 154239 CEF0E5
onBubbleIn F2F7F6 142122
onBubbleOut E9FCF6 0B2D26
pill 263236 E2EAE8
link A1D2FF 0F5382
proofRight 90E6BF 116440
proofPartial F6CD85 784702
proofWrong FFADA4 9F2D27
pin E8D59D 70521B
paper F1EADB FBF6EB
onPaper 2C2C27 292921
scrim A6000608 73060E12
'''.strip().splitlines()
names,dark,light=zip(*(r.split() for r in tokens))
def luminance(code):
    def gamma(channel):
        return channel/12.92 if channel<=.04045 else ((channel+.055)/1.055)**2.4
    rgb=(gamma(int(code[n:n+2],16)/255) for n in (0,2,4))
    return sum(v*c for v,c in zip(rgb,(.2126,.7152,.0722)))
def contrast(a,b):
    low,high=sorted([luminance(a),luminance(b)])
    return (high+.05)/(low+.05)
if __name__=='__main__':
    for mode,values in [('dark',dark),('light',light)]:
        t=dict(zip(names,values))
        pairs=[('onAccent','accent'),('onPaper','paper'),('onBubbleIn','bubbleIn'),('onBubbleOut','bubbleOut')]
        for fg in ('onSurfaceHigh','onSurfaceMedium','onSurfaceLow','accent','link','pin','danger','proofRight','proofPartial','proofWrong'):
            for bg in (*names[:4],'pill','bubbleIn','bubbleOut'):
                pairs.append((fg,bg))
        scores=[(contrast(t[fg],t[bg]),fg,bg) for fg,bg in pairs]
        print(mode,len(scores),sorted(scores)[:6])

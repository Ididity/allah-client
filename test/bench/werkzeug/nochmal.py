import sys,re,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
# nochmal.py <läufe> : was bringt der zweite Anlauf? Nach Grund und nach Wert vor dem Abbruch
B='@ABLAGE@/bench/'
st=collections.defaultdict(list)
for n in sys.argv[1:]:
    for i,q in load(B+n+'.log').items():
        val=None; done=False; pops0=0
        for x in q['log']:
            m=re.search(r'Ziel (\d) Leben .*?Wert ([\d.]+)',x)
            if m: val=float(m[2]); pops0=3-int(m[1])
            m=re.search(r'(Von hier aus reicht es nicht|Der erste Crystal reicht so nicht|Kein Plan mehr|Er ist wieder am Boden|Dein Schlag hebt ihn zu wenig).*(noch einmal)',x)
            if m and not done: done=True; st[m[1][:28],pops0].append((val,q['pops'],i,n))
        if not done: st['ohne',0].append((None,q['pops'],i,n))
for k,v in sorted(st.items(),key=lambda x:-len(x[1])):
    a=[p for _,p,_,_ in v]
    print('%-30s vorher %d Pops  n=%3d  Schnitt %.2f  3+: %.0f%%  0: %.0f%%'%(k[0],k[1],len(v),sum(min(3,p) for p in a)/len(a),sum(p>=3 for p in a)*100/len(a),sum(p==0 for p in a)*100/len(a)))
    if v[0][0] is not None:
        for lo,hi in((0,.01),(.01,.8),(.8,1.1),(1.1,1.4),(1.4,1.8),(1.8,9)):
            w=[p for x,p,_,_ in v if x is not None and lo<=x<hi]
            if w: print('      Wert %.2f–%.2f: n=%3d Schnitt %.2f'%(lo,hi,len(w),sum(min(3,p) for p in w)/len(w)))

# sicher.py <laeufe...> : Wie stark aendert sich der ausgerechnete Schaden noch, bis es wirklich knallt? Je nach Ticks Vorlauf, nur wenn Stelle und Zeit gleich blieben
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
D='@ABLAGE@/bench/'
E=collections.defaultdict(list)
for f in sys.argv[1:]:
    q=load(D+f+'.log')
    for i,r in q.items():
        plan={}; n=0
        for y in r['log']:
            m=re.match(r't(\d+) (.*)',y)
            if not m: continue
            t=int(m[1]); x=m[2]
            g=re.search(r'geprüft: \[(-?\d+) (-?\d+) (-?\d+) o(-?\d+) c(-?\d+) @(\d+) ([\d.]+)/([\d.]+) (\d+)%',x)
            if g: plan[t]=(tuple(int(g[k]) for k in (1,2,3)),int(g[6]),float(g[7]),float(g[8]),int(g[9]))
            b=re.match(r'Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+),.*: ([\d.]+) von ([\d.]+)',x)
            if b:
                n+=1; p=tuple(int(b[k]) for k in (1,2,3)); d=float(b[4]); nd=float(b[5])
                for k in range(1,13):
                    a=plan.get(t-k)
                    if a and a[0]==p and a[1]==k: E[(r['art'],min(n,2),k)].append((d-nd)-(a[2]-a[3]))
q=lambda s,p: s[min(len(s)-1,int(len(s)*p))]
for k in sorted(E):
    s=sorted(E[k])
    if len(s)>=15: print('%-7s Crystal %s Vorlauf %2d n=%4d  5%% %+5.1f 10%% %+5.1f 25%% %+5.1f Mitte %+5.1f 75%% %+5.1f 90%% %+5.1f'%(k[0],'1' if k[1]==1 else '2+',k[2],len(s),q(s,.05),q(s,.1),q(s,.25),q(s,.5),q(s,.75),q(s,.9)))

# bahn.py <läufe…> : Wie gut stimmt die Vorhersage nach einem Crystal? Vergleicht die geplante Stelle für den nächsten Crystal mit der echten Bahn.
# Verschiebung: um so viele Ticks war er wirklich weiter (+) oder zurück (-)
import re,sys,collections,math
D='@ABLAGE@/bench/'
st=collections.defaultdict(list); ex=[]
for f in sys.argv[1:]:
    cur=[]
    for l in open(D+f+'.log',errors='replace'):
        if 'ERGEBNIS' in l:
            q=l.split('ERGEBNIS ')[1].split('|'); pos={}; plan={}; bl=[]
            for x in cur:
                m=re.search(r'\] t(\d+) (.*)',x)
                if not m: continue
                t=int(m[1]); y=m[2]
                if y.startswith('Spur'):
                    g=re.search(r'\|0 (\S+) (\S+) (\S+)',y)
                    if g: pos[t]=tuple(map(float,g.groups()))
                elif y.startswith('Ziel'):
                    p=re.findall(r'\[(-?\d+ -?\d+ -?\d+) o\S+ c\S+ @(-?\d+) [^\]]*\] <(\S+) (\S+) (\S+)\|',y)
                    plan[t]=[(int(a[1]),float(a[2]),float(a[3]),float(a[4])) for a in p]
                elif y.startswith('Crystal gesprengt'): bl.append(t)
            for i,t in enumerate(bl):
                p=plan.get(t)
                if not p or len(p)<2 or p[0][0]>0: continue
                k,x0,y0,z0=p[1]
                if t+k not in pos or (i+1<len(bl) and bl[i+1]<t+k): continue
                a=pos[t+k]; d=math.dist(a,(x0,y0,z0))
                best=min(((math.dist(pos[t+k+s],(x0,y0,z0)),s) for s in range(-4,5) if t+k+s in pos),default=(9,0))
                key=(q[1],q[2]); st[key].append((d,-best[1],best[0],a[1]-y0)); 
                if d>1.0: ex.append((f,q[0],q[1],q[2],q[11],q[12],i,k,round(d,2),-best[1],round(best[0],2),round(a[1]-y0,2)))
            cur=[]
        elif 'Auto T-Tap' in l: cur.append(l)
for k in sorted(st):
    v=st[k]; n=len(v); s=sorted(a[0] for a in v); c=collections.Counter(a[1] for a in v)
    print('%-7s %-5s n=%4d  Fehler Mitte %.2f, 80%% %.2f, 95%% %.2f  über 0,5: %3.0f%%  Verschiebung %s'%(k[0],k[1],n,s[n//2],s[int(n*.8)],s[int(n*.95)],100*sum(a>0.5 for a in s)/n,dict(sorted(c.items()))))
print(len(ex)); 
for e in ex[:25]: print(e)

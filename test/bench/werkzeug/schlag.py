# schlag.py <laeufe...> : Schlaege beim T-Tap. Wie oft war einer dran und ging nicht, und wie viele Ticks hat das gekostet
import re,collections,sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
D='@ABLAGE@/bench/'
for f in sys.argv[1:]:
    if f=='-v': continue
    q=load(D+f+'.log'); dran=gleich=spaeter=nie=0; warte=collections.Counter(); bad=[]; done=0; nochmal=0
    for i,r in q.items():
        log=[]
        for y in r['log']:
            m=re.match(r't(\d+) (.*)',y)
            if m: log.append((int(m[1]),m[2]))
        nochmal+=any('Schlag kam nicht an' in x for t,x in log)
        done+=sum('Schlag in der Luft mit' in x for t,x in log)
        # Folgen von Ticks, in denen der Schlag sofort dran war
        k=0; start=None
        for n,(t,x) in enumerate(log):
            if not x.startswith('Ziel'): continue
            now=re.search(r'geprüft: Schlag@0\b',x) is not None
            hit=any(t2==t and 'Schlag in der Luft mit' in x2 for t2,x2 in log[n:n+12])
            if now:
                if start is None: start=t; k=0
                k+=1
                if hit:
                    dran+=1; gleich+=k==1; spaeter+=k>1; warte[k-1]+=1; start=None
            elif start is not None:
                dran+=1; nie+=1; warte[k]+=1; bad.append((i,start-log[0][0],k)); start=None
    print(f,'Kämpfe',len(q),'| Luftschläge gemacht',done,'| war dran',dran,'davon sofort',gleich,'später',spaeter,'gar nicht',nie,'| verlorene Ticks',dict(sorted(warte.items())),'| Schlag kam beim Server nicht an',nochmal)
    if '-v' in sys.argv: print('  ',bad[:20])

# dauer.py <laeufe...> : Wie viele Ticks vom Schlag bis zum 1./2./3. Totem, und was die langsamen Kaempfe aufhaelt
import re,collections,sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
D='@ABLAGE@/bench/'
q3=lambda v,p: sorted(v)[min(len(v)-1,int(len(v)*p))] if v else None
for f in sys.argv[1:]:
    q=load(D+f+'.log'); T=[[],[],[]]; why=collections.Counter(); slow=0; full=0; art=collections.defaultdict(list)
    for i,r in q.items():
        t0=None; pops=[]; k=collections.Counter()
        for y in r['log']:
            m=re.match(r't(\d+) (.*)',y)
            if not m: continue
            t=int(m[1]); x=m[2]
            if t0 is None: t0=t
            if re.match(r'Totem \d geplatzt',x): pops.append(t-t0)
            if 'laufe noch einmal ran' in x or 'schlage noch einmal' in x: k['neuer Schlag']+=1
            if 'Schlag in der Luft mit' in x: k['Luftschlag']+=1
            if 'noch nicht da' in x: k['Blick/Hand noch nicht da']+=1
            if 'kein Klick' in x or 'abgelehnt' in x or 'kam nicht' in x: k['Klick ging nicht']+=1
            if 'laufe herum' in x: k['herumgelaufen']+=1
        for n,p in enumerate(pops[:3]): T[n].append(p)
        if len(pops)>=3:
            full+=1; art[r['bewegung']].append(pops[2])
            if pops[2]>34:
                slow+=1
                why.update([' + '.join(sorted(k)) or 'nichts davon'])
    print(f,'Kämpfe',len(q),'volle',full)
    for n in range(3): print('  Totem',n+1,'Mitte',q3(T[n],.5),'25%',q3(T[n],.25),'75%',q3(T[n],.75),'90%',q3(T[n],.9))
    print('  langsamer als 34 Ticks:',slow,dict(why.most_common(8)))
    print('  Mitte je Bewegung:',{k:(q3(v,.5),q3(v,.9),len(v)) for k,v in art.items()})

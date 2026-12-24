# dran.py <läufe…> : Wie lange dauert es von "der Schlag könnte jetzt kommen" bis er kommt?
import re,sys,collections
S='@ABLAGE@/'
sys.path.insert(0,S+'tools')
from benchsum import load
ges=collections.Counter(); rest=[]
for n in sys.argv[1:]:
    if n.startswith('-'): continue
    a=load(S+'bench/'+n+'.log')
    for i,q in a.items():
        by=collections.defaultdict(list)
        for x in q['log']:
            m=re.match(r't(\d+) (.*)',x)
            if m: by[int(m.group(1))].append(m.group(2))
        start=last=None
        ts=sorted(by)
        for t in ts:
            hit=any(z.startswith('Schlag mit') for z in by[t])
            due=False
            for s in by[t]:
                m=re.match(r'Vor dem Schlag: Abstand ([\d.]+), lädt noch 0, Sprint true, Schutz 0, hebt true',s)
                if m and float(m.group(1))<2.9: due=True
            if due and start is None: start=t
            if due: last=t
            if hit:
                if start is not None: ges['nach %d'%(t-start) if t-start<=3 else 'nach 4-12' if t-start<=12 else 'später']+=1
                start=None
            elif start is not None and t-last>14:
                ges['kam nicht']+=1; rest.append((n,i,start,q['bewegung'],q['land'],'Pops',q['pops'])); start=None
        if start is not None:
            ges['kam nicht']+=1; rest.append((n,i,start,q['bewegung'],q['land'],'Pops',q['pops']))
print(dict(sorted(ges.items())),'gesamt',sum(ges.values()))
if '-v' in sys.argv:
    for r in rest: print(*r)

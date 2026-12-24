"""Kämpfe, die nicht alle Totems schaffen: Wie weit ist er weg, sobald er wieder verwundbar ist, und wie hoch über dem Boden bzw. über mir?"""
import sys,re,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
B='@ABLAGE@/bench/'
g=collections.Counter(); fern=collections.defaultdict(list); alle=0; fehl=0
for f in sys.argv[1:]:
    for i,r in load(B+f+'.log').items():
        if r['start']!='lief': continue
        alle+=1
        p=int(r['pops'])
        if p>=3: continue
        fehl+=1
        z=[]
        letzter=None
        for y in r['log']:
            m=re.match(r'^t(\d+) ',y)
            if m: t=int(m[1])
            else: continue
            m=re.search(r'ich (-?[\d.]+) (-?[\d.]+) (-?[\d.]+).*? er (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',y)
            if m:
                a=list(map(float,m.groups())); z.append((t,((a[0]-a[3])**2+(a[2]-a[5])**2)**.5,a[4]-a[1]))
            m=re.search(r'Totem (\d) geplatzt',y)
            if m: letzter=t
        if letzter is None: g['kein Totem']+=1; continue
        s=[q for q in z if q[0]>=letzter+9][:1]
        if not s: g['Ende vorher, Totems %d'%p]+=1; continue
        d,h=s[0][1],s[0][2]
        fern[p].append((d,h,i,r['bewegung'],r['land']))
print('gestartet',alle,'nicht alle',fehl,dict(g))
for p,v in sorted(fern.items()):
    c=collections.Counter()
    for d,h,*_ in v:
        c['nah bis 6' if d<6 else 'mittel 6 bis 9' if d<9 else 'weit über 9']+=1
        if h<-3: c['tief unter mir']+=1
    print('nach Totem',p,len(v),dict(c),'Mitte',sorted(x[0] for x in v)[len(v)//2])
import os
if os.environ.get('IDS'):
    open(os.environ['IDS'],'w').write(','.join(str(x[2]) for v in fern.values() for x in v if x[0]>=6 or x[1]<-3))

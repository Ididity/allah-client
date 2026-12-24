# loss.py <log> [n] : an welcher Stelle geht der dritte Pop verloren und warum?
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
F=r'(-?[\d.]+)'
S=re.compile(r'(?:\[(-?\d+ -?\d+ -?\d+) o(-?\d+) c(-?\d+) @(\d+) '+F+'/'+F+r' (\d+)%\]|Schlag@(\d+)) <'+' '.join([F]*3)+r'\|'+' '.join([F]*3)+'>')
def shots(x):
    r=[]
    for m in S.finditer(x):
        g=m.groups()
        if g[7] is not None: r.append(dict(hit=1,at=int(g[7]),p=0,he=[float(v) for v in g[8:11]],me=[float(v) for v in g[11:14]]))
        else: r.append(dict(hit=0,spot=g[0],o=int(g[1]),c=int(g[2]),at=int(g[3]),dmg=float(g[4]),need=float(g[5]),p=int(g[6])/100,he=[float(v) for v in g[8:11]],me=[float(v) for v in g[11:14]]))
    return r
r=load(sys.argv[1]);n=int(sys.argv[2]) if len(sys.argv)>2 else 0
cause=collections.Counter();ex=collections.defaultdict(list)
for i,q in sorted(r.items()):
    if q['pops']>=3 or q['start']!='lief': continue
    prev=None;ev=[];found=[]
    for x in q['log']:
        m=re.match(r't(\d+) (.*)',x)
        if not m: continue
        t=int(m[1]);x=m[2]
        if x.startswith('Ziel'):
            goal=int(x[5]);sh=shots(x);e=3-goal+sum(s['p'] for s in sh)
            if prev and e<prev[1]-0.6:
                pt,pe,ps=prev;why='Suche'
                lost=[v for v in ev if 'noch nicht da' in v or 'kein Klick' in v or 'abgelehnt' in v]
                a=ps[0] if ps else None
                if lost: why=re.sub(r' bei.*|: -?\d.*','',lost[0])
                elif 'Crystal gesprengt' in ' '.join(ev) and goal>int(3-(pe-sum(s['p'] for s in ps))): why='nach dem Sprengen'
                found.append((t,why,round(pe,1),round(e,1),ev[:3]))
            prev=(t,e,sh);ev=[]
        else: ev.append(x)
    first=None
    for x in q['log']:
        if 'Ziel' in x:
            sh=shots(x);first=sum(s['p'] for s in sh);break
    if first is None: k='kein Plan gerechnet'
    elif found:
        k='%s'%(found[-1][1])
    elif first<2.5: k='von Anfang an kein Plan für 3 (%.0f)'%first
    else: k='?'
    cause[k]+=1;ex[k].append((i,q['pops'],q['art'],q['bewegung'],q['land'],q['schwer'],q['leben'],[f[:4] for f in found][-3:]))
for k,c in cause.most_common():
    print('%3d  %s'%(c,k))
    for e in ex[k][:n]: print('       ',e)

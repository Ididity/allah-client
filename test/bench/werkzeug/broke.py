# broke.py <log> [n] : woran scheitert der alte Plan in dem Tick, in dem der dritte Pop verloren geht?
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
import importlib.util
src=open('@ABLAGE@/tools/loss.py').read().split("r=load(")[0]
exec(src)
r=load(sys.argv[1]);n=int(sys.argv[2]) if len(sys.argv)>2 else 0
C=collections.Counter();ex=collections.defaultdict(list)
for i,q in sorted(r.items()):
    if q['pops']>=3 or q['start']!='lief': continue
    prev=None;L=q['log'];last=None
    for j,x in enumerate(L):
        m=re.match(r't(\d+) Ziel (\d)',x)
        if not m: continue
        t=int(m[1]);goal=int(m[2]);sh=shots(x);e=3-goal+sum(s['p'] for s in sh)
        if prev and e<prev[1]-0.6:
            why=[y for y in L[j:j+4] if 'Alter Plan' in y and y.startswith('t%d '%t)]
            last=(t,prev,e,sh,why[0].split('Alter Plan:')[1] if why else '')
        prev=(t,e,sh)
    if not last: continue
    t,p,e,sh,why=last
    k=re.sub(r' bei [^@]*','',why.split(';')[0]); st=re.sub(r'@-?\d+','',k).strip() or 'kein Grund'
    C[st]+=1; ex[st].append((i,q['pops'],q['art'],q['bewegung'],q['land'],t,round(p[1],1),round(e,1),[ (s.get('spot'),s['at'],s.get('dmg'),s.get('need')) for s in p[2]],[ (s.get('spot'),s['at'],s.get('dmg'),s.get('need')) for s in sh],why[:150]))
for k,c in C.most_common():
    print('%3d  %s'%(c,k))
    for e in ex[k][:n]: print('       ',e)

# rawcheck.py <log> : stimmt der erwartete rohe Schaden mit dem echten überein?
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
r=load(sys.argv[1]);d=collections.defaultdict(list);bad=[]
for i,q in sorted(r.items()):
    e=[float(m[1]) for x in q['log'] for m in [re.search(r'gesprengt.*roh ([\d.]+)',x)] if m]
    w=[float(m)*(1.5 if q['schwer']=='schwer' else 1) for m in re.findall(r'C([\d.]+):',q['treffer'])]
    if not e or q['art']=='Husk': continue
    k=q['art']+(' ping '+q['ping'].rstrip('s') if q['art']=='Mensch' else '')+' ich '+q['meins']
    if len(e)!=len(w): d[k].append(None);bad.append((i,k,'erwartet',e,'echt',w));continue
    for a,b in zip(e,w):
        d[k].append(b-a)
        if abs(b-a)>3: bad.append((i,k,q['bewegung'],q['land'],'%.1f statt %.1f'%(b,a)))
for k,v in sorted(d.items()):
    z=sorted(abs(x) for x in v if x is not None)
    if z: print('%-24s n %3d  Median %.1f  90%% %.1f  über 3: %d  Anzahl anders: %d'%(k,len(z),z[len(z)//2],z[int(len(z)*.9)],sum(x>3 for x in z),sum(x is None for x in v)))
for b in bad[:int(sys.argv[2]) if len(sys.argv)>2 else 25]: print('  ',b)

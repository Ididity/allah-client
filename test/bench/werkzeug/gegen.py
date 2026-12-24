# gegen.py <neu> <alt...> : dieselben Varianten, vorher gegen nachher (alt = mehrere Läufe zusammen)
import sys,os,glob,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
D='@ABLAGE@/'
def rd(n):
    r={}
    for f in [D+'bench/'+n+'.log']+glob.glob(D+'run/bench-'+n+'-[0-9]/out.log'):
        if os.path.exists(f): r.update(load(f))
    return r
b=rd(sys.argv[1]); a={}
for n in sys.argv[2:]: a.update(rd(n))
ids=[i for i in b if i in a]; n=len(ids)
f=lambda r,k:sum(r[i]['pops']>=k for i in ids)*100/n
print('gleiche Runden',n,' alt voll %.0f / 2+ %.0f / 1+ %.0f, Schnitt %.2f'%(f(a,3),f(a,2),f(a,1),sum(min(3,a[i]['pops']) for i in ids)/n),' neu voll %.0f / 2+ %.0f / 1+ %.0f, Schnitt %.2f'%(f(b,3),f(b,2),f(b,1),sum(min(3,b[i]['pops']) for i in ids)/n))
c=collections.defaultdict(lambda:[0,0,0,0,0])
for i in ids:
    q=c[b[i]['bewegung']]; q[0]+=1; q[1]+=min(3,a[i]['pops']); q[2]+=min(3,b[i]['pops']); q[3]+=a[i]['pops']>=3; q[4]+=b[i]['pops']>=3
for k,q in sorted(c.items()): print('  %-18s n=%3d Schnitt %.2f -> %.2f  voll %d -> %d'%(k,q[0],q[1]/q[0],q[2]/q[0],q[3],q[4]))

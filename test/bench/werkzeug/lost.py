# lost.py <log> : für jede verlorene Runde die drei Ticks um den Moment, in dem der Plan kippt
import re,sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
src=open('@ABLAGE@/tools/loss.py').read().split("r=load(")[0]
exec(src)
r=load(sys.argv[1]);only=[int(x) for x in sys.argv[2].split(',')] if len(sys.argv)>2 else None
for i,q in sorted(r.items()):
    if q['pops']>=3 or q['start']!='lief' or only and i not in only: continue
    prev=None;L=q['log'];last=None;t0=None
    for j,x in enumerate(L):
        m=re.match(r't(\d+) ',x)
        if m and t0 is None: t0=int(m[1])
        m=re.match(r't(\d+) Ziel (\d)',x)
        if not m: continue
        goal=int(m[2]);sh=shots(x);e=3-goal+sum(s['p'] for s in sh)
        if prev and e<prev[1]-0.6: last=(prev[0],j)
        prev=(j,e)
    print('==',i,q['art'],q['ping'],q['meins'],q['bewegung'],q['land'],q['schwer'],'Pops',q['pops'],q['treffer'][:80])
    if not last: print('   nie ein besserer Plan'); continue
    a,b=last
    for x in L[a:b+4]:
        m=re.match(r't(\d+) (.*)',x)
        if not m: continue
        t=int(m[1])-t0;x=m[2]
        if x.startswith('Spur'):
            n=re.match(r'Spur ich (\S+) (\S+) (\S+) v \S+ \S+ \S+ ?(\S*) w.*? er (\S+) (\S+) (\S+) (.*)',x)
            p=re.findall(r'\|(\d+) (\S+) (\S+) (\S+)',n[8])
            print('      ich %.2f %.2f %.2f %s  er '%(float(n[1]),float(n[2]),float(n[3]),n[4]),' '.join('%s:%.2f/%.2f/%.2f'%(k,float(u),float(h),float(z)) for k,u,h,z in p if int(k) in(0,1,2,3,4,6)))
            continue
        x=re.sub(r' geprüft','',x);x=re.sub(r'(\d+\.\d) ms ','',x)
        print('  %3d %s'%(t,x[:230]))

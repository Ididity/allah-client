import sys; sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
B='@ABLAGE@/bench/'
def st(f,ids=None):
    r=load(B+f+'.log'); r={i:q for i,q in r.items() if ids is None or i in ids}; n=len(r); c=lambda k:sum(1 for q in r.values() if q['pops']>=k)*100/n
    k={a:[q for q in r.values() if q['art']==a] for a in('Bot','Mensch','Husk')}
    return r,'%-5s n=%4d  3+: %.0f%%  2+: %.0f%%  1+: %.0f%%  Schnitt %.2f   '%(f,n,c(3),c(2),c(1),sum(min(3,q['pops']) for q in r.values())/n)+'  '.join('%s %.0f/%.0f'%(a,sum(q['pops']>=3 for q in v)*100/max(1,len(v)),sum(q['pops']>=2 for q in v)*100/max(1,len(v))) for a,v in k.items())
for f in sys.argv[1:]: print(st(f)[1])
if len(sys.argv)>=3:
    a,_=st(sys.argv[-2]);b,_=st(sys.argv[-1])
    print('besser:',[(i,a[i]['pops'],b[i]['pops']) for i in sorted(a) if i in b and min(3,b[i]['pops'])>min(3,a[i]['pops'])])
    print('schlechter:',[(i,a[i]['pops'],b[i]['pops']) for i in sorted(a) if i in b and min(3,b[i]['pops'])<min(3,a[i]['pops'])])

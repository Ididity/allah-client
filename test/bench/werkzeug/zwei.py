import sys,glob,re,collections
# zwei.py <neu> [alt] [-v] : Stand eines Laufs, auch mitten drin. Mit alt: nur dieselben Kämpfe vergleichen
sys.path.insert(0,'/tmp/claude-0/s/299574093942/scratchpad/tools')
import benchsum
S='/tmp/claude-0/s/299574093942/scratchpad/'
def ld(n):
    out={}
    for f in (glob.glob(S+f'bench/{n}.log') if not glob.glob(S+f'run/bench-{n}-*/out.log') else sorted(glob.glob(S+f'run/bench-{n}-*/out.log'))):
        q=benchsum.load(f)
        for r in (q.values() if isinstance(q,dict) else q): out[int(r['id'])]=r
    return out
a=[x for x in sys.argv[1:] if not x.startswith('-')]
def line(t,d,ids):
    n=[int(d[i]['pops']) for i in ids]; m=max(1,len(n))
    tot=sum('Tode' in str(d[i]['notiz']) and int(re.search(r'(\d+) Tode',str(d[i]['notiz'])).group(1))>0 for i in ids)
    print('%-8s %4d Kämpfe  3: %d (%.1f)  >=2: %d (%.1f)  >=1: %d (%.1f)  gestorben %d'%(t,len(n),sum(x>=3 for x in n),100*sum(x>=3 for x in n)/m,sum(x>=2 for x in n),100*sum(x>=2 for x in n)/m,sum(x>=1 for x in n),100*sum(x>=1 for x in n)/m,tot))
N=ld(a[0]); ok=lambda d,i:str(d[i].get('start',''))!='kein Start'
ids=[i for i in N if ok(N,i)]
line(a[0],N,ids)
if len(a)>1:
    A=ld(a[1]); both=[i for i in ids if i in A and ok(A,i)]
    line('  neu',N,both); line('  alt',A,both)
if '-v' in sys.argv:
    for i in sorted(ids):
        if int(N[i]['pops'])<3: print(i,N[i]['pops'],N[i]['bewegung'],N[i]['land'],str(N[i]['notiz'])[-90:])

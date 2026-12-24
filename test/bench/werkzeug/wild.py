import sys,glob,re,collections
# wild.py <läufe…> [-v] : Sondersituationen nach Art, auch mitten im Lauf
sys.path.insert(0,'/tmp/claude-0/s/299574093942/scratchpad/tools')
import benchsum
S='/tmp/claude-0/s/299574093942/scratchpad/'
rows={}
for n in [a for a in sys.argv[1:] if not a.startswith('-')]:
    for f in (sorted(glob.glob(S+f'run/bench-{n}-*/out.log')) or glob.glob(S+f'bench/{n}.log')):
        q=benchsum.load(f)
        for r in (q.values() if isinstance(q,dict) else q): rows[(n,int(r['id']))]=r
g=collections.defaultdict(list); t=[]; kein=0; tod=[]
for (n,i),r in rows.items():
    if str(r.get('start'))=='kein Start': kein+=1; continue
    z=str(r['notiz']); m=re.search(r'Extra (.*)$',z); p=int(r['pops']); t.append(p)
    d=int(re.search(r'(\d+) Tode',z).group(1)) if 'Tode' in z else 0
    if d: tod.append(i)
    for e in (m.group(1).split('+') if m else ['nichts']): g[e].append((p,i,d))
a=max(1,len(t)); print('%d Kämpfe (dazu %d ohne Start)  3: %.1f  >=2: %.1f  >=1: %.1f  gestorben in %s'%(len(t),kein,100*sum(x>=3 for x in t)/a,100*sum(x>=2 for x in t)/a,100*sum(x>=1 for x in t)/a,tod))
for e,v in sorted(g.items(),key=lambda x:sum(p>=3 for p,_,_ in x[1])/len(x[1])):
    k=len(v); print('  %-28s %3d  3: %5.1f  >=2: %5.1f  >=1: %5.1f  tot %d   %s'%(e,k,100*sum(p>=3 for p,_,_ in v)/k,100*sum(p>=2 for p,_,_ in v)/k,100*sum(p>=1 for p,_,_ in v)/k,sum(d for _,_,d in v),' '.join('%d:%d'%(i,p) for p,i,_ in v if p<3)[:110] if '-v' in sys.argv else ''))

# slip.py <log> : wie oft verschiebt sich der Plan von einem Tick zum nächsten, und wobei?
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
F=r'(-?[\d.]+)'
S=re.compile(r'(?:\[(-?\d+ -?\d+ -?\d+) o(-?\d+) c(-?\d+) @(\d+) '+F+'/'+F+r' (\d+)%\]|Schlag@(\d+)) <'+' '.join([F]*3)+r'\|'+' '.join([F]*3)+'>')
def shots(x):
    r=[]
    for m in S.finditer(x):
        g=m.groups()
        if g[7] is not None: r.append(dict(hit=1,spot='Schlag',o=-1,c=-1,at=int(g[7]),p=0,he=[float(v) for v in g[8:11]],me=[float(v) for v in g[11:14]]))
        else: r.append(dict(hit=0,spot=g[0],o=int(g[1]),c=int(g[2]),at=int(g[3]),dmg=float(g[4]),need=float(g[5]),p=int(g[6])/100,he=[float(v) for v in g[8:11]],me=[float(v) for v in g[11:14]]))
    return r
if __name__=='__main__':
    r=load(sys.argv[1]);C=collections.Counter();N=collections.Counter();ex=collections.defaultdict(list);late=collections.Counter()
    for i,q in sorted(r.items()):
        prev=None;ev=[]
        for x in q['log']:
            m=re.match(r't(\d+) (.*)',x)
            if not m: continue
            t=int(m[1]);x=m[2]
            if x.startswith('Ziel'):
                sh=shots(x)
                if prev and prev[1] and sh and t==prev[0]+1 and prev[1][0]['spot']==sh[0]['spot'] and not any('gesprengt' in v for v in ev):
                    a,b=prev[1][0],sh[0]
                    phase='Obsidian' if a['o']>=0 and b['o']>=0 else 'Crystal' if a['c']>=0 and b['c']>=0 else 'Sprengen'
                    N[phase]+=1
                    d=(t+b['at'])-(prev[0]+a['at'])
                    e=max(abs(u-v) for u,v in zip(a['he'],b['he'])) if d==0 else 0
                    why=[re.sub(r' bei.*|: -?\d.*','',v) for v in ev if 'noch nicht da' in v or 'kein Klick' in v or 'abgelehnt' in v]
                    key=(phase,'+%d'%d if d>0 else str(d),why[0] if why else ('Gegner anders' if e>0.3 else ''))
                    if d!=0: C[key]+=1;ex[key].append((i,t))
                prev=(t,sh);ev=[]
            else: ev.append(x)
    for k,c in N.items(): print(k,'Ticks',c)
    for k,c in C.most_common(30): print('%4d %s   %s'%(c,k,ex[k][:4]))

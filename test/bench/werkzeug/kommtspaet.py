# kommtspaet.py <lauf> : wie viele Ticks nach dem Plan knallt der Crystal wirklich?
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
c=collections.Counter(); by=collections.defaultdict(collections.Counter); wait=None; ex=[]
rnd=None; ping=None
for l in open(f'@ABLAGE@/bench/{sys.argv[1]}.log',errors='replace'):
    if 'BENCH] START' in l:
        f=l.split('START ')[1].split('|'); rnd=f[0]; ping=f[3]; wait=None; continue
    m=re.search(r'T-Tap\] t(\d+) (.*)',l)
    if not m: continue
    t=int(m.group(1)); x=m.group(2)
    if x.startswith('Ziel'):
        p=re.search(r'\[(-?\d+ -?\d+ -?\d+) o(-?\d+) c(-?\d+) @(\d+)',x)
        if p: plan=(p.group(1),t+int(p.group(4)),int(p.group(3)))
        else: plan=None
    elif x.startswith('Crystal gesetzt bei'):
        s=x.split('bei ')[1].replace(',','').strip()
        wait=(s,plan[1] if plan and plan[0]==s else None,t)
    elif x.startswith('Crystal gesprengt') and wait:
        s=x.split('bei ')[1].split(', Gegner')[0].replace(',','')
        if s==wait[0] and wait[1] is not None:
            d=t-wait[1]; c[d]+=1; by[ping][d]+=1
            if d>0: ex.append((rnd,d))
        wait=None
    elif x.startswith('Der Crystal kam nicht'):
        c['kam nicht']+=1; by[ping]['kam nicht']+=1; wait=None
n=sum(c.values()); print(n,sorted(c.items(),key=lambda q:-q[1]))
for p,q in sorted(by.items()): print('  mein Ping',p,sum(q.values()),{k:round(v*100/sum(q.values()),1) for k,v in sorted(q.items(),key=lambda z:-z[1])})
print(ex[:20])

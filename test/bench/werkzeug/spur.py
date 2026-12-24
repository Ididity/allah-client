# spur.py <log> : meine eigene Bahn und das Bild vom Gegner: Rechnung gegen Wirklichkeit
import re,sys,collections,math
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
r=load(sys.argv[1])
def P(x):
    m=re.match(r'Spur ich (\S+) (\S+) (\S+) v (\S+) (\S+) (\S+) ?([sbw]*) w (\S+) a (\S+)(.*) er (\S+) (\S+) (\S+)(.*)',x)
    if not m: return None
    g=m.groups()
    d=dict(p=tuple(map(float,g[0:3])),v=tuple(map(float,g[3:6])),f=g[6],yaw=float(g[7]),face=float(g[8]),me={},er=tuple(map(float,g[10:13])),foe={})
    for q in re.findall(r'\|(\d+) (\S+) (\S+) (\S+)',g[9]): d['me'][int(q[0])]=tuple(map(float,q[1:]))
    for q in re.findall(r'\|(\d+) (\S+) (\S+) (\S+)',g[13]): d['foe'][int(q[0])]=tuple(map(float,q[1:]))
    w=re.search(r'wegen (\S+)',g[13]); d['why']=w[1] if w else ''
    return d
def D(a,b): return math.dist(a,b)
def H(a,b): return math.hypot(a[0]-b[0],a[2]-b[2])
own=collections.defaultdict(list);pic=collections.defaultdict(list);worst=[];why=collections.Counter();one=collections.defaultdict(list)
for i,q in sorted(r.items()):
    T={};E=set();plan={}
    for x in q['log']:
        m=re.match(r't(\d+) (.*)',x)
        if not m: continue
        t=int(m[1])
        if m[2].startswith('Spur'):
            d=P(m[2])
            if d: T[t]=d
        elif 'gesprengt' in m[2] or 'Schlag in' in m[2]: E.add(t)
        elif m[2].startswith('Ziel'):
            o=re.search(r'\[(\S+ \S+ \S+) o(-?\d+)',m[2]); plan[t]=(o[1],int(o[2])) if o else None
    for t,d in T.items():
        for k,p in d['me'].items():
            if t+k in T and not any(t<=e<t+k for e in E):
                e=H(p,T[t+k]['p']); own[k].append(e)
                if k==1: one[d['f'] or '-'].append(e)
                if k==5: worst.append((round(e,2),i,t,d['f']))
        for j in range(1,9):
            if t+j in T and not any(t<=e<t+j for e in E):
                a=T[t+j]['er']
                for lag in range(0,6):
                    if 0<=j-lag and (j-lag) in d['foe']: pic[(q['art']+' '+q['ping'].rstrip('s')if q['art']=='Mensch' else q['art'],lag)].append(D(a,d['foe'][j-lag]))
        a,b=plan.get(t),plan.get(t+1)
        if a and b and a[0]==b[0] and a[1]>0 and b[1]>=a[1] and not any(t<=e<t+1 for e in E): why[T[t+1]['why'] if t+1 in T else '?']+=1
def s(v): v=sorted(v); return '%.3f / %.3f'%(v[len(v)//2],v[int(len(v)*.9)])
print('Meine Bahn nach k Ticks (Median / 90%):')
for k in sorted(own): print('  ',k,len(own[k]),s(own[k]))
for f in one: print('   nach 1 Tick, Zustand',f,len(one[f]),s(one[f]))
print('größte:',sorted(worst,reverse=True)[:12])
print('Bild vom Gegner, so viele Ticks hinter der Rechnung:')
for a in sorted({k[0] for k in pic}): print('  ',a,' '.join('%d: %s'%(l,s(pic[(a,l)])) for l in range(6) if pic.get((a,l))))
print('Obsidian verschoben wegen',why.most_common())

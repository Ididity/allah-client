#!/usr/bin/env python3
# vorher.py <läufe…> [-v] : Wie gut stimmt die Vorhersage der Bahnen? Direkt nach jedem Schlag oder Knall wird verglichen, was für k Ticks später vorhergesagt war und was dann wirklich da war (nur solange nichts Neues passiert)
import re,sys,glob,os,collections,math
S='@ABLAGE@'
V='-v' in sys.argv
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
spur=re.compile(r'\[Auto T-Tap\] t(\d+) Spur (.*)')
def zerlege(s):
    a,b=s.split(' er ',1); I={};E={}
    m=re.match(r'ich (\S+) (\S+) (\S+)',a); I[0]=tuple(map(float,m.groups()))
    for k,x,y,z in re.findall(r'\|(\d+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',a): I[int(k)]=(float(x),float(y),float(z))
    for k,x,y,z in re.findall(r'\|(\d+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',b): E[int(k)]=(float(x),float(y),float(z))
    return I,E
def d(a,b): return math.dist(a,b)
def h(a,b): return math.hypot(a[0]-b[0],a[2]-b[2])
for n in sys.argv[1:]:
    if n=='-v': continue
    R=collections.defaultdict(list); M=collections.defaultdict(list); W=[]
    for f in dateien(n):
        cur=None; T={}; ev=[]
        def fertig():
            if cur is None: return
            for i,(art,t) in enumerate(ev):
                nx=ev[i+1][1] if i+1<len(ev) else 10**9
                if t+1 not in T: continue
                I,E=T[t+1]
                for k in (1,2,3,5,8):
                    u=t+1+k
                    if u>nx or u not in T or k not in E: continue
                    e=d(E[k],T[u][1][0]) if 0 in T[u][1] else None
                    if e is not None:
                        R[(art,k)].append(e)
                        if V and k==3 and e>0.15: W.append((cur,t,art,round(e,2)))
                    if k in I: M[(art,k)].append(h(I[k],T[u][0][0]))
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('BENCH] START ')
            if i>=0: fertig(); cur=l[i+13:].split('|')[0]; T={}; ev=[]; continue
            if 'BENCH] ERGEBNIS ' in l: fertig(); cur=None; continue
            m=spur.search(l)
            if m:
                try: T[int(m.group(1))]=zerlege(m.group(2))
                except Exception: pass
                continue
            m=re.search(r'\[Auto T-Tap\] t(\d+) (Start nach deinem Schlag|Schlag in der Luft|Schlag mit|Crystal gesprengt)',l)
            if m: ev.append(({'St':'Bodenschlag','Schlag i':'Luftschlag','Schlag m':'Bodenschlag','Cr':'Crystal'}[m.group(2)[:8] if m.group(2).startswith('Schlag') else m.group(2)[:2]],int(m.group(1))))
    print(n)
    for name,D in (('er',R),('ich',M)):
        for art in ('Bodenschlag','Crystal','Luftschlag'):
            z=[]
            for k in (1,2,3,5,8):
                x=sorted(D.get((art,k),[]))
                if x: z.append(f'+{k}: {x[len(x)//2]:.2f}/{x[int(.9*len(x))]:.2f} ({sum(1 for y in x if y>.15)}/{len(x)})')
            if z: print(f'   {name} nach {art}: Hälfte/90 % daneben um (über 0.15): '+', '.join(z))
    if V:
        for w in W[:60]: print('     ',*w)

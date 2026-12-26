#!/usr/bin/env python3
# ichweg.py <läufe…> [-v] : Meine eigene Bahn: vorhergesagt gegen wirklich, in Richtung zum Gegner (+ = ich bin weiter vorn als gedacht) und quer dazu
import re,sys,glob,os,collections,math
sys.path.insert(0,'@ABLAGE@/tools')
S='@ABLAGE@'
V='-v' in sys.argv
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
spur=re.compile(r'\[Auto T-Tap\] t(\d+) Spur (.*)')
def zerlege(s):
    a,b=s.split(' er ',1); I={}
    m=re.match(r'ich (\S+) (\S+) (\S+) v (\S+) (\S+) (\S+) (\S*)',a); g=list(map(float,m.groups()[:6])); I[0]=tuple(g[:3])
    for k,x,y,z in re.findall(r'\|(\d+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',a): I[int(k)]=(float(x),float(y),float(z))
    e=re.match(r'(\S+) (\S+) (\S+)',b); return I,tuple(map(float,e.groups())),m.group(7)
for n in sys.argv[1:]:
    if n=='-v': continue
    R=collections.defaultdict(list); W=[]
    for f in dateien(n):
        cur=None; T={}; ev=[]
        def fertig():
            if cur is None: return
            for i,(art,t) in enumerate(ev):
                nx=ev[i+1][1] if i+1<len(ev) else 10**9
                for s in (1,2,3):
                    if t+s not in T: continue
                    I,E,F=T[t+s]
                    for k in (1,2,3,5,8):
                        u=t+s+k
                        if u>nx or u not in T or k not in I: continue
                        P=I[k]; Q=T[u][0][0]; dx,dz=E[0]-I[0][0],E[2]-I[0][2]; l=max(.01,math.hypot(dx,dz)); vx,vz=Q[0]-P[0],Q[2]-P[2]
                        R[(art,s,k)].append((( vx*dx+vz*dz)/l,(vx*dz-vz*dx)/l,Q[1]-P[1]))
                        if V and s==1 and k==3 and math.hypot(vx,vz)>0.3: W.append((cur,t,art,F,'gedacht',P,'wirklich',Q))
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
    for art in ('Bodenschlag','Crystal','Luftschlag'):
        for s in (1,2,3):
            z=[]
            for k in (1,2,3,5,8):
                x=R.get((art,s,k),[])
                if len(x)>5:
                    v=sorted(a for a,_,_ in x); q=sorted(abs(b) for _,b,_ in x); h=sorted(math.hypot(a,b) for a,b,_ in x); m=len(x)
                    z.append(f'+{k}: vor {v[m//10]:+.2f}/{v[m//2]:+.2f}/{v[int(.9*m)]:+.2f} quer {q[int(.9*m)]:.2f} weg {h[m//2]:.2f}/{h[int(.9*m)]:.2f}')
            if z: print(f'   {art} vor {s} Ticks: '+'; '.join(z))
    for w in W[:40]: print('     ',*w)

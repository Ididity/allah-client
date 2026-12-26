#!/usr/bin/env python3
# stoss.py <läufe…> [-v] : Mein eigener Schub nach einem Crystal. Vorhergesagt ist "Tempo davor + Schub". Passt das, oder ersetzt der Server mein Tempo davor?
import re,sys,glob,os,math
S='@ABLAGE@'; V='-v' in sys.argv
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
sp=re.compile(r'\[Auto T-Tap\] t(\d+) Spur ich (\S+) (\S+) (\S+) v (\S+) (\S+) (\S+) (\S*).*?\|1 (\S+) (\S+) (\S+)')
for n in sys.argv[1:]:
    if n=='-v': continue
    A=[]
    for f in dateien(n):
        T={};C=[];cur=None
        def fertig():
            for t in C:
                for s in (0,1,2,3):
                    if t+s not in T or t+s+1 not in T: continue
                    p,v,p1,fl=T[t+s]; q=T[t+s+1][0]
                    d=[p1[i]-p[i] for i in range(3)]; w=[q[i]-p[i] for i in range(3)]
                    push=[d[i]-v[i] for i in range(3)]
                    if math.hypot(push[0],push[2])<0.17: continue
                    g=[w[i]-push[i] for i in range(3)]   # was vom Tempo davor übrig ist
                    vv=v[0]**2+v[2]**2+(v[1]**2 if 'b' not in fl else 0)
                    if vv<0.0025: continue
                    a=(g[0]*v[0]+g[2]*v[2]+(g[1]*v[1] if 'b' not in fl else 0))/vv
                    A.append((a,cur,t,s,fl,[round(x,2) for x in v],[round(x,2) for x in push],[round(x,2) for x in w],round(math.dist(w,d),2),round(math.dist(w,push),2)))
                    break
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: fertig(); T={};C=[]; cur=l.split('START ')[1].split('|')[0]; continue
            m=sp.search(l)
            if m: g=m.groups(); T[int(g[0])]=(tuple(map(float,g[1:4])),tuple(map(float,g[4:7])),tuple(map(float,g[8:11])),g[7]); continue
            m=re.search(r'\[Auto T-Tap\] t(\d+) Crystal gesprengt',l)
            if m: C.append(int(m.group(1)))
        fertig()
    import collections
    print(n,len(A),'Schübe; so viel vom Tempo davor blieb übrig (1 = alles, 0 = nichts):')
    c=collections.Counter(('Boden' if 'b' in a[4] else 'Luft',min(12,max(-6,round(a[0]*4)))/4) for a in A)
    for art in ('Boden','Luft'): print('  ',art,' '.join(f'{k[1]:+.2f}:{v}' for k,v in sorted(c.items()) if k[0]==art))
    if V:
        for a in A[:30]: print('    ',a[1:4],a[4],'Rest %.2f'%a[0],'v',a[5],'Schub',a[6],'wirklich',a[7],'Fehler jetzt',a[8],'ohne Tempo davor',a[9])

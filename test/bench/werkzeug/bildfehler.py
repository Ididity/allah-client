#!/usr/bin/env python3
# bildfehler.py <läufe…> : Wie genau war vorhergesagt, wo er auf meinem Bildschirm steht (Zeile "Bild a | b | c")?
import re,sys,math,collections
S='@ABLAGE@'
for n in sys.argv[1:]:
    B={}; cur=None; kind={}; ev={}
    for l in open(f'{S}/bench/{n}.log',encoding='utf-8',errors='replace'):
        m=re.search(r'START (\d+)\|',l)
        if m: cur=int(m[1]); B[cur]={}; ev[cur]=set(); continue
        k=l.find('ERGEBNIS ')
        if k>=0:
            q=l[k+9:].strip().split('|'); kind[int(q[0])]=q[1]; cur=None; continue
        if cur is None: continue
        i=l.find('T-Tap] t')
        if i<0: continue
        s=l[i+8:]; t=s.split(' ',1)[0]
        if not t.isdigit(): continue
        t=int(t)
        if s[len(str(t)):].startswith(' Bild '):
            try: B[cur][t]=[tuple(map(float,p.split())) for p in s.split(' Bild ',1)[1].strip().split(' | ')]
            except ValueError: pass
    for art in ('Mensch','Bot'):
        f=collections.defaultdict(list)
        for i,b in B.items():
            if kind.get(i)!=art: continue
            for t,p in b.items():
                for m in range(1,len(p)):
                    if t+m in b and all(t+j in b for j in range(1,m+1)):
                        a=b[t+m][0]; f[m].append((math.hypot(p[m][0]-a[0],p[m][2]-a[2]),abs(p[m][1]-a[1])))
        for m in sorted(f):
            v=sorted(x[0] for x in f[m]); w=sorted(x[1] for x in f[m]); c=len(v)
            print(f'{n} {art} in {m} Ticks: {c} Werte, seitlich Mitte {v[c//2]:.3f} 80% {v[c*8//10]:.3f} 95% {v[c*95//100]:.3f}, Höhe Mitte {w[c//2]:.3f} 80% {w[c*8//10]:.3f} 95% {w[c*95//100]:.3f}')

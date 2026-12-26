#!/usr/bin/env python3
# bildfehler2.py <läufe…> : Fehler der Bild-Vorhersage je nachdem, wie lange mein letzter Treffer (Schlag oder Crystal) her ist
import re,sys,math,collections
S='@ABLAGE@'
for n in sys.argv[1:]:
    B={}; cur=None; kind={}; ev={}
    for l in open(f'{S}/bench/{n}.log',encoding='utf-8',errors='replace'):
        m=re.search(r'START (\d+)\|',l)
        if m: cur=int(m[1]); B[cur]={}; ev[cur]=[]; continue
        k=l.find('ERGEBNIS ')
        if k>=0:
            q=l[k+9:].strip().split('|'); kind[int(q[0])]=q[1]+(' Ping' if q[2]!='0+0' or q[3]!='0' else ''); cur=None; continue
        if cur is None: continue
        i=l.find('T-Tap] t')
        if i<0: continue
        s=l[i+8:]; t=s.split(' ',1)[0]
        if not t.isdigit(): continue
        t=int(t)
        r=s[len(str(t)):]
        if r.startswith(' Bild '):
            try: B[cur][t]=[tuple(map(float,p.split())) for p in s.split(' Bild ',1)[1].strip().split(' | ')]
            except ValueError: pass
        elif 'Crystal gesprengt' in r or 'Schlag in der Luft mit' in r: ev[cur].append(t)
    for art in ('Bot','Mensch'):
        for m in (1,2,3):
            f=collections.defaultdict(list)
            for i,b in B.items():
                if kind.get(i)!=art: continue
                for t,p in b.items():
                    if m<len(p) and all(t+j in b for j in range(1,m+1)):
                        since=min([t-x for x in ev[i] if x<=t] or [99])
                        a=b[t+m][0]; f[min(since,12) if since<99 else 99].append(math.dist(p[m],a))
            print(n,art,'in',m,'Ticks:',' '.join(f'{k}:{sorted(v)[len(v)//2]:.2f}/{sorted(v)[len(v)*9//10]:.2f}({len(v)})' for k,v in sorted(f.items())))

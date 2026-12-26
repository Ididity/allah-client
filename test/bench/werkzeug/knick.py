# knick.py <laeufe...> [-v] : faellt der Wert vom Plan ploetzlich stark, und wurde genau in diesem Loch gebaut?
import re,sys,glob
S='@ABLAGE@'
v='-v' in sys.argv; runs=[a for a in sys.argv[1:] if a!='-v']
for r in runs:
    fs=glob.glob(f'{S}/bench/{r}.log') or glob.glob(f'{S}/run/bench-{r}-*/out.log')
    n=0; loch=[0,0]; gebaut=[0,0]; rows=[]
    for f in fs:
        cur=None
        for z in open(f,errors='replace'):
            m=re.search(r'\] START (\d+)\|',z)
            if m: cur=dict(id=m[1],w=[],g=[],z=''); continue
            if cur is None: continue
            m=re.search(r'T-Tap\] t(\d+) Ziel (\d) .* Wert ([-\d.]+),',z)
            if m: cur['w'].append((int(m[1]),int(m[2]),float(m[3]))); continue
            m=re.search(r'T-Tap\] t(\d+) (Obsidian|Crystal) gesetzt',z)
            if m: cur['g'].append((int(m[1]),m[2])); continue
            m=re.search(r'ZEITEN (\d+)\|(.*)',z)
            if m: cur['z']=m[2].strip(); continue
            m=re.search(r'ERGEBNIS (\d+)\|(.*)',z)
            if m:
                g=m[0].split('|')
                if g[14]!='lief': cur=None; continue
                ok=bool(re.search(r'S(9|1[0-3])\b',cur['z'])) and int(g[20])<=2 and int(g[19])==3
                n+=1; w=cur['w']; t0=w[0][0] if w else 0; dips=[]
                for a,b in zip(w,w[1:]):
                    if b[0]==a[0]+1 and b[1]==a[1] and b[2]<a[2]-0.5 and b[0]<t0+20:
                        back=[c for c in w if b[0]<c[0]<=b[0]+3 and c[1]==b[1] and c[2]>b[2]+0.35]
                        dips.append((b[0]-t0,b[1],a[2],b[2],bool(back),[x for x in cur['g'] if b[0]<=x[0]<=b[0]+1]))
                if dips:
                    loch[0]+=1; loch[1]+=ok
                    if any(d[5] for d in dips): gebaut[0]+=1; gebaut[1]+=ok
                    if v and not ok: rows.append(f"   {cur['id']} {dips} | {cur['z']}")
                cur=None
    print(f'{r}: {n} Kämpfe, mit Knick {loch[0]} (davon wie gewünscht {loch[1]}), im Knick gebaut {gebaut[0]} (davon wie gewünscht {gebaut[1]})')
    print('\n'.join(x[:200] for x in rows[:30]))

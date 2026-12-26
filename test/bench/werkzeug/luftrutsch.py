# luftrutsch.py <laeufe...> [-v] : rutscht der Schlag in der Luft im Plan, kurz bevor er dran ist? (gleicher Schlag, aber ein Tick spaeter)
import re,sys,glob
S='@ABLAGE@'
v='-v' in sys.argv; runs=[a for a in sys.argv[1:] if a!='-v']
for r in runs:
    fs=glob.glob(f'{S}/bench/{r}.log') or glob.glob(f'{S}/run/bench-{r}-*/out.log')
    n=rut=ok_r=ok_n=0; rows=[]
    for f in fs:
        cur=None
        for z in open(f,errors='replace'):
            m=re.search(r'\] START (\d+)\|',z)
            if m: cur=dict(id=m[1],plan=[],z=''); continue
            if cur is None: continue
            m=re.search(r'T-Tap\] t(\d+) Ziel 2 .*Schutz (\d+)/([\d.]+) .* geprüft: Schlag@(\d+)',z)
            if m: cur['plan'].append((int(m[1]),int(m[2]),int(m[1])+int(m[4]))); continue
            m=re.search(r'ZEITEN (\d+)\|(.*)',z)
            if m: cur['z']=m[2].strip(); continue
            m=re.search(r'ERGEBNIS (\d+)\|(.*)',z)
            if m:
                g=m[0].split('|'); ok=bool(re.search(r'S(9|1[0-3])\b',cur['z'])) and int(g[20])<=2 and int(g[19])==3
                p=cur['plan']; s=[(a,b) for a,b in zip(p,p[1:]) if b[2]>a[2] and b[0]==a[0]+1]
                if p:
                    n+=1
                    if s: rut+=1; ok_r+=ok; rows.append(f"   {cur['id']} {'ok' if ok else 'NICHT'} {s} | {cur['z']}")
                    else: ok_n+=ok
                cur=None
    print(f'{r}: {n} mit Schlag im Plan, gerutscht {rut} (davon wie gewünscht {ok_r}), nicht gerutscht {n-rut} (davon wie gewünscht {ok_n})')
    if v: print('\n'.join(rows[:40]))

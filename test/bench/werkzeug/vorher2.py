# vorher2.py <laeufe...> : wie oft lag im Plan der zweite Obsidian vor dem Schlag in der Luft, und wie oft half das nichts?
import re,sys,glob
S='@ABLAGE@'
for r in sys.argv[1:]:
    fs=glob.glob(f'{S}/bench/{r}.log') or glob.glob(f'{S}/run/bench-{r}-*/out.log')
    n=vor=schlecht=okv=okn=0
    for f in fs:
        cur=None
        for z in open(f,errors='replace'):
            m=re.search(r'\] START (\d+)\|',z)
            if m: cur=dict(id=m[1],p=[],z=''); continue
            if cur is None: continue
            m=re.search(r'T-Tap\] t(\d+) Ziel 2 .* Wert ([-\d.]+), .* geprüft: Schlag@(\d+) <[^>]*> \[[^\]]*? o(-?\d+) c(-?\d+) @(\d+)',z)
            if m: cur['p'].append((int(m[1]),float(m[2]),int(m[3]),int(m[4]))); continue
            m=re.search(r'ZEITEN (\d+)\|(.*)',z)
            if m: cur['z']=m[2].strip(); continue
            m=re.search(r'ERGEBNIS (\d+)\|(.*)',z)
            if m:
                g=m[0].split('|'); ok=bool(re.search(r'S(9|1[0-3])\b',cur['z'])) and int(g[20])<=2 and int(g[19])==3
                if cur['p']:
                    n+=1
                    e=any(a[3]>=0 and a[3]<a[2] for a in cur['p'])
                    if e: vor+=1; okv+=ok
                    else: okn+=ok
                cur=None
    print(f'{r}: {n} Kämpfe; Obsidian im Plan vor dem Schlag in {vor}, davon wie gewünscht {okv}; sonst {n-vor}, davon wie gewünscht {okn}')

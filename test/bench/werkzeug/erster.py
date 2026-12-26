# erster.py <laeufe...> [-v] : wie gut war der Plan, als der erste Block oder Crystal nach dem Schlag gesetzt wurde, und lief es dann wie gewünscht?
import re,sys,glob,collections
S='@ABLAGE@'
v='-v' in sys.argv; runs=[a for a in sys.argv[1:] if a!='-v']
for r in runs:
    fs=glob.glob(f'{S}/bench/{r}.log') or glob.glob(f'{S}/run/bench-{r}-*/out.log')
    tab=collections.defaultdict(lambda:[0,0]); rows=[]
    for f in fs:
        cur=None
        for z in open(f,errors='replace'):
            m=re.search(r'\] START (\d+)\|',z)
            if m: cur=dict(id=m[1],hit=None,first=None,val=None,n=0,lp=None); continue
            if cur is None: continue
            m=re.search(r'\] SCHLAG (\d+)\|t(\d+)\|ok',z)
            if m and cur['hit'] is None: cur['hit']=cur['lp']; continue
            m=re.search(r'T-Tap\] t(\d+) Ziel (\d).* Wert ([-\d.]+), (\d+) geprüft: ?(.*)',z)
            if m:
                cur['lp']=int(m[1]); cur['val']=float(m[3]); cur['plan']=m[5]; cur['cnt']=int(m[4]); continue
            m=re.search(r'T-Tap\] t(\d+) (Obsidian|Crystal) gesetzt',z)
            if m and cur['first'] is None and cur['hit'] is not None:
                cur['first']=(int(m[1])-cur['hit'],m[2],cur['val'],cur['plan'].count('['),'Schlag' in cur['plan'],cur['cnt']); continue
            m=re.search(r'\] ZEITEN (\d+)\|(.*)',z)
            if m: cur['zeit']=m[2].strip(); continue
            m=re.search(r'\] ERGEBNIS (\d+)\|(.*)',z)
            if m:
                g=m[0].split('|'); 
                try: obs=int(g[20]); cry=int(g[19])
                except: obs=cry=-1
                q=cur.get('zeit','')
                air=bool(re.search(r'S(9|1[0-3])\b',q))
                ok=air and obs<=2 and cry==3
                if cur['first']:
                    t,w,val,n,h,cnt=cur['first']
                    k='ganz' if n>=3 and h else '2 Pops+Schlag' if n==2 and h else 'ohne Schlag 3' if n>=3 else 'schwach'
                    tab[k][0]+=1; tab[k][1]+=ok
                    if v and not ok: rows.append(f'   {cur["id"]} nach {t} Ticks {w}, Wert {val}, {n} Crystals im Plan, Schlag {h}, {cnt} geprüft | {q}')
                else:
                    tab['nie gesetzt'][0]+=1; tab['nie gesetzt'][1]+=ok
                cur=None
    print(r,', '.join(f'{k}: {b} von {a} wie gewünscht' for k,(a,b) in sorted(tab.items())))
    for z in rows: print(z)

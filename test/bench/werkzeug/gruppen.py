# gruppen.py <laeufe...> : Quote "genau wie gewünscht" und Schlag in der Luft nach Gelände, Schwierigkeit, Bewegung, Abstand
import re,sys,glob,collections
S='@ABLAGE@'
rows=[]
for r in sys.argv[1:]:
    fs=glob.glob(f'{S}/bench/{r}.log') or glob.glob(f'{S}/run/bench-{r}-*/out.log')
    z={}
    for f in fs:
        for l in open(f,errors='replace'):
            m=re.search(r'ZEITEN (\d+)\|(.*)',l)
            if m: z[m[1]]=m[2].strip()
            m=re.search(r'ERGEBNIS (\d+)\|(.*)',l)
            if m:
                g=m[0].split('|')
                if g[14]!='lief': continue
                t=z.get(m[1],'')
                luft=bool(re.search(r'S(9|1[0-3])\b',t)); ok=luft and int(g[20])<=2 and int(g[19])==3
                rows.append(dict(id=m[1],sch=g[7],bew=g[11],land=g[12],abst=float(g[8]),pops=int(g[17]),obs=int(g[20]),cry=int(g[19]),luft=luft,ok=ok,t=t))
def grp(name,key):
    d=collections.defaultdict(list)
    for x in rows: d[key(x)].append(x)
    print(name)
    for k,v in sorted(d.items(),key=lambda a:-len(a[1])):
        n=len(v); print(f'   {str(k):24s} {n:4d}  wie gewünscht {100*sum(x["ok"] for x in v)/n:3.0f} %  Schlag {100*sum(x["luft"] for x in v)/n:3.0f} %  3 Pops {100*sum(x["pops"]>=3 for x in v)/n:3.0f} %  Obsidian {sum(x["obs"] for x in v)/n:.1f}')
grp('Schwierigkeit',lambda x:x['sch']); grp('Bewegung',lambda x:x['bew']); grp('Gelände',lambda x:x['land']); grp('Abstand',lambda x:'%.1f'%(int(x['abst']*2)/2))

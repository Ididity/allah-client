import re,sys,math
S='@ABLAGE@'
lauf,nr=sys.argv[1:3]
bild={};foe={};on=False;ev={}
for l in open(f'{S}/bench/{lauf}.log',encoding='utf-8',errors='replace'):
    if f'BENCH] START {nr}|' in l: on=True; print(l.split('START ')[1][:200].strip())
    if not on: continue
    if f'ERGEBNIS {nr}|' in l: break
    m=re.search(r't(\d+) Spur ich .*? er (\S+) (\S+) (\S+) \|0 (\S+) (\S+) (\S+) ',l)
    if m:
        g=[float(x) for x in m.groups()]; t=int(g[0]); bild[t]=g[1:4]; foe[t]=g[4:7]
    m=re.search(r'\] t(\d+) (Schlag in|Schlag mit|Crystal gesprengt|Totem \d)',l)
    if m: ev.setdefault(int(m.group(1)),[]).append(m.group(2)[:16])
for t in sorted(foe):
    d=[(round(math.dist(bild[t+j],foe[t]),2) if t+j in bild else 9.9) for j in range(6)]
    j=min(range(6),key=lambda j:d[j])
    print(t,'best',j,d,'bewegt',round(math.dist(bild[t],bild[t-1]),2) if t-1 in bild else '-',ev.get(t,''))

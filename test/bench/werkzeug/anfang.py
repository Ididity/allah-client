# anfang.py <laeufe...> : geplanter Wert kurz nach dem ersten Schlag gegen das, was am Ende herauskam. Dazu Runden mit zweitem Anlauf
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
rows=[]
for n in sys.argv[1:]:
    cur=None
    for l in open(f'@ABLAGE@/bench/{n}.log',errors='replace'):
        if 'BENCH] START' in l:
            f=l.split('START ')[1].rstrip().split('|'); cur=dict(id=f[0],art=f[1],bew=f[11] if len(f)>11 else '',land=f[12] if len(f)>12 else '',v=[],t0=None,neu=None,blast=None,neuv=[]); continue
        if cur is None: continue
        if 'BENCH] ERGEBNIS' in l:
            f=l.split('ERGEBNIS ')[1].split('|')
            cur['pops']=None
            for i,x in enumerate(f):
                if x in('lief','kein Start'): cur['pops']=int(f[i+3]); break
            rows.append(cur); cur=None; continue
        m=re.search(r'T-Tap\] t(\d+) (.*)',l)
        if not m: continue
        t=int(m.group(1)); x=m.group(2)
        if x.startswith('Start '): cur['t0']=t
        elif 'schlage noch einmal' in x or 'schlage neu' in x: cur['neu']=cur['neu'] or t
        elif x.startswith('Crystal gesprengt') and cur['blast'] is None: cur['blast']=t
        elif x.startswith('Ziel') and cur['t0'] is not None and cur['blast'] is None:
            w=re.search(r'Wert (-?[\d.]+)',x)
            if w: (cur['neuv'] if cur['neu'] else cur['v']).append((t-cur['t0'],float(w.group(1))))
rows=[r for r in rows if r['t0'] is not None and r['pops'] is not None]
def show(name,sel):
    if not sel: return
    n=len(sel); print(f"{name:34} n={n:4d} Schnitt {sum(min(3,r['pops']) for r in sel)/n:.2f}  3: {sum(r['pops']>=3 for r in sel)*100/n:.0f}%  0: {sum(r['pops']==0 for r in sel)*100/n:.0f}%")
B=[(0,0.01),(0.01,0.7),(0.7,1.0),(1.0,1.5),(1.5,2.0),(2.0,2.4),(2.4,2.7),(2.7,3.1)]
for k in (1,3):
    print('--- höchster Wert bis Tick',k)
    for a,b in B:
        sel=[]
        for r in rows:
            q=[v for t,v in r['v'] if t<=k]
            if q and a<=max(q)<b and not r['neu']: sel.append(r)
        show(f'  Wert {a}-{b}, kein neuer Anlauf',sel)
        sel=[r for r in rows if (q:=[v for t,v in r['v'] if t<=k]) and a<=max(q)<b and r['neu']]
        show(f'  Wert {a}-{b}, mit neuem Anlauf',sel)
print('--- neuer Anlauf insgesamt'); show('  alle',[r for r in rows if r['neu']])
for b in sorted({r['bew'] for r in rows}): show('  '+b,[r for r in rows if r['neu'] and r['bew']==b])
low=[r for r in rows if not r['neu'] and (q:=[v for t,v in r['v'] if t<=3]) and max(q)<1.5]
print('--- niedriger Wert ohne neuen Anlauf nach Bewegung')
for b in sorted({r['bew'] for r in low}): show('  '+b,[r for r in low if r['bew']==b])

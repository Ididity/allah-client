"""sprung.py <lauf...>: nach jeder Perle zu ihm hin: wann kam der Schlag, und wie viele Totems danach"""
import sys,glob,re,os,collections
B='@ABLAGE@/'
sys.path.insert(0,B+'tools')
from benchsum import load
for lauf in sys.argv[1:]:
    fs=[B+'bench/'+lauf+'.log'] if os.path.exists(B+'bench/'+lauf+'.log') else glob.glob(B+'run/bench-'+lauf+'-*/out.log')
    r={}
    for f in fs: r.update(load(f))
    rows=[]; wait=collections.Counter(); pops=collections.Counter()
    for i,q in sorted(r.items()):
        cur=None
        def end(c):
            if c is None: return
            rows.append((i,c['wurf'],c['da'],c['schlag'],c['pops'],q['pops']))
            wait['nie' if c['schlag'] is None or c['da'] is None else min(20,c['schlag']-c['da'])]+=1
            pops[c['pops'] if c['schlag'] is not None else '-']+=1
        for x in q['log']:
            m=re.search(r'\bt(\d+) (.*)',x)
            if not m: continue
            t,s=int(m.group(1)),m.group(2)
            if s.startswith('Mit der Perle zu ihm'):
                end(cur); cur=dict(wurf=t,da=None,schlag=None,pops=0)
            elif cur and s.startswith('Perle gelandet') and cur['da'] is None: cur['da']=t
            elif cur and s.startswith('Schlag mit') and cur['schlag'] is None: cur['schlag']=t
            elif cur and re.match(r'Totem \d geplatzt',s) and cur['schlag']: cur['pops']+=1
        end(cur)
    print(lauf,len(rows),'Sprünge. Ticks von der Landung bis zum Schlag:',sorted(wait.items(),key=lambda a:(isinstance(a[0],str),a[0])))
    print('  Totems danach:',sorted(pops.items(),key=str))
    print('  ohne Schlag:',[(a,b) for a,b,c,d,e,f in rows if d is None])
    print('  Schlag, aber nichts geplatzt:',[(a,b) for a,b,c,d,e,f in rows if d is not None and e==0])

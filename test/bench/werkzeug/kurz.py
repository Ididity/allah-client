# kurz.py <lauf> <nr> [...]: ein Kampf auf einen Blick: Abstand, Hoehe, was wann passiert
import re,sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
import os
D='@ABLAGE@/bench/'
f=sys.argv[1]; q=load(f if os.path.exists(f) else D+f+'.log')
for i in map(int,sys.argv[2:]):
    r=q[i]; print('===',i,{k:r[k] for k in ('art','ping','meins','ruest','leben','schwer','bewegung','land','abstand','pops')})
    last=None; t0=None
    for y in r['log']:
        m=re.match(r't(\d+) (.*)',y)
        if not m: continue
        t=int(m[1]); x=m[2]; t0=t if t0 is None else t0
        g=re.search(r'ich (\S+) (\S+) (\S+).*?er (\S+) (\S+) (\S+)',x)
        if x.startswith('Ziel'):
            w=re.search(r'Wert ([\d.]+)',x); z=re.search(r'Ziel (\d)',x); p=re.search(r'Schutz (\d+)',x); l=re.search(r'Leben ([\d.]+)',x); n=re.search(r'geprüft: (.*)',x)
            last=(t-t0,z[1],l[1],p[1],w[1] if w else '-',(n[1] if n else '')[:150])
        elif g:
            a=list(map(float,g.groups())); d=((a[0]-a[3])**2+(a[2]-a[5])**2)**.5
            print('%3d Z%s L%s S%s W%s | Abstand %.1f, er %+.1f hoch, ich %.1f | %s'%(*last[:5],d,a[4]-a[1],a[1],last[5]) if last else (t-t0,d))
        elif re.match(r'(Crystal ge|Obsidian ge|Totem|Schlag in|Fertig|Abbruch|Er ist|Neuer|Schlag geht)',x): print('       ->',x[:150])

# warum.py <lauf> [ids] : kurzer Ablauf der Runden: Warten, Seitenwahl, Schläge, Abbruch
import sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
r=load('@ABLAGE@/bench/'+sys.argv[1]+'.log')
ids=[int(x) for x in sys.argv[2].split(',')] if len(sys.argv)>2 else sorted(r)
W=('Warte','laufe herum','Schlag','laufe noch','Abbruch','gesprengt','geplatzt','nichts mehr','klappt nicht','kam nicht')
for i in ids:
    q=r[i];print('==',i,q['art'],q['ping'],q['bewegung'],q['land'],q['schwer'],'Pops',q['pops'],'|',q['treffer'],'| Ticks',q['ticks'],'Schlag',q['schlagtick'])
    k=0;last=''
    for x in q['log']:
        if any(w in x for w in W) and 'Ziel' not in x and 'Alter Plan' not in x:
            y=x.split(' ',1)[1][:12]
            if y==last: k+=0; continue
            last=y; print('   ',x[:200]); k+=1
            if k>16:break

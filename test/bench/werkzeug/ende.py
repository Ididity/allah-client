# ende.py <lauf> : Runden mit 1-2 Pops: wie stand es am Ende?
import re,sys,math
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
r=load('@ABLAGE@/bench/'+sys.argv[1]+'.log')
lo=int(sys.argv[2]) if len(sys.argv)>2 else 1
for i,q in sorted(r.items()):
    if q['pops']>=3 or q['pops']<lo or q['start']!='lief': continue
    pos=None;goal=None;nichts='';ab='';val=''
    seit=0;boden=None
    for x in q['log']:
        m=re.match(r't(\d+) (.*)',x)
        y=m[2] if m else x.strip()
        if 'Ziel ' in y[:6]: goal=y[5]; val=re.search(r'Wert ([\d.]+)',y)[1]
        mm=re.match(r'Spur ich (\S+) (\S+) (\S+) v \S+ \S+ \S+ ?(\S*) w.*? er (\S+) (\S+) (\S+) \|0 (\S+) (\S+) (\S+)',y)
        if mm: pos=[float(mm[k]) for k in (1,2,3,8,9,10)]
        if 'Nichts:' in x: nichts=x.split('Nichts:')[1].strip()
        if 'Abbruch' in x: ab=x.split('Abbruch bei ')[1]
    d='?' if not pos else '%.1f (h %+.1f)'%(math.hypot(pos[0]-pos[3],pos[2]-pos[5]),pos[4]-pos[1])
    print(i,q['art'],q['ping'],q['bewegung'],'|',q['land'],'|',q['schwer'],'Pops',q['pops'],'Ziel',goal,'Wert',val,'Ticks',q['ticks'],'Abstand',d,'|',ab[:60],'|',nichts[:150])

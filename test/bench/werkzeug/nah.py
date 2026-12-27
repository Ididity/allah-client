# nah.py <ordner>… : wie weit stand ich beim Schlag vom Gegner weg, und fand der Rechner danach einen Plan?
import re,sys,math
eimer={}
for d in sys.argv[1:]:
    platz=None; offen=None; kampf='?'
    for l in open(f'{d}/aus/ich.log',errors='replace'):
        m=re.search(r'Vor dem Schlag: .*?ich ([\d.-]+) ([\d.-]+) ([\d.-]+), er ([\d.-]+) ([\d.-]+) ([\d.-]+)',l)
        if m: a=list(map(float,m.groups())); platz=math.hypot(a[0]-a[3],a[2]-a[5])
        if 'Start nach deinem Schlag' in l or 'Schlag mit' in l:
            if offen: eimer.setdefault(offen[0],[]).append(offen[1])
            offen=None
            if 'Schlag mit' in l and 'Sprint' in l and platz: offen=[min(3,int(platz*2)/2),0.0]
        m=re.search(r't\d+ Ziel (\d) .*?Schutz (\d+)/.*?Wert ([\d.]+)',l)
        if m and offen and int(m[2])>=8: offen[1]=max(offen[1],float(m[3])/int(m[1]))
    if offen: eimer.setdefault(offen[0],[]).append(offen[1])
for k in sorted(eimer): w=eimer[k]; print(f'Abstand {k:.1f}+: {len(w):3d} Sprint-Schläge, bester Plan je Ziel {sum(w)/len(w):.2f}, gar keiner {sum(x==0 for x in w)}')

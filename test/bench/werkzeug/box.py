# box.py <laeufe...> : Fullbox: wie oft zu, wie schnell, und lag die Kamera beim Klicken wirklich auf der Stelle?
import sys,re,collections
D='@ABLAGE@/bench/'
def load(f):
    q={}
    for y in open(D+f+'.log',errors='replace'):
        m=re.search(r'BENCH\] BOX (.*)',y)
        if m:
            x=m[1].strip().split('|'); q[int(x[0])]=x
    return q
for f in sys.argv[1:]:
    q=load(f); v=list(q.values())
    if not v: print(f,'nichts'); continue
    zu=[x for x in v if x[5]=='zu']; t=sorted(int(x[6]) for x in zu)
    k=sum(int(x[7]) for x in v); e=sum(int(x[8]) for x in v); w=sorted(float(x[9]) for x in v)
    print(f,'Runden',len(v),'zu',len(zu),'(%.0f%%)'%(100*len(zu)/len(v)),'Ticks bis zu: Mitte',t[len(t)//2] if t else '-','90%',t[int(len(t)*.9)] if t else '-','| Klicks',k,'genau auf der Stelle',e,'(%.0f%%)'%(100*e/max(1,k)),'| groesste Abweichung Mitte %.1f 90%% %.1f max %.1f Grad'%(w[len(w)//2],w[int(len(w)*.9)],w[-1]))
    for b in ('steht','läuft','hüpft'):
        z=[x for x in v if x[4]==b]; print('   ',b,sum(x[5]=='zu' for x in z),'/',len(z),'Ticks',sorted(int(x[6]) for x in z if x[5]=='zu'))
    print('    offen:',[int(x[0]) for x in v if x[5]!='zu'])

    g=collections.defaultdict(list)
    for x in v: g[x[2]].append(x)
    if len(g)>1 and len(g)<20:
        for b,z in sorted(g.items(),key=lambda q:-len(q[1])): print('    %-22s zu %d / %d'%(b,sum(x[5]=='zu' for x in z),len(z)))

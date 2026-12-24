# plansum.py <log> : wie genau stimmen die Vorhersagen des Planers? Vergleicht Plan-Zeilen mit dem, was beim Sprengen wirklich war
import re,sys,collections,statistics as st
F=r'(-?[\d.]+)'
S=re.compile(r'\[(-?\d+ -?\d+ -?\d+) o(-?\d+) c(-?\d+) @(\d+) '+F+'/'+F+r' (\d+)%\] <'+' '.join([F]*3)+r'\|'+' '.join([F]*3)+'>')
B=re.compile(r'Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+), Gegner '+' '.join([F]*3)+', ich '+' '.join([F]*3)+': '+F)
kind='?';plans=[];err=collections.defaultdict(list);ms=[]
def flush():
    global plans
    plans=[]
for l in open(sys.argv[1],errors='replace'):
    m=re.search(r'START (\d+)\|(\w+)',l)
    if m: kind=m[2];flush();continue
    m=re.search(r'\] t(\d+) (.*)',l)
    if not m: continue
    t=int(m[1]);x=m[2]
    if x.startswith('Ziel'):
        q=re.search(r' ([\d.]+) ms',x)
        if q: ms.append(float(q[1]))
        shots=S.findall(x)
        plans.append((t,shots))
    b=B.search(x)
    if b:
        spot=f'{b[1]} {b[2]} {b[3]}'
        e=[float(b[i]) for i in (4,5,6)];me=[float(b[i]) for i in (7,8,9)]
        for pt,sh in plans:
            for n,s in enumerate(sh):
                if s[0]==spot and pt+int(s[3])==t:
                    k=int(s[3]);p=[float(v) for v in s[7:13]]
                    d=lambda a,b:(((a[0]-b[0])**2+(a[2]-b[2])**2)**.5,abs(a[1]-b[1]))
                    he=d(p[:3],e);mi=d(p[3:],me)
                    err[(kind,'%d'%n,min(20,(k+1)//2*2))].append((he[0],he[1],mi[0],mi[1]))
print('Rechenzeit ms: Median %.1f, 90%% %.1f, max %.1f (%d)'%(st.median(ms),sorted(ms)[int(len(ms)*.9)],max(ms),len(ms)) if ms else 'keine Zeiten')
print('Art    Schuss Ticks  n   er seitlich  er Höhe     ich seitlich  ich Höhe  (Median/90%)')
for k in sorted(err,key=lambda k:(k[0],k[1],k[2])):
    v=err[k]
    if len(v)<4: continue
    q=lambda i:(sorted(a[i] for a in v)[len(v)//2],sorted(a[i] for a in v)[int(len(v)*.9)])
    print('%-7s %s  %3d %4d   '%(k[0],k[1],k[2],len(v))+'   '.join('%5.2f/%5.2f'%q(i) for i in range(4)))

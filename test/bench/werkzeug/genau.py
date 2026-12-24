# genau.py <läufe…> : vorhergesagter Schaden beim Sprengen gegen den echten auf dem Server, je Art und Crystal
import re,sys,collections
D='@ABLAGE@/bench/'
st=collections.defaultdict(list); aus=[]
for f in sys.argv[1:]:
    cur=[]
    for l in open(D+f+'.log',errors='replace'):
        if 'ERGEBNIS' in l:
            q=l.split('ERGEBNIS ')[1].rstrip().split('|')
            p=[float(re.search(r'roh ([\d.]+)',x)[1]) for x in cur if 'Crystal gesprengt' in x]
            e=[float(a) for a in re.findall(r' C([\d.]+):',l)]
            fak=1.5 if q[7]=='schwer' and q[1]!='Husk' else 1.0
            if len(p)==len(e):
                for i,(a,b) in enumerate(zip(p,e)):
                    d=abs(a/fak-b)/max(b,1); st[(q[1],q[2],i+1 if i<2 else 3)].append(d)
                    if d>0.03: aus.append((f,q[0],q[1],q[2],q[11],q[12],i+1,a/fak,b))
            else: st[('?',q[1],0)].append(0)
            cur=[]
        elif 'Auto T-Tap' in l: cur.append(l)
for k in sorted(st,key=str):
    s=sorted(st[k]); n=len(s)
    print('%-7s %-5s Crystal %s n=%4d  Mitte %4.1f%%  90%% %4.1f%%  mehr als 5%% daneben: %3.0f%%'%(*k,n,100*s[n//2],100*s[int(n*.9)],100*sum(a>0.05 for a in s)/n))
if len(aus)<40:
    for a in aus: print(*a[:7],'%.1f statt %.1f'%a[7:])

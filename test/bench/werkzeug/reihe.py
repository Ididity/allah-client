# reihe.py <lauf> : Hat der Client die Reihenfolge der Pakete schon vor dem ersten Crystal erkannt? Braucht -Dmethodclient.spur=true
import re,sys,collections
D='@ABLAGE@/bench/'
cur=[]; st=collections.Counter()
for l in open(D+sys.argv[1]+'.log',errors='replace'):
    if 'ERGEBNIS' in l:
        q=l.split('ERGEBNIS ')[1].split('|'); late=q[2].endswith('s'); zv=None
        for x in cur:
            if 'Crystal gesprengt' in x: break
            m=re.search(r'zuerst (\w+)',x)
            if m: zv=m[1]
        ends=[re.search(r'zuerst (\w+)',x)[1] for x in cur if 'zuerst' in x]
        soll='false' if late else 'true'
        st[(q[11],'soll '+soll,'vorher '+str(zv),'am Ende '+str(ends[-1] if ends else None))]+=1
        if '-v' in sys.argv: print(q[0],q[2],q[11],q[12],zv,ends[-1:] ,soll,q[17])
        cur=[]
    elif 'Auto T-Tap' in l or 'SPUR' in l: cur.append(l)
for k,v in sorted(st.items()): print(v,*k,sep='  ')

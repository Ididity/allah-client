# sprung.py <laeufe...> : springt das angezeigte Leben kurz weit weg und gleich wieder zurück?
import re,sys,glob
S='@ABLAGE@'
for r in sys.argv[1:]:
    fs=glob.glob(f'{S}/bench/{r}.log') or glob.glob(f'{S}/run/bench-{r}-*/out.log')
    n=0; hits=[]
    for f in fs:
        cur=None; w=[]
        for z in open(f,errors='replace'):
            m=re.search(r'\] START (\d+)\|',z)
            if m: cur=m[1]; w=[]; n+=1; continue
            m=re.search(r'T-Tap\] t(\d+) Ziel (\d) Leben ([\d.]+)',z)
            if m and cur: w.append((int(m[1]),int(m[2]),float(m[3])))
            if cur and re.search(r'ERGEBNIS (\d+)\|',z):
                for i in range(1,len(w)-1):
                    a,b=w[i-1],w[i]
                    if b[1]==a[1] and abs(b[2]-a[2])>5:
                        for c in w[i+1:i+5]:
                            if c[1]==a[1] and abs(c[2]-a[2])<2.5: hits.append((cur,b[0],a[2],b[2],c[2],c[0]-b[0])); break
                cur=None
    print(r,n,'Kämpfe, Sprünge',len(hits),hits[:12])

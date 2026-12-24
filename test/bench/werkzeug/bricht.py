# bricht.py <lauf> : Runden mit Plan für alle drei, die trotzdem nicht voll wurden: wann und warum brach der Plan weg?
import re,sys,collections,glob,os
S='@ABLAGE@/'
n=sys.argv[1]; F=[S+'bench/'+n+'.log'] if os.path.exists(S+'bench/'+n+'.log') else glob.glob(S+'run/bench-'+n+'-[0-9]/out.log')
c=collections.Counter(); rows=[]
for f in F:
    cur=[]
    for l in open(f,errors='replace'):
        if 'ERGEBNIS' in l:
            q=l.split('ERGEBNIS ')[1].split('|'); p=int(q[17]); t0=None; prev=None; drop=None; pops=0; last=''
            for i,x in enumerate(cur):
                m=re.search(r'\] t(\d+) ',x)
                if not m: continue
                t=int(m[1])
                if 'Start nach deinem' in x or 'Schlag mit' in x: t0=t; prev=None
                if 'geplatzt' in x: pops+=1
                if 'gesprengt' in x or 'Obsidian gesetzt' in x or 'Crystal gesetzt' in x or 'Schlag in der Luft' in x: last=re.sub(r'.*\] t\d+ ','',x.strip())[:44]
                z=re.search(r'Ziel (\d) .*?Wert ([\d.]+)',x)
                if z:
                    v=3-int(z[1])+float(z[2])
                    if prev is not None and prev>=2.5 and v<prev-0.6 and drop is None:
                        why=''
                        for y in cur[i:i+6]:
                            k=re.search(r'Alter Plan:(.*)',y)
                            if k: why=k[1].strip(); break
                        drop=(t-(t0 or t),prev,v,pops,why,last)
                    elif drop is not None and v>=drop[1]-0.2: drop=None
                    prev=v
            if p<3 and drop: 
                rows.append((q[0],q[1],q[11],q[12],p)+drop); c[re.sub(r'.*?: ','',re.sub(r'Stufe \d.*?: ','',drop[4]))[:40]]+=1
            cur=[]
        elif 'Auto T-Tap' in l: cur.append(l)
print(len(rows)); print(c.most_common(12))
for r in rows: print(r[0],r[1],r[2],'|',r[3],'| Pops',r[4],'| nach %d Ticks %.2f -> %.2f, schon %d'%r[5:9],'|',r[9][:70],'| zuletzt',r[10])

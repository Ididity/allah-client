# rang.py <lauf> : An wievielter Stelle fand die gründliche Suche den besseren Plan (nur die erste Messung je Runde und die ersten Ticks)?
import re,sys,collections,glob,os
S='@ABLAGE@/'
n=sys.argv[1]; F=[S+'bench/'+n+'.log'] if os.path.exists(S+'bench/'+n+'.log') else glob.glob(S+'run/bench-'+n+'-[0-9]/out.log')
r=[collections.Counter() for _ in range(3)]; gain=[]; rows=0; better=0; cur=[]; per=[]
for f in F:
    cur=[]
    for l in open(f,errors='replace'):
        if 'ERGEBNIS' in l:
            q=l.split('ERGEBNIS ')[1].split('|'); per.append((q[0],q[11],int(q[17]),cur)); cur=[]
        m=re.search(r'Tief ([\d.]+) statt ([\d.]+):(.*)',l)
        if not m: continue
        rows+=1; w,v=float(m[1]),float(m[2]); 
        ranks=[int(x) for x in re.findall(r'#(\d+)',m[3])]
        cur.append((w,v,ranks,m[3]))
        if w>v+0.3:
            better+=1; gain.append(w-v)
            for i,x in enumerate(ranks[:3]): r[i][min(x,31)]+=1
print(n,rows,'Messungen, deutlich besser in',better,'im Schnitt um %.2f'%(sum(gain)/max(1,len(gain))))
for i in range(3):
    t=sum(r[i].values()); c=0; out=[]
    for k in sorted(r[i]): 
        c+=r[i][k]
        if k in (0,1,2,3,4,5,6,8,10,12,14,16,20,24,30,31): out.append('%d:%.0f%%'%(k,c*100/max(1,t)))
    print('Stufe',i+1,'gefunden bis Rang',' '.join(out))
b=[p for p in per if any(x[0]>x[1]+0.5 for x in p[3])]
print('Runden mit besserem Plan',len(b),'von',len(per),'davon nicht voll',sum(p[2]<3 for p in b))
# Wann nach dem Schlag gab es den besseren Plan, und ging überhaupt je ein voller?
import collections
wann=collections.Counter(); voll=collections.Counter(); nie=[]
for f in F:
    t0=None; best=0; bestn=0; popped=False
    for l in open(f,errors='replace'):
        m=re.search(r'\] t(\d+) ',l)
        if m:
            t=int(m[1])
            if 'Start nach deinem' in l or 'Schlag mit' in l: t0=t
            g=re.search(r'Tief ([\d.]+) statt ([\d.]+):',l)
            if g and t0 is not None and float(g[1])>float(g[2])+0.5: wann[t-t0]+=1
            z=re.search(r'Ziel 3 .*?Wert ([\d.]+)',l)
            if z: bestn=max(bestn,float(z[1])); best=max(best,float(z[1]))
            if g and bestn>=0 and 'Ziel' not in l and not popped: best=max(best,float(g[1]))
            if 'geplatzt' in l: popped=True
        if 'ERGEBNIS' in l:
            q=l.split('ERGEBNIS ')[1].split('|'); p=int(q[17])
            voll[(p>=3, 'Plan für alle drei' if best>=2.5 else 'zwei' if best>=1.5 else 'einer' if best>=0.5 else 'keiner')]+=1
            t0=None; best=0; bestn=0; popped=False
print('besser nach so vielen Ticks:',sorted(wann.items()))
for k in sorted(voll): print('voll' if k[0] else 'nicht voll', '| bester gefundener Plan vor dem ersten Pop:',k[1],voll[k])

# hebt.py <läufe…> : Wie oft hebt mein eigener Sprint-Schlag "am Boden" den Gegner wirklich hoch?
import re,collections,sys
D='@ABLAGE@/bench/'
st=collections.defaultdict(lambda:[0,0]); bad=[]
for f in sys.argv[1:]:
    cur=[]
    for l in open(D+f+'.log',errors='replace'):
        if 'ERGEBNIS' in l:
            q=l.split('ERGEBNIS ')[1].split('|')
            for i,x in enumerate(cur):
                if 'Schlag mit' in x and 'am Boden, Sprint' in x:
                    t=int(re.search(r'\] t(\d+)',x)[1]); ys={}
                    for y in cur[i:i+60]:
                        m=re.search(r'\] t(\d+) Spur ich .*? er ([-\d.]+) ([-\d.]+) ([-\d.]+) \|',y)
                        if m: ys[int(m[1])-t]=float(m[3])
                    p=sum(int(z) for z in re.findall(r'\d+',q[2]))
                    if 0 in ys and max(ys)>=4+p:
                        up=max(ys.get(k,-99) for k in range(1,5+p))-ys[0]
                        k=(q[1],q[11]); st[k][0]+=1; st[k][1]+=up>0.3
                        if up<=0.3: bad.append((f,q[0],q[12],q[1],q[2],q[11],round(up,2)))
            cur=[]
        elif 'Auto T-Tap' in l: cur.append(l)
for k in sorted(st): print(k,st[k][0],'gehoben %.0f %%'%(st[k][1]*100/st[k][0]))
print(len(bad),bad[:24])

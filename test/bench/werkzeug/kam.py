#!/usr/bin/env python3
# kam.py <läufe…> : Wie bewegen sich Kamera und Tasten beim Triple? Ein Tick hat n Bilder.
import sys,math,re,statistics as st
S='@ABLAGE@/bench/'
def q(l,p): l=sorted(l); return l[min(len(l)-1,int(len(l)*p))] if l else 0
for n in sys.argv[1:]:
    f={}
    for l in open(S+n+'.log',errors='replace'):
        i=l.find('[BENCH] KAM ')
        if i<0: continue
        a=l[i+12:].rstrip('\n').split('|')
        if len(a)<4 or a[1]!='1': continue
        f.setdefault(a[0],[]).append(([tuple(map(float,x.split(','))) for x in a[2].split(';')],a[3]))
    puls=[];top=[];v95=[];wech=[];halt=[];ruck=[];um=[];dauer=[];weg=[];still=[]
    for k,t in f.items():
        fr=[p for x,_ in t for p in x]; per=len(t[0][0]); dt=0.05/per
        v=[]
        for a,b in zip(fr,fr[1:]):
            dy=(b[0]-a[0]+180)%360-180; dp=b[1]-a[1]; v.append((dy/dt,dp/dt))
        s=[math.hypot(*x) for x in v]
        if len(s)<20: continue
        top.append(max(s)); v95.append(q(s,.95)); still.append(sum(x<5 for x in s)/len(s))
        ruck.append(q([math.hypot(b[0]-a[0],b[1]-a[1])/dt for a,b in zip(v,v[1:])],.95))
        # Ruckeln: Der Blick bremst zwischen zwei Schüben fast ganz ab und fährt gleich wieder an
        z=0;hoch=0;tal=None
        for x in s:
            if x>25 and (tal is None or x>4*max(tal,2)):
                if tal is not None: z+=1
                tal=None;hoch=x if tal is None else max(hoch,x)
            hoch=max(hoch,x)
            if hoch>25 and x<hoch/4: tal=x if tal is None else min(tal,x); hoch=hoch if tal is None else max(4*tal,8)
        puls.append(z/(len(t)/20))
        # Drehungen: zusammenhängende Stücke über 60 Grad/s
        i=0
        while i<len(s):
            if s[i]>60:
                j=i
                while j<len(s) and s[j]>60: j+=1
                w=math.hypot(sum(x[0] for x in v[i:j]),sum(x[1] for x in v[i:j]))*dt
                if w>8: dauer.append((j-i)*dt*1000); weg.append(w)
                i=j
            else: i+=1
        ks=[re.sub(r'[J+]','',x[1]) for x in t]; w=sum(a!=b for a,b in zip(ks,ks[1:])); wech.append(w/(len(ks)/20))
        i=0
        while i<len(ks):
            j=i
            while j<len(ks) and ks[j]==ks[i]: j+=1
            if ks[i]: halt.append(j-i)
            i=j
    if not top: print(n,'nichts'); continue
    print(f'{n}: {len(top)} Kämpfe; schnellste Drehung Mitte {st.median(top):.0f} Grad/s, 95 %-Tempo {st.median(v95):.0f}, Ruck {st.median(ruck):.0f}, Kamera still {100*st.mean(still):.0f} % der Zeit')
    g=lambda lo,hi:[d for d,w in zip(dauer,weg) if lo<=w<hi]
    print('   Dauer der Drehungen in ms (Mitte): 8-25 Grad %.0f, 25-60 Grad %.0f, über 60 Grad %.0f; Streuung %.0f; Drehungen pro Kampf %.1f'%(q(g(8,25),.5),q(g(25,60),.5),q(g(60,999),.5),st.pstdev(dauer) if len(dauer)>1 else 0,len(dauer)/len(top)))
    print('   Anfahren und Abbremsen pro Sekunde: %.1f'%st.mean(puls))
    print('   Tastenwechsel pro Sekunde %.1f; Taste gehalten: Mitte %d Ticks, höchstens 1 Tick %d %%, höchstens 2 Ticks %d %%'%(st.mean(wech),q(halt,.5),100*sum(h<=1 for h in halt)/max(1,len(halt)),100*sum(h<=2 for h in halt)/max(1,len(halt))))

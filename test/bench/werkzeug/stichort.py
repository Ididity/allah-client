# stichort.py <lauf...>: wie weit die Vorhersage (er in 0 und 1 Ticks) von der echten Stelle auf dem Server weg war
import re,sys
S='@ABLAGE@/'
for n in sys.argv[1:]:
    t=open(S+'bench/'+n+'.log',errors='replace').read().splitlines()
    spur={};cur=None;pred=None;d={0:[],1:[]};best={}
    rows=[]
    for z in t:
        m=re.search(r'STICHSERVER t(\d+) ich \S+ \S+ \S+ .*Er (\S+) (\S+) (\S+)',z)
        if m:
            rows.append(('S',int(m[1]),float(m[2]),float(m[4])));continue
        m=re.search(r'\[SLAM\] Speer.*er (\S+) (\S+) dann (\S+) (\S+)',z)
        if m:
            rows.append(('P',0,float(m[1]),float(m[2]),float(m[3]),float(m[4])));continue
        m=re.search(r'STICH (\d+)\|(\w+)\|(\d+)\|(\d+)\|([^|]*)\|',z)
        if m: rows.append(('E',m[2],int(m[3]),int(m[4]),m[5]))
    # je Kampf auswerten
    fight=[];out={}
    for r in rows:
        if r[0]!='E': fight.append(r);continue
        key=(r[1],r[2],r[3])
        srv=[x for x in fight if x[0]=='S']
        idx=0;last=None
        for i,x in enumerate(fight):
            if x[0]=='P':
                nx=[y for y in fight[i+1:] if y[0]=='S'][:3]
                if len(nx)<3 or r[4]=='steht': continue
                for shift in range(3):
                    y=nx[shift]
                    out.setdefault(key,{}).setdefault(('0',shift),[]).append(((x[2]-y[2])**2+(x[3]-y[3])**2)**.5)
                    out.setdefault(key,{}).setdefault(('1',shift),[]).append(((x[4]-y[2])**2+(x[5]-y[3])**2)**.5)
        fight=[]
    print(n,'mittlerer Abstand: er(0) zu Server +1/+2/+3 | er(1) zu +1/+2/+3')
    for k in sorted(out):
        o=out[k]
        f=lambda a:' '.join('%.2f'%(sum(o[(a,s)])/len(o[(a,s)])) for s in range(3))
        print('  %s ping %d|%d  n %d  %s | %s'%(k[0],k[1],k[2],len(o[('0',0)]),f('0'),f('1')))

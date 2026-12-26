#!/usr/bin/env python3
# modvgl.py <alt> <neu> : Modul-Tests zweier Läufe nebeneinander, nur was sich geändert hat
import sys
S='@ABLAGE@/bench/'
def l(n):
    E={}
    for z in open(S+n+'.log',errors='replace'):
        i=z.find('[BENCH] MODUL ')
        if i>=0:
            p=z[i+14:].split('|'); E[int(p[0])]=p
    return E
a,b=l(sys.argv[1]),l(sys.argv[2])
print(len(a),len(b),'ok',sum(p[3]=='ok' for p in a.values()),sum(p[3]=='ok' for p in b.values()))
for k in sorted(b):
    if k not in a or a[k][3]!=b[k][3]: print(k,b[k][1],'|',b[k][2],'| vorher',a.get(k,['']*5)[3],a.get(k,['']*5)[4],'| jetzt',b[k][3],b[k][4])

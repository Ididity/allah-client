# nie.py <läufe…> [-- bewegung …] : Varianten, die in keinem der Läufe voll wurden, mit den Pops je Lauf
import sys,re
sys.path.insert(0,'@ABLAGE@/tools')
a=sys.argv[1:]; mv=[]
if '--' in a: i=a.index('--'); mv=a[i+1:]; a=a[:i]
D='@ABLAGE@/bench/'
P={}; Q={}
for f in a:
    for l in open(D+f+'.log',errors='replace'):
        if 'ERGEBNIS ' in l:
            q=l.split('ERGEBNIS ')[1].split('|'); P.setdefault(int(q[0]),{})[f]=int(q[17]); Q[int(q[0])]=q
n=0
for i in sorted(P,key=lambda i:(Q[i][11],Q[i][12],i)):
    if len(P[i])==len(a) and max(P[i].values())<3 and (not mv or Q[i][11] in mv):
        n+=1; q=Q[i]; print(i,q[1],q[2],'mein',q[3],q[7],'|',q[11],'|',q[12],'| Abstand',q[8],'Winkel',q[9],'|',' '.join(str(P[i][f]) for f in a))
print(n)

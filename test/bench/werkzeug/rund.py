# rund.py <log> <nr> [von] [bis] : eine Runde kurz, Tick für Tick (Tick ab dem Schlag), mit Grund wenn der alte Plan nicht mehr geht
import re,sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
q=load(sys.argv[1])[int(sys.argv[2])];a=int(sys.argv[3]) if len(sys.argv)>3 else 0;b=int(sys.argv[4]) if len(sys.argv)>4 else 99
print({k:v for k,v in q.items() if k!='log'})
t0=None
for y in q['log']:
    m=re.match(r't(\d+) (.*)',y)
    if not m: continue
    t=int(m[1]);x=m[2]
    if t0 is None: t0=t
    if not a<=t-t0<=b: continue
    if x.startswith('Spur'):
        n=re.match(r'Spur ich (\S+) (\S+) (\S+) v \S+ \S+ \S+ ?(\S*) w.*? er (\S+) (\S+) (\S+) \|0 (\S+) (\S+) (\S+)',x)
        g=re.search(r'\|1 (\S+) (\S+) (\S+)',x)
        if n: print('      ich %.2f %.2f %.2f %s   er %.2f %.2f %.2f (Bild %.2f %.2f %.2f)'%(float(n[1]),float(n[2]),float(n[3]),n[4],float(n[8]),float(n[9]),float(n[10]),float(n[5]),float(n[6]),float(n[7])))
        continue
    x=re.sub(r' geprüft','',x);x=re.sub(r'(\d+\.\d) ms ','',x)
    print(' %3d %s'%(t-t0,x[:300]))

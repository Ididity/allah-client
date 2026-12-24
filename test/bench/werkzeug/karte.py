import sys,re
# karte.py <logdatei> <nr> [von-y bis-y]: Schichten nebeneinander
f,n=sys.argv[1],sys.argv[2]; lo,hi=(int(sys.argv[3]),int(sys.argv[4])) if len(sys.argv)>4 else (99,104)
on=False; L={}; y=None
for l in open(f,errors='replace'):
    if 'START ' in l: on='START %s|'%n in l
    if on and 'KARTE ' in l:
        t=l.split('KARTE ')[1].rstrip('\n')
        m=re.match(r'y (-?\d+), x (-?\d+) bis (-?\d+), z von (-?\d+)',t)
        if m: y=int(m[1]); X=int(m[2]); Z=int(m[4]); L[y]=[]
        else: L[y].append(t)
ys=[y for y in sorted(L) if lo<=y<=hi]
print('x von %d nach rechts, z von %d nach unten'%(X,Z)); print('     '+'  '.join(('y %d'%y).ljust(17) for y in ys))
for i in range(17): print('%4d '%(Z+i)+'  '.join(L[y][i] for y in ys))

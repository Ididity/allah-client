#!/usr/bin/env python3
# blick.py <lauf> <nr> : nach dem ersten Totem je Tick, wo er für mich steht, wohin ich müsste und wohin ich schaue
import re,sys,glob,os,math
S='@ABLAGE@'
n,i=sys.argv[1],sys.argv[2]
p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
an=False; pop=False; alt=None; k=0; schlag=''
for f in fs:
    for l in open(f,encoding='utf-8',errors='replace'):
        if f'BENCH] START {i}|' in l: an=True; continue
        if f'ERGEBNIS {i}|' in l: an=False
        if not an: continue
        if 'Totem 1 geplatzt' in l: pop=True
        if not pop: continue
        m=re.search(r'Ziel 2 Leben [\d.]+ Schutz (-?\d+).*?geprüft: (\S+)',l)
        if m: schlag=m.group(1)+' '+m.group(2)
        if 'Schlag in der Luft' in l: print('        GESCHLAGEN')
        m=re.search(r't(\d+) Spur ich (\S+) (\S+) (\S+) .*? er (\S+) (\S+) (\S+) .*?Blick (\S+) (\S+) fehlt (\S+) (\S+)',l)
        if m:
            t=int(m.group(1)); ix,iy,iz,ex,ey,ez,yaw,pit,fy,fp=[float(x) for x in m.groups()[1:]]
            ax,ay,az=ix,iy+1.62,iz
            def win(X,Y,Z):
                dx,dy,dz=X-ax,Y-ay,Z-az; return math.degrees(math.atan2(dz,dx))-90, -math.degrees(math.atan2(dy,math.hypot(dx,dz)))
            cy,cp=win(ex,ey+0.9,ez)
            q=lambda v,a,b: max(a,min(b,v))
            ny,np=win(q(ax,ex-.15,ex+.15),q(ay,ey+.15,ey+1.65),q(az,ez-.15,ez+.15))
            w=lambda a:(a+180)%360-180
            d='' if alt is None else f'schritt {ex-alt[0]:+.2f} {ey-alt[1]:+.2f} {ez-alt[2]:+.2f}'
            print(f't{t} ich {ix:.2f} {iy:.2f} {iz:.2f} er {ex:.2f} {ey:.2f} {ez:.2f} {d:28} Mitte {w(cy):6.0f} {cp:4.0f}  nah {w(ny):6.0f} {np:4.0f}  Blick {w(yaw):6.0f} {pit:4.0f} fehlt {fy:.0f} {fp:.0f}  | {schlag}')
            alt=(ex,ey,ez); k+=1
            if k>16: sys.exit()

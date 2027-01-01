# Zeichnet die Kristall-Symbole: jede Fläche hat Punkte mit Höhe, daraus kommt die Helligkeit. Gibt eine Vorschau und die Daten für Icons.java aus.
import math, sys
from PIL import Image, ImageDraw
L = (-0.46, -0.66, 0.6); q = math.sqrt(sum(a*a for a in L)); L = tuple(a/q for a in L)

def light(f):
    a, b, c = f[0], f[1], f[2]
    u = [b[i]-a[i] for i in range(3)]; v = [c[i]-a[i] for i in range(3)]
    n = [u[1]*v[2]-u[2]*v[1], u[2]*v[0]-u[0]*v[2], u[0]*v[1]-u[1]*v[0]]
    s = math.sqrt(sum(x*x for x in n)) or 1
    if n[2] < 0: n = [-x for x in n]
    return max(0, sum(n[i]/s*L[i] for i in range(3)))

def mirror(fs, cx=12): return [[(2*cx-x, y, z) for x, y, z in f] for f in fs]
def turn(fs, ox, oy, ang, s=1):
    c, k = math.cos(math.radians(ang)), math.sin(math.radians(ang))
    # u läuft in Blickrichtung des Winkels, v quer dazu
    return [[(ox+s*(u*c-v*k), oy+s*(u*k+v*c), z*s) for u, v, z in f] for f in fs]

def prism(base, ang, length, half, tip, skew=0.15, z=1.0, foot=0.6):
    """Ein Kristall: drei Seiten und eine Spitze. u läuft vom Fuß zur Spitze."""
    a, b = half, half*0.42; u1 = length-tip
    h = half*0.9*z
    p = dict(l0=(foot, -a, 0), m0=(0, -b, h), n0=(0, b, h), r0=(foot, a, 0), l1=(u1+tip*0.16, -a, 0), m1=(u1-tip*0.1, -b, h), n1=(u1-tip*0.16, b, h), r1=(u1+tip*0.05, a, 0), t=(length, a*skew, h*0.25))
    f = [['l0','m0','m1','l1'], ['m0','n0','n1','m1'], ['n0','r0','r1','n1'], ['l1','m1','t'], ['m1','n1','t'], ['n1','r1','t']]
    return turn([[p[k] for k in g] for g in f], base[0], base[1], ang)

I = {}
# Schwert
b = [[(8,-1.9,0),(20,-1.9,0),(20,0,1.5),(8,0,1.5)], [(8,1.9,0),(20,1.9,0),(20,0,1.5),(8,0,1.5)], [(20,-1.9,0),(24.6,0,0.2),(20,0,1.5)], [(20,1.9,0),(24.6,0,0.2),(20,0,1.5)]]
c = (6.9,0,1.9); g = [(6.5,-5.6,0),(8.4,-1.7,0),(8.4,1.7,0),(6.5,5.6,0),(5.6,1.7,0),(5.6,-1.7,0)]
b += [[g[i], g[(i+1)%6], c] for i in range(6)]
b += [[(2.4,-1.0,0),(5.6,-1.0,0),(5.6,0,0.9),(2.4,0,0.9)], [(2.4,1.0,0),(5.6,1.0,0),(5.6,0,0.9),(2.4,0,0.9)]]
g = [(-0.9,0,0),(0.9,-1.9,0),(2.7,0,0),(0.9,1.9,0)]; c = (0.9,0,1.5); b += [[g[i], g[(i+1)%4], c] for i in range(4)]
I['combat'] = turn(b, 3.55, 20.45, -45, 1.03)
# Kristallgruppe
I['crystal'] = prism((8.6,21.6), -118, 12.6, 2.5, 4.4, -0.3) + prism((15.6,21.8), -63, 10.8, 2.2, 3.8, 0.3) + prism((12.1,22.6), -89, 21.4, 3.7, 7.0, 0.25)
# Blitz
A,B,C,D,E,F,G = (11.6,1.4,0),(17.6,1.4,0),(14.0,9.0,0),(20.2,9.0,0),(7.8,22.8,0),(10.2,13.9,0),(3.9,13.9,0); P,Q = (12.1,8.6,2.0),(12.2,13.0,2.0)
I['macro'] = [[A,B,C,P],[A,P,G],[P,Q,F,G],[P,C,D,Q],[Q,D,E],[Q,E,F]]
# Flügel aus Splittern
def shard(a, t, l, r, h): m = ((l[0]+r[0])/2, (l[1]+r[1])/2, h); return [[(*a,0),(*l,0),m],[(*l,0),(*t,0),m],[(*t,0),(*r,0),m],[(*r,0),(*a,0),m]]
I['movement'] = shard((9.0,22.0),(19.6,16.6),(12.4,17.6),(15.0,20.6),1.3) + shard((6.0,20.6),(21.6,11.2),(10.4,14.2),(14.4,17.6),1.6) + shard((3.0,18.6),(22.6,2.2),(7.0,8.8),(12.6,13.8),2.0)
# Kartennadel
o = [(12,1.5),(17.4,3.7),(19.9,8.9),(18.3,13.4),(12,22.8),(5.7,13.4),(4.1,8.9),(6.6,3.7)]
n = [(12,5.3),(14.6,6.3),(15.7,8.9),(14.6,11.5),(12,12.6),(9.4,11.5),(8.3,8.9),(9.4,6.3)]
I['baritone'] = [[(*o[i],0),(*o[(i+1)%8],0),(*n[(i+1)%8],1.9),(*n[i],1.9)] for i in range(8)] + [[(*n[i],-0.6),(*n[(i+1)%8],-0.6),(12,8.9,-2.3)] for i in range(8)]
# Würfel
T,R_,M,Lf = (12,1.8),(20.9,6.7),(12,11.6),(3.1,6.7); Ld,Md,Rd = (3.1,16.9),(12,22.2),(20.9,16.9)
def face(a,b,c,d,z0,z1,z2,z3,k=0.0):
    m = (sum(p[0] for p in (a,b,c,d))/4, sum(p[1] for p in (a,b,c,d))/4)
    return [[(*a,z0),(*b,z1),(*c,z2),(*d,z3)]]
I['minigames'] = face(T,R_,M,Lf,-4,0,4,0) + face(Lf,M,Md,Ld,0,5.2,1.6,-3.6) + face(M,R_,Rd,Md,5.2,0,-3.6,1.6)
def pip(c, ux, uy, vx, vy, s): return [(c[0]+ux*s,c[1]+uy*s),(c[0]+vx*s,c[1]+vy*s),(c[0]-ux*s,c[1]-uy*s),(c[0]-vx*s,c[1]-vy*s)]
PIPS = [pip((12,6.7),1,0.55,1,-0.55,1.5)] + [pip((x,y),1,0.58,0,1.15,1.05) for x,y in ((5.7,11.3),(9.4,16.7))] + [pip((x,y),1,-0.58,0,1.15,1.0) for x,y in ((14.5,18.6),(16.45,14.3),(18.4,10.0))]
# Spitzhacke
h = []
for s in (-1,1):
    tip=(13.2,9.9*s,0); om=(19.2,6.2*s,0); oc=(21.6,0,0); im=(15.9,5.4*s,0); ic=(18.0,0,0); rm=(17.6,5.6*s,1.5); rc=(19.8,0,1.9)
    h += [[tip,om,rm],[om,oc,rc,rm],[tip,im,rm],[im,ic,rc,rm]]
h = [[(-1.2,-1.05,0),(18.4,-1.05,0),(18.4,0,1.0),(-1.2,0,1.0)],[(-1.2,1.05,0),(18.4,1.05,0),(18.4,0,1.0),(-1.2,0,1.0)]] + h
I['world'] = turn(h, 4.3, 20.9, -48, 1.0)
# Auge
o = [(1.2,12),(6.6,6.3),(12,4.3),(17.4,6.3),(22.8,12),(17.4,17.7),(12,19.7),(6.6,17.7)]
n = [(12+4.5*math.cos(math.radians(180+45*i)), 12+4.5*math.sin(math.radians(180+45*i))) for i in range(8)]
e = [[(*o[i],0),(*o[(i+1)%8],0),(*n[(i+1)%8],1.9),(*n[i],1.9)] for i in range(8)]
w = [(12+2.5*math.cos(math.radians(180+45*i)), 12+2.5*math.sin(math.radians(180+45*i))) for i in range(8)]
e += [[(*n[i],0),(*n[(i+1)%8],0),(*w[(i+1)%8],-3.2),(*w[i],-3.2)] for i in range(8)]
I['render'] = e; FIX={'render': {i: 0.02+0.10*(i%3) for i in range(8,16)}}
e += [[(*w[i],0),(*w[(i+1)%8],0),(12,12,1.5)] for i in range(8)]
# Anzeigen: drei Platten mit gekappten Ecken
def plate(x,y,w,h,c,z):
    m1=(x+w*0.34,y+h*0.5,z); m2=(x+w*0.66,y+h*0.5,z)
    p=[(x+c,y,0),(x+w,y,0),(x+w,y+h-c,0),(x+w-c,y+h,0),(x,y+h,0),(x,y+c,0)]
    return [[p[0],p[1],m2,m1],[p[1],p[2],m2],[p[2],p[3],m2],[p[3],p[4],m1,m2],[p[4],p[5],m1],[p[5],p[0],m1]]
I['hud'] = plate(1.8,3.2,12.4,9.6,2.2,1.7) + plate(15.6,3.2,6.6,9.6,1.8,1.3) + plate(1.8,14.4,20.4,6.6,2.0,1.4)
# Ein-Zeichen
ring=[]; N=10; a0=-62; a1=242
for i in range(N):
    p=[math.radians(a0+(a1-a0)*(i+k)/N) for k in (0,1)]
    O=[(12+9.9*math.cos(t),12.9+9.9*math.sin(t),0) for t in p]; J=[(12+6.1*math.cos(t),12.9+6.1*math.sin(t),0) for t in p]; K=[(12+8.1*math.cos(t),12.9+8.1*math.sin(t),1.5) for t in p]
    ring += [[O[0],O[1],K[1],K[0]],[K[0],K[1],J[1],J[0]]]
    if i==0: ring += [[O[0],K[0],J[0]]]
    if i==N-1: ring += [[O[1],K[1],J[1]]]
I['active'] = ring + shard((12,1.2),(12,13.6),(13.9,5.0),(10.1,5.0),1.6)
# Zahnrad
g=[]; Z=8; out=[]
for i in range(Z):
    for d,r in ((-15.5,7.5),(-10.5,10.7),(10.5,10.7),(15.5,7.5)):
        t=math.radians(i*45+d-90); out.append((12+r*math.cos(t),12+r*math.sin(t),0))
inn=[(12+5.4*math.cos(math.radians(i*45-22.5-90)),12+5.4*math.sin(math.radians(i*45-22.5-90)),2.0) for i in range(Z)]
for i in range(Z):
    o4=out[i*4:i*4+4]; nx=out[(i*4+4)%32]; a,b_=inn[i],inn[(i+1)%Z]
    g += [[a,o4[0],o4[1]],[o4[1],o4[2],b_,a],[b_,o4[2],o4[3]],[b_,o4[3],nx]]
cc=[(12+4.0*math.cos(math.radians(i*60-90)),12+4.0*math.sin(math.radians(i*60-90)),0) for i in range(6)]
I['client'] = g + [[(inn[i][0],inn[i][1],-0.4),(inn[(i+1)%Z][0],inn[(i+1)%Z][1],-0.4),(12,12,-2.6)] for i in range(Z)] + [[cc[i],cc[(i+1)%6],(12,12,1.9)] for i in range(6)]
# Stern
s=[(12+(11.2 if i%2==0 else 4.9)*math.cos(math.radians(i*36-90)),12.7+(11.2 if i%2==0 else 4.9)*math.sin(math.radians(i*36-90)),0) for i in range(10)]
I['favorites'] = [[s[i],s[(i+1)%10],(12,12.7,3.0)] for i in range(10)]
# Das M aus Splittern
def half():
    a0=(1.6,22.0,0);a1=(4.5,23.2,1.7);a2=(6.9,21.4,0);b0=(1.6,6.6,0);b1=(4.3,8.2,1.7);b2=(6.9,11.4,0);t=(3.9,0.9,0)
    c1=(12,19.6,0);c2=(12,15.0,1.9);c3=(12,10.6,0)
    return [[a0,a1,b1,b0],[a1,a2,b2,b1],[b0,b1,t],[b1,c3,t][::-1] if False else [t,b1,c2,c3],[b1,b2,c1,c2]]
I['logo'] = half()+mirror(half())

def ramp(v):
    st=[(0.0,(14,52,84)),(0.3,(30,104,152)),(0.58,(74,178,230)),(0.8,(150,222,250)),(1.0,(240,252,255))]
    for (a,c),(b,d) in zip(st,st[1:]):
        if v<=b:
            k=(v-a)/(b-a); return tuple(round(c[i]+(d[i]-c[i])*k) for i in range(3))
    return st[-1][1]

def norm(fs):
    v=[light(f) for f in fs]; lo,hi=min(v),max(v)
    return [0.14+0.86*((x-lo)/(hi-lo) if hi-lo>1e-6 else 0.5) for x in v]

def paint(d, name, ox, oy, size):
    fs=I[name]; br=norm(fs); k=size/24
    for i,v in FIX.get(name,{}).items(): br[i]=v
    for f,v in zip(fs,br): d.polygon([(ox+p[0]*k,oy+p[1]*k) for p in f], fill=ramp(v))
    if name=='minigames':
        for p in PIPS: d.polygon([(ox+x*k,oy+y*k) for x,y in p], fill=(9,30,48))

def dump():
    out=[]
    for n,fs in I.items():
        br=norm(fs)
        for i,v in FIX.get(n,{}).items(): br[i]=v
        t=' '.join('%d:%s'%(round(b*99),','.join('%g,%g'%(round(p[0],2),round(p[1],2)) for p in f)) for f,b in zip(fs,br))
        if n=='minigames': t+=' '+' '.join('0:'+','.join('%g,%g'%(round(x,2),round(y,2)) for x,y in p) for p in PIPS)
        out.append((n,t))
    return out

if __name__=='__main__':
    names=list(I); S=4; W=13*150; im=Image.new('RGB',(W*1,330*1),(12,20,28)); big=Image.new('RGB',(W*S//2,330*S//2),(12,20,28)); d=ImageDraw.Draw(big)
    for i,n in enumerate(names): paint(d,n,(i*150+15)*S//2,15*S//2,120*S//2); paint(d,n,(i*150+30)*S//2,170*S//2,40*S//2); paint(d,n,(i*150+90)*S//2,178*S//2,24*S//2)
    big.resize((W,330),Image.LANCZOS).save('@ABLAGE@/neu/zeichen.png')
    print(names, sum(len(v) for v in I.values()))

    import json; json.dump(dump(), open('@ABLAGE@/neu/zeichen.json','w'), indent=0); print(sum(len(t) for _,t in dump()))

# rutscht.py <lauf…> : Kämpfe, in denen sich das Sprengen eines Crystals, der schon steht, von Tick zu Tick weiterschiebt
import re,sys
S='@ABLAGE@'
for run in sys.argv[1:]:
    n=0;fight=[];tot=0;out=[]
    slide=0;last=None;best=0;where='';hist=[]
    for line in open(f'{S}/bench/{run}.log',errors='replace'):
        m=re.search(r'\] t(\d+) Ziel \d+ .*? Schutz (\d+)/\S+ .*?geprüft: \[(-?\d+) (-?\d+) (-?\d+) (o-?\d+) (c-?\d+) @(\d+) ([\d.]+)/([\d.]+) (\d+)%',line)
        if m:
            t=int(m[1]);prot=int(m[2]);pos=(m[3],m[4],m[5]);cry=int(m[7][1:]);at=int(m[8])
            if cry<0 and last and last[0]==pos and t==last[1]+1 and t+at>last[1]+last[2] and prot<=at+1:
                slide+=1
                if slide>best: best=slide;where=f't{t}'
            elif not(last and last[0]==pos and t==last[1]+1 and t+at==last[1]+last[2]): slide=0
            last=(pos,t,at) if cry<0 else None
        m=re.search(r'ERGEBNIS (\d+)\|(.*)',line)
        if m:
            f=m[2].split('|');tot+=1
            if best>=int(__import__("os").environ.get("AB","3")): out.append((int(m[1]),best,where,f[0],f[10] if len(f)>10 else '',f[11] if len(f)>11 else '',f[16:20]))
            best=0;slide=0;last=None
    print(run,tot,'Kämpfe, davon rutscht es in',len(out))
    for o in out[:40]: print('  ',o)

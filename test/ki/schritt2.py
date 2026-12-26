import sys; sys.path.insert(0,'@ABLAGE@/ki')
from frag import ask,ton
S='@ABLAGE@/ki/'
rolle=open(S+'rolle.txt').read()
for q in ("Mach bitte vorright an","Was ist besser, Schutz vier oder Explosionsschutz vier?","Mach Kill Aura aus und Fly an"):
    a,t,x=ask([{"role":"system","content":rolle},{"role":"user","content":q}],temperature=0.5)
    print(q,'|',t,'s|',repr(a),x.get('prompt_n'),flush=True)

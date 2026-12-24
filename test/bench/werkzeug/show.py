# show.py <log> <pops> <n> [text] : zeigt die Abläufe der ersten n Varianten mit so vielen Pops (gekürzt)
import sys; sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load,why
import re
r=load(sys.argv[1]);want=int(sys.argv[2]);n=int(sys.argv[3]);txt=sys.argv[4] if len(sys.argv)>4 else ''
c=0
for i,q in sorted(r.items()):
    if q['pops']!=want or txt not in why(q) or q['start']!='lief': continue
    c+=1
    if c>n: break
    print('=====',i,q['art'],'ping',q['ping'],'ich',q['meins'],q['ruest'],q['leben'],q['schwer'],q['versatz'],q['bewegung'],q['land'],q['block'],'|',q['treffer'],q['notiz'])
    last=None
    for x in q['log']:
        y=re.sub(r' <[^>]*>','',x)
        if ', 0 geprüft' in y:
            if last=='0': continue
            last='0'
        else: last=''
        print('  ',y[:230])

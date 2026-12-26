# blatt.py <ziel> <nr…> : je Zeile ohne / mit nebeneinander
import sys,os
from PIL import Image,ImageDraw
S='@ABLAGE@'; out=sys.argv[1]; ids=[int(x) for x in sys.argv[2:]]
W,H=620,348
img=Image.new('RGB',(W*2+6,(H+18)*len(ids)),(30,30,30)); d=ImageDraw.Draw(img)
for r,i in enumerate(ids):
    for k,h in enumerate(('ohne','mit')):
        p=f'{S}/{os.environ.get('B','bilder8')}/{i}-{h}.png'
        if os.path.exists(p): img.paste(Image.open(p).convert('RGB').resize((W,H)),(k*(W+6),r*(H+18)+18))
        d.text((k*(W+6)+4,r*(H+18)+3),f'{i} {h}',fill=(255,255,255))
img.save(out)

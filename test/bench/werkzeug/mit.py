# mit.py <ordner> <ziel> <spalten> <nr…> : nur die Bilder mit Modul, als Übersicht
import sys,os
from PIL import Image,ImageDraw
S='@ABLAGE@'; d0=sys.argv[1]; out=sys.argv[2]; n=int(sys.argv[3]); ids=sys.argv[4:]
W,H=1500//n,1500//n*480//854
rows=(len(ids)+n-1)//n
img=Image.new('RGB',(W*n,(H+14)*rows),(30,30,30)); d=ImageDraw.Draw(img)
for k,i in enumerate(ids):
    p=f'{S}/{d0}/{i}-mit.png'
    x,y=k%n*W,k//n*(H+14)
    if os.path.exists(p): img.paste(Image.open(p).convert('RGB').resize((W-4,H)),(x,y+14))
    d.text((x+4,y+1),i,fill=(255,255,255))
img.save(out)

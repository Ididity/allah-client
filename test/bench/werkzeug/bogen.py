# bogen.py <ziel.png> <spalten> <breite> <bilder…> : viele Bilder auf einen Bogen
import sys
from PIL import Image,ImageDraw
z,c,w=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]); f=sys.argv[4:]
a=[Image.open(x).convert('RGB') for x in f]; h=int(w*a[0].height/a[0].width)
im=Image.new('RGB',(c*(w+4),((len(a)+c-1)//c)*(h+14)),(60,60,60)); d=ImageDraw.Draw(im)
for i,(x,n) in enumerate(zip(a,f)):
    im.paste(x.resize((w,h),Image.LANCZOS),((i%c)*(w+4),(i//c)*(h+14)+12)); d.text(((i%c)*(w+4)+2,(i//c)*(h+14)),n.split('/')[-1],fill=(255,255,255))
im.save(z)

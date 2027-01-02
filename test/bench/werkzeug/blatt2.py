# blatt2.py ziel.png spalten breite bild... : mehrere Bilder auf ein Blatt
import sys
from PIL import Image
z,n,b=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]); ims=[Image.open(p).convert('RGB') for p in sys.argv[4:]]
ims=[i.resize((b,round(i.height*b/i.width)),Image.LANCZOS) for i in ims]; h=ims[0].height; r=(len(ims)+n-1)//n
o=Image.new('RGB',(n*b+(n-1)*6,r*h+(r-1)*6),(90,90,90))
for k,i in enumerate(ims): o.paste(i,(k%n*(b+6),k//n*(h+6)))
o.save(z)

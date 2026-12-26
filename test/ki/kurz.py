# kurz.py : versteht es ganz kurze Wörter besser, wenn Stille dazukommt?
import sys,wave,io,base64,os; sys.path.insert(0,'@ABLAGE@/ki')
from frag import ask
N='@ABLAGE@/ki/natur/'; W='@ABLAGE@/ki/wav/'
P="Transcribe the following speech segment in German into German text. Only output the transcription, with no newlines."
def laden(f,vorne,ganz):
    w=wave.open(f); d=w.readframes(w.getnframes()); w.close()
    d=b'\0\0'*int(16000*vorne)+d; d+=b'\0\0'*max(0,int(16000*ganz)-len(d)//2)
    b=io.BytesIO(); w=wave.open(b,'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes(d); w.close()
    return {"type":"input_audio","input_audio":{"data":base64.b64encode(b.getvalue()).decode(),"format":"wav"}},len(d)/32000
for f in [N+v+'-'+t+'.wav' for t in ('ja','nein') for v in ('thorsten','kerstin','karlsson')]+[W+'m.wav',W+'n.wav']:
    o=[]
    for vorne,ganz in ((0,0),(0,1.5),(0.5,2),(0.5,3)):
        t,l=laden(f,vorne,ganz); a,z,x=ask([{"role":"user","content":[t,{"type":"text","text":P}]}],temperature=0.0); o.append(f'{l:.1f}s: {a[:40]!r}')
    print(os.path.basename(f)[:-4],' | '.join(o),flush=True)
print('ENDE')

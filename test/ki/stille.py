# stille.py : schadet oder hilft die Stille bei kurzen Sätzen? Mit genau dem, was der Client schickt
import sys,wave,io,base64,os,glob; sys.path.insert(0,'@ABLAGE@/ki')
from frag import ask
N='@ABLAGE@/ki/natur/'
H="Transcribe the following speech segment in %s. Only output the transcription, with no newlines."
def daten(d):
    b=io.BytesIO(); w=wave.open(b,'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes(d); w.close()
    return {"type":"input_audio","input_audio":{"data":base64.b64encode(b.getvalue()).decode(),"format":"wav"}}
for f in sorted(glob.glob(N+'*.wav')):
    n=os.path.basename(f)[:-4]; de=n.split('-')[0] not in ('ryan','amy')
    w=wave.open(f); d=w.readframes(w.getnframes()); w.close(); c=len(d)//2
    if c>=40000: continue
    s=b'\0\0'*8000+d; s+=b'\0\0'*max(0,48000-len(s)//2)
    a,z,x=ask([{"role":"user","content":[daten(s),{"type":"text","text":H%("German into German text" if de and c<24000 else "its original language")}]}],temperature=0.0,max_tokens=24+len(s)//32000*12)
    print(f'{n} | {c/16000:.1f} s | {z} | {a}',flush=True)
print('ENDE')

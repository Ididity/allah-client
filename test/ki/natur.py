# natur.py : spricht Testsätze mit natürlicher klingenden Stimmen (Piper) und speichert sie mit 16 kHz
import sys,wave,os,array
from piper import PiperVoice
P='@ABLAGE@/piper/'; W='@ABLAGE@/ki/natur/'
os.makedirs(W,exist_ok=True)
T={"aura":"Mach Kill Aura aus und Fullbox an","ja":"Ja","jagenau":"Ja genau","nein":"Nein","bright":"Mach Fullbright an","totem":"Schalte Auto Totem an und Zoom aus",
   "herzen":"Wie viele Herzen hat ein Spieler?","kristall":"Wie viel Schaden macht ein Kristall bei voller Rüstung?","fackel":"Wie baue ich eine Fackel?","licht":"Mach das Licht an",
   "tap":"Was macht der Triple Tap?","tipp":"Hast du einen Tipp für Kristall Kämpfe?"}
for v in sys.argv[1:]:
    s=PiperVoice.load(P+v+'/'+v+'.onnx')
    for n,t in T.items():
        f=W+v.split('-')[1]+'-'+n+'.wav'
        w=wave.open(f+'.tmp','wb'); s.synthesize_wav(t,w); w.close()
        w=wave.open(f+'.tmp'); r=w.getframerate(); d=array.array('h',w.readframes(w.getnframes())); w.close(); os.remove(f+'.tmp')
        m=int(len(d)*16000/r); o=array.array('h',(0 for _ in range(m+4800)))
        for i in range(m):
            p=i*r/16000; k=int(p); q=p-k; a=d[k]; b=d[min(k+1,len(d)-1)]; o[i+1600]=int(a+(b-a)*q)
        w=wave.open(f,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes(o.tobytes()); w.close()
    print(v,s.config.sample_rate,flush=True)

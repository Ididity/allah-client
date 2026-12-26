# feder.py <rohr> <ordner>: speist das nachgebaute Mikrofon in Echtzeit. Liegt im Ordner eine Datei "sprich", wird die WAV darin gesprochen, sonst Stille
import sys,os,time,wave
rohr,ordner=sys.argv[1:3]; f=os.open(rohr,os.O_WRONLY); n=0; t=time.perf_counter(); ton=b''
while True:
    p=ordner+'/sprich'
    if os.path.exists(p):
        w=wave.open(open(p).read().strip()); assert w.getframerate()==16000; ton=w.readframes(w.getnframes()); w.close(); os.remove(p)
    x=ton[:320]; ton=ton[320:]; x=x+b'\0'*(320-len(x))
    os.write(f,x); n+=1
    w=t+n*0.01-time.perf_counter()
    if w>0: time.sleep(w)
    elif w<-0.3: t=time.perf_counter()-n*0.01  # Es hat lange keiner zugehört: nicht alles auf einmal nachholen

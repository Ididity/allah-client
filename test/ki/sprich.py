# sprich.py <name> <stimme> <text> : macht aus Text eine Aufnahme mit 16 kHz
import sys,wave,subprocess,array,os
n,v,t=sys.argv[1:4]; f='@ABLAGE@/ki/wav/'+n+'.wav'
subprocess.run(['espeak-ng','-v',v,'-s','145','-w',f+'.tmp',t],check=True)
w=wave.open(f+'.tmp'); r=w.getframerate(); d=array.array('h',w.readframes(w.getnframes())); w.close(); os.remove(f+'.tmp')
m=int(len(d)*16000/r); o=array.array('h',(0 for _ in range(m)))
for i in range(m):
    p=i*r/16000; k=int(p); q=p-k; a=d[k]; b=d[min(k+1,len(d)-1)]; o[i]=int(a+(b-a)*q)
w=wave.open(f,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes(o.tobytes()); w.close()

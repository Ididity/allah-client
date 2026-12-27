#!/usr/bin/env python3
# start.py : Prüft den fertigen Client auf einem echten Server. Adresse, Namen und Ablauf kommen aus dem Auslöser (client_payload).
# Alles, was etwas über den Server verrät, landet nur im Ordner aus/ und wird verschlüsselt abgelegt.
import json,os,socket,struct,subprocess,sys,time
W=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..')); AUS=W+'/aus'; os.makedirs(AUS,exist_ok=True)
A=json.load(open(os.environ['GITHUB_EVENT_PATH'])).get('client_payload',{})
for k in ('server','ich','gegner'):
    if A.get(k): print(f'::add-mask::{A[k]}')
def notiz(*a):
    with open(AUS+'/notiz.txt','a') as f: print(time.strftime('%H:%M:%S'),*a,file=f)
def varint(n):
    n&=0xffffffff; b=b''
    while True:
        x=n&127; n>>=7
        b+=bytes([x|(128 if n else 0)])
        if not n: return b
def ziel(server):
    """Name und Port. Aternos verrät den Port nur über den SRV-Eintrag."""
    if ':' in server: h,p=server.rsplit(':',1); return h,int(p)
    r=subprocess.run(['dig','+short','SRV','_minecraft._tcp.'+server],capture_output=True,text=True,timeout=20).stdout.split()
    return (r[3].rstrip('.'),int(r[2])) if len(r)>=4 else (server,25565)
def frage(server):
    h,p=ziel(server); t=time.time(); s=socket.create_connection((h,p),timeout=10); s.settimeout(10); weg=time.time()-t
    n=server.split(':')[0].encode(); d=b'\0'+varint(776)+varint(len(n))+n+struct.pack('>H',p)+b'\1'
    s.sendall(varint(len(d))+d+b'\1\0'); f=s.makefile('rb')
    def lies():
        n=i=0
        while True:
            b=f.read(1)[0]; n|=(b&127)<<i; i+=7
            if b<128: return n
    lies(); lies(); j=json.loads(f.read(lies())); s.close(); return h,p,weg*1000,j
def main():
    for _ in range(int(A.get('warten',1))):
        try:
            h,p,weg,j=frage(A['server']); j.pop('favicon',None); notiz('Server',h,p,f'{weg:.0f} ms',json.dumps(j,ensure_ascii=False)[:1500]); return
        except Exception as x: notiz('Server antwortet nicht:',repr(x)[:300]); time.sleep(10)
if __name__=='__main__': main(); print('fertig')

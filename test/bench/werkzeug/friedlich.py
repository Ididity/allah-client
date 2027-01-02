# friedlich.py : stellt eine kopierte Testwelt auf friedlich. Dort ist es Nacht, und ein Zombie hat die Figur schon einmal vor der ersten Prüfung erschlagen
import gzip,re,sys
def friedlich(welt):
    q=welt+'/level.dat'; b=gzip.open(q).read()
    z=re.sub(rb'(\x01\x00\x0aDifficulty).',lambda m:m.group(1)+b'\x00',b,flags=re.S)
    z=re.sub(rb'(\x08\x00\x0adifficulty)\x00.(?:easy|normal|hard)',lambda m:m.group(1)+b'\x00\x08peaceful',z,flags=re.S)
    if not(b'\x0aDifficulty\x00' in z or b'difficulty\x00\x08peaceful' in z): raise SystemExit('Schwierigkeit nicht gefunden in '+q)
    gzip.open(q,'wb').write(z)
if __name__=='__main__': friedlich(sys.argv[1])

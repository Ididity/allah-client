# exepruef.py <programm> <ordner mit geprüften live-Jars> : steckt jede geprüfte Datei Byte für Byte im Programm?
import sys, os, hashlib, json
exe = open(sys.argv[1], 'rb').read(); ok = True
for n in sorted(os.listdir(sys.argv[2])):
    if n.endswith('.jar'):
        b = open(os.path.join(sys.argv[2], n), 'rb').read(); hit = exe.find(b) >= 0; ok &= hit
        print('OK  ' if hit else 'FEHLT', n, len(b))
v = json.load(open(os.path.join(os.path.dirname(sys.argv[1]), sys.argv[3] if len(sys.argv)>3 else 'version.json')))
h = hashlib.sha256(exe).hexdigest(); print('Prüfsumme', 'OK' if v['sha256'] == h else 'FALSCH', v['version'], h[:16], 'Größe', len(exe)); print('ALLES GUT' if ok and v['sha256'] == h else 'NICHT GUT')

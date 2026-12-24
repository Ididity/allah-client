import sys,glob,re
# ablauf.py <lauf> <nr> [zeilen] : der Kampf ohne die Rechen-Zeilen, auch während der Lauf noch läuft
S='/tmp/claude-0/s/299574093942/scratchpad/'
n,want=sys.argv[1],int(sys.argv[2]); most=int(sys.argv[3]) if len(sys.argv)>3 else 60
fs=sorted(glob.glob(S+f'run/bench-{n}-*/out.log')) or glob.glob(S+f'bench/{n}.log')
for f in fs:
    cur=None; out=[]; res=''
    for l in open(f,errors='replace'):
        if 'BENCH] START ' in l: cur=int(l.split('START ')[1].split('|')[0])
        elif cur==want and 'Auto T-Tap]' in l:
            x=l.split('Auto T-Tap] ',1)[1].strip()
            if not re.search(r'^t\d+ (Spur|Warm|Ziel |Nichts:|Plan )|geprüft:',x): out.append(x[:210])
        elif 'ERGEBNIS %d|'%want in l: res=l.split('ERGEBNIS ')[1].strip()[:420]
        elif 'TOD' in l and cur==want: out.append(l.strip()[:150])
    if out or res:
        print(res); print('\n'.join(out[:most])); break

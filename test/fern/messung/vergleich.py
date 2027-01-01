"""vergleich.py <ich.log> <messung.log> <Gegner>: stellt neben jede Explosion, was der Client gerechnet hat und was beim Server ankam. Die letzte Zeile zeigt für den ersten, zweiten und dritten Crystal, um wie viele Ticks die gerechnete Stelle daneben lag."""
import re, sys

ich = open(sys.argv[1], errors='replace').read().split('\n')
ms = open(sys.argv[2]).read().split('\n')
gegner = sys.argv[3]
sek = lambda h, m, s: int(h) * 3600 + int(m) * 60 + int(s)
C = []
runde = 0; first = True
pat = re.compile(r'^\[(\d+):(\d+):(\d+)\].*t(\d+) Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+), Gegner (\S+) (\S+) (\S+), ich (\S+) (\S+) (\S+): (\S+) von ([\d.]+), roh ([\d.]+)')
for z in ich:
    if ' Start nach deinem Schlag' in z or 'Start' in z and 'Auto T-Tap' in z and 'Gegner:' in z:
        k = 0; runde += 1
    m = pat.match(z)
    if m:
        g = m.groups(); k += 1
        C.append(dict(r=runde, k=k, zeit=sek(*g[:3]), t=int(g[3]), ort=(int(g[4]) + .5, int(g[5]) + 1.0, int(g[6]) + .5), er=tuple(map(float, g[7:10])), dmg=float(g[13]), leben=float(g[14]), roh=float(g[15])))
O = {}; E = []; T = []

for z in ms:
    w = z.split()
    if len(w) < 7: continue
    if w[0] == 'ORT' and w[3] == gegner: O[int(w[1])] = tuple(map(float, w[4:7])); continue
    if w[0] == 'SCHADEN' and w[3] == gegner and 'END_CRYSTAL' in z:
        i = w.index('END_CRYSTAL')
        E.append(dict(tick=int(w[1]), ms=int(w[2]), er=tuple(map(float, w[4:7])), leben=float(w[8]), schutz=int(w[10]), vor=float(w[12]), roh=float(w[w.index('roh') + 1]), nach=float(w[w.index('nach') + 1]), ort=tuple(map(float, w[i + 1:i + 4]))))
    if w[0] in ('TOTEM', 'KEINTOTEM') and w[3] == gegner: T.append((w[0], int(w[1])))
j = 0; shifts = {}; weit = []
print('Runde.Nr   gerechnet            Server                Schaden roh  gerechnet/echt  Leben   Schutz  Totem  Versatz')
for c in C:
    # nächstes Ereignis mit demselben Ort und passender Uhrzeit
    best = None
    for i in range(j, len(E)):
        e = E[i]
        s = (e['ms'] // 1000) % 86400
        if abs(s - c['zeit']) <= 2 and all(abs(a - b) < 0.3 for a, b in zip(e['ort'], c['ort'])): best = i; break
    if best is None:
        print(f"{c['r']:2d}.{c['k']}  {c['er']}  kein Schaden beim Server gefunden"); continue
    e = E[best]; j = best + 1
    d = lambda a, b: sum((x - y) ** 2 for x, y in zip(a, b)) ** .5
    # wann war er für den Server am nächsten an der gerechneten Stelle?
    cand = [(round(d(O[t], c['er']), 3), t) for t in range(e['tick'] - 6, e['tick'] + 7) if t in O]
    # Je nachdem, ob sein Schritt schon da war, steht dieselbe Stelle im Tick davor oder danach
    da = min((round(d(O[t], e['er']), 3), t) for t in range(e['tick'] - 1, e['tick'] + 2) if t in O)[1]
    b = min(cand); v = b[1] - da; here = d(e['er'], c['er'])
    tot = any(k == 'TOTEM' and t == e['tick'] for k, t in T)
    shifts.setdefault(c['k'], []).append((v, tot))
    weit.append(here)
    er = '%.2f %.2f %.2f' % c['er']; se = '%.2f %.2f %.2f' % e['er']
    print(f"{c['r']:2d}.{c['k']} @{e['tick']} {er:22s} {se:22s} weg {here:.2f}  roh {c['roh']:5.1f}/{e['roh']:5.1f}  nach {c['dmg']:4.1f}/{e['nach']:4.1f}  Leben {c['leben']:4.1f}/{e['leben']:4.1f}  Schutz {e['schutz']:2d} zuletzt {e['vor']:5.1f} {'POP' if tot else '---'}  passt am besten {v:+d} (Abstand {b[0]:.2f})")
print('Ticks daneben:', {k: sorted(x[0] for x in v) for k, v in shifts.items()})
print('Davon höchstens 5 cm daneben: %d von %d, mit Pop: %d' % (sum(x < 0.05 for x in weit), len(weit), sum(x[1] for v in shifts.values() for x in v)))

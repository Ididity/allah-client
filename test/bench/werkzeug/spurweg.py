import sys
# spurweg.py <lauf> <nr> <von> <bis> : Spur eines Laufs
rows=[]; cur=[]
for l in open(f'@ABLAGE@/bench/{sys.argv[1]}.log',errors='replace'):
    if 'WEGSPUR' in l: cur.append(l.split('WEGSPUR ')[1].rstrip())
    elif '] WEG ' in l:
        rows.append((l.split('] WEG ')[1].split('|')[0],l.strip()[-120:],cur)); cur=[]
step=int(sys.argv[5]) if len(sys.argv)>5 else 1
for i,r,c in rows:
    if i==sys.argv[2]:
        print(i,r)
        for x in c[int(sys.argv[3]):int(sys.argv[4]):step]: print('  ',x[:210])

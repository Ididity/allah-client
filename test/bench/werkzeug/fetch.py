import json,os,sys,urllib.request,concurrent.futures as cf
v=sys.argv[1]; base=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')
m=json.load(open(base+'/manifest.json')); url=[x['url'] for x in m['versions'] if x['id']==v][0]
def get(u): 
    for i in range(4):
        try: return urllib.request.urlopen(u,timeout=60).read()
        except Exception as e: err=e
    raise err
d=json.loads(get(url)); o=f'{base}/mc/{v}'; os.makedirs(o+'/libs',exist_ok=True)
json.dump(d,open(o+'/version.json','w'))
jobs=[(d['downloads']['client']['url'],o+'/client.jar')]
if 'client_mappings' in d['downloads']: jobs.append((d['downloads']['client_mappings']['url'],o+'/client.txt'))
for l in d['libraries']:
    a=l.get('downloads',{}).get('artifact')
    if a and not any(s in l['name'] for s in ('natives-windows','natives-macos')): jobs.append((a['url'],o+'/libs/'+a['path'].split('/')[-1]))
def dl(j):
    if not os.path.exists(j[1]): open(j[1],'wb').write(get(j[0]))
with cf.ThreadPoolExecutor(8) as p: list(p.map(dl,jobs))
print(v,'java',d['javaVersion']['majorVersion'],len(jobs),'mappings' if 'client_mappings' in d['downloads'] else 'unobf')

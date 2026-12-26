# reg.py <repo> [tag] : zeigt Tags oder die Teile eines Modells aus dem Docker-Register (anonym)
import json,sys,urllib.request
def get(u,h={}):
    r=urllib.request.Request(u,headers=h); return urllib.request.urlopen(r,timeout=25).read()
repo=sys.argv[1]
tok=json.loads(get(f'https://auth.docker.io/token?service=registry.docker.io&scope=repository:{repo}:pull'))['token']
H={'Authorization':'Bearer '+tok,'Accept':'application/vnd.oci.image.manifest.v1+json,application/vnd.oci.image.index.v1+json,application/vnd.docker.distribution.manifest.v2+json'}
if len(sys.argv)<3:
    print(' '.join(json.loads(get(f'https://registry-1.docker.io/v2/{repo}/tags/list',H))['tags']))
else:
    for t in sys.argv[2:]:
        m=json.loads(get(f'https://registry-1.docker.io/v2/{repo}/manifests/{t}',H))
        print('==',t,m.get('mediaType'))
        for l in m.get('layers',m.get('manifests',[])): print('  ',l['mediaType'],l['size'],l['digest'],l.get('annotations',{}).get('org.cncf.model.filepath',''))

# frag.py : schickt Fragen an das Modell. Aufruf: frag.py ton <wav> [anweisung] | text <frage>
import sys,json,base64,time,urllib.request
def ask(messages,**k):
    b=dict(messages=messages,stream=False,max_tokens=200,temperature=0.2,cache_prompt=True); b.update(k)
    r=urllib.request.Request('http://127.0.0.1:8099/v1/chat/completions',json.dumps(b).encode(),{'Content-Type':'application/json'})
    t=time.time(); o=json.load(urllib.request.build_opener(urllib.request.ProxyHandler({})).open(r,timeout=300))
    return o['choices'][0]['message']['content'],round(time.time()-t,2),o.get('timings',{})
def ton(f): return {"type":"input_audio","input_audio":{"data":base64.b64encode(open(f,'rb').read()).decode(),"format":"wav"}}
if __name__=='__main__':
    if sys.argv[1]=='ton':
        p=sys.argv[3] if len(sys.argv)>3 else "Transcribe the following speech segment in its original language. Only output the transcription, with no newlines."
        for order in (0,1):
            c=[ton(sys.argv[2]),{"type":"text","text":p}]
            if order: c.reverse()
            a,t,x=ask([{"role":"user","content":c}]); print(order,t,'s',repr(a),x.get('prompt_n'))
    else:
        a,t,x=ask([{"role":"user","content":sys.argv[2]}]); print(t,'s',repr(a),x.get('prompt_n'))

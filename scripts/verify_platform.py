"""End-to-end checks against a running local server; creates disposable test profiles."""
from pathlib import Path
import json,urllib.request,urllib.error,sys,copy,zipfile,io,shutil,time
from build_content import PROBLEMS
from render_content import source
ROOT=Path(__file__).resolve().parents[1]
BASE='http://127.0.0.1:'+ (sys.argv[1] if len(sys.argv)>1 else '8765')
token='';profiles_created=[];checks=[]
def request(path,data=None,method=None,raw=False,headers=None):
    h={'Content-Type':'application/json','X-Practice-Token':token};h.update(headers or {})
    r=urllib.request.Request(BASE+path,data=None if data is None else json.dumps(data).encode(),headers=h,method=method or ('GET' if data is None else 'POST'))
    with urllib.request.urlopen(r,timeout=55) as res:return res.read() if raw else json.load(res)
def check(name,value):
    if not value:raise AssertionError(name)
    checks.append(name);print('PASS '+name,flush=True)
def submit(p,files,mode='all'):
    result=request('/api/run',dict(profile=profiles_created[0],problem=p['id'],files=files,mode=mode))
    payload=json.dumps(result)
    check('No actual-output fields in '+p['id'],not any('"'+k+'"' in payload for k in ['actual','stdout','stderr','exception','stackTrace']))
    return result
def failure_status(result,status):return any(r['status']==status for r in result.get('results',[]))
try:
    token=request('/api/session')['token']
    for name in ['QA temporary A','QA temporary B']:profiles_created.append(request('/api/profiles',{'name':name})['id'])
    check('Eight problem packs',len(request('/api/problems'))==8)
    for p in PROBLEMS:
        metadata=request('/api/problem?id='+p['id']);check(p['id']+' separate Java files',len(metadata['files'])==len(p['classes'])+1 and metadata['files'][-1]['name']=='Tester.java')
        refs={c['name']+'.java':source(c,True) for c in p['classes'] if any(m['task'] for m in c['methods'])}
        result=submit(p,refs);check(p['id']+' reference passes all checks',result['status']=='passed' and len(result['results'])==len(metadata['tests']))
    p=PROBLEMS[0];refs={c['name']+'.java':source(c,True) for c in p['classes'] if any(m['task'] for m in c['methods'])}
    samples=submit(p,refs,'samples');check('Sample selection',samples['status']=='passed' and 0<len(samples['results'])<65)
    request('/api/state',dict(profile=profiles_created[0],problem=p['id'],files=refs),'PUT')
    a=request(f'/api/state?profile={profiles_created[0]}&id={p["id"]}');b=request(f'/api/state?profile={profiles_created[1]}&id={p["id"]}')
    check('Draft persistence and profile isolation',a['files']==refs and not b['history'] and a['files']!=b['files'])
    check('Full submission marks solved',a['solved'])
    archive=request('/api/export',dict(problem=p['id'],files=refs),raw=True)
    with zipfile.ZipFile(io.BytesIO(archive)) as z:check('Export includes exactly class files plus Tester',sorted(n for n in z.namelist() if n.endswith('.java'))==['OfficeForRent.java','ShopForRent.java','Tester.java','WorkspaceRental.java'])
    try:request('/api/run',dict(profile=profiles_created[0],problem=p['id'],mode='all',files={**refs,'Tester.java':'public class Tester {}'}));raise AssertionError('Tester tampering accepted')
    except urllib.error.HTTPError as e:check('Tester replacement rejected',e.code==400)
    try:request('/api/state',dict(profile=profiles_created[0],problem=p['id'],files=refs),'PUT',headers={'X-Practice-Token':'wrong'});raise AssertionError('Token not enforced')
    except urllib.error.HTTPError as e:check('Cross-site write protection',e.code==403)
    bad={**refs,'ShopForRent.java':refs['ShopForRent.java'].replace('private char shopType','public char shopType')}
    r=submit(p,bad);check('Wrong visibility detected structurally',any(t['category']=='structural' and t['status']=='failed' for t in r['results']))
    bad={**refs,'ShopForRent.java':refs['ShopForRent.java'].replace('public class ShopForRent','public class WrongClassName')}
    r=submit(p,bad);check('Compilation errors reported',r['status']=='compile_error' and 'diagnostics' in r)
    marker='PRIVATE_ACTUAL_OUTPUT_928476'
    c=copy.deepcopy(p['classes'][2]);c['methods'][0]['body']=f'System.out.println("{marker}"); throw new RuntimeException("{marker}");'
    r=submit(p,{**refs,'ShopForRent.java':source(c,True)});check('Exception messages and console output withheld',failure_status(r,'runtime_error') and marker not in json.dumps(r))
    c['methods'][0]['body']='while(true) {}';r=submit(p,{**refs,'ShopForRent.java':source(c,True)});check('Infinite loop terminates',failure_status(r,'time_limit') and r['durationMs']<30000)
    c['methods'][0]['body']='System.exit(0); return 0;';r=submit(p,{**refs,'ShopForRent.java':source(c,True)});check('Early JVM exit does not produce false pass',r['status']=='failed' and failure_status(r,'runtime_error'))
    c['methods'][0]['body']='while(true) System.out.println("'+marker*300+'");';r=submit(p,{**refs,'ShopForRent.java':source(c,True)});check('Output flooding terminates without disclosure',r['status']=='failed' and marker not in json.dumps(r) and r['durationMs']<30000)
    # Ensure every required implementation method has behavioral tests that detect a wrong body.
    for p in ([] if '--smoke' in sys.argv else PROBLEMS):
        refs={c['name']+'.java':source(c,True) for c in p['classes'] if any(m['task'] for m in c['methods'])}
        for original in p['classes']:
            for index,m in enumerate(original['methods']):
                if not m['task']:continue
                c=copy.deepcopy(original)
                body={'void':'','boolean':'return false;','int':'return -928476;','float':'return -928476.0f;','double':'return -928476.0;','String':'return "WRONG_ID";'}[m['ret']]
                c['methods'][index]['body']=body;r=submit(p,{**refs,c['name']+'.java':source(c,True)})
                check(p['id']+' detects broken '+c['name']+'.'+m['name'],any(x['category']=='functional' and x['status']=='failed' for x in r['results']))
    print('\nVERIFIED '+str(len(checks))+' platform assertions',flush=True)
    (ROOT/'tmp'/('platform-smoke.json' if '--smoke' in sys.argv else 'platform-verification.json')).write_text(json.dumps({'passed':len(checks),'checks':checks},indent=2))
finally:
    # Remove only profiles created by this test, within this workspace's data folder.
    data=(ROOT/'data').resolve();profile_file=data/'profiles.json'
    if profiles_created and profile_file.exists():
        entries=json.loads(profile_file.read_text());profile_file.write_text(json.dumps([x for x in entries if x['id'] not in profiles_created]))
        for profile_id in profiles_created:
            target=(data/profile_id).resolve()
            if target.parent==data and target.name==profile_id and target.exists():shutil.rmtree(target)

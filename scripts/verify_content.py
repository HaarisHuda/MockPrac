"""Compile every reference and run its actual Tester; no external dependencies."""
from pathlib import Path
import concurrent.futures,json,subprocess,sys
ROOT=Path(__file__).resolve().parents[1]
def verify(p):
    work=ROOT/'tmp'/'verify'/p.name;work.mkdir(parents=True,exist_ok=True)
    cp=subprocess.run(['javac','-encoding','UTF-8','-d',str(work)]+[str(x) for x in p.glob('*.java')],capture_output=True,text=True,timeout=30)
    if cp.returncode:return p.name,'COMPILE ERROR',cp.stderr
    report=work/'report.jsonl'
    run=subprocess.run(['java','-cp',str(work),'Tester','all',str(report)],cwd=p,capture_output=True,text=True,timeout=40)
    rows=[json.loads(x) for x in report.read_text().splitlines()] if report.exists() else []
    meta=json.loads((ROOT/'problems'/p.name/'problem.json').read_text());byid={t['id']:t for t in meta['tests']}
    bad=[dict(test=byid[r['id']]['name'],expected=byid[r['id']]['expected'],status=r['status']) for r in rows if r['status']!='passed']
    if len(rows)!=len(meta['tests']):bad.append({'missing_results':len(meta['tests'])-len(rows),'stderr':run.stderr})
    return p.name,f'{len(rows)-len(bad)}/{len(meta["tests"])}',bad
if __name__=='__main__':
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:results=list(pool.map(verify,sorted((ROOT/'solutions').iterdir())))
    for result in results:print(json.dumps(result))
    sys.exit(1 if any(r[2] for r in results) else 0)

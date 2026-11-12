"""Imported by build_content; keeps generated UI metadata separate from solutions."""
import json,html,re
from pathlib import Path

def esc(s):return html.escape(str(s))
def typ(s):return s.replace('String','java.lang.String')
def args(params):return ', '.join(t+' '+n for t,n in params)
def signature(params):return ','.join(typ(t) for t,n in params)
def j(s):return json.dumps(s,ensure_ascii=True)
def write(path,data):path.parent.mkdir(parents=True,exist_ok=True);path.write_text(data,encoding='utf-8')
def source(c,reference):
    lines=['/** '+c['name']+' — '+('reference implementation' if reference else 'complete the TODO methods')+'. */','public class '+c['name']+(' extends '+c['parent'] if c['parent'] else '')+' {']
    for f in c['fields']:
        lines.append('    '+f['access']+(' static' if f['static'] else '')+' '+f['type']+' '+f['name']+(' = '+f['value'] if f['value'] is not None else '')+';')
    k=c['constructor'];lines += ['','    public '+c['name']+'('+args(k['params'])+') {','        '+k['body'],'    }']
    for m in c['methods']:
        lines.append('')
        if m['override']:lines.append('    @Override')
        lines.append('    public '+('static ' if m['static'] else '')+m['ret']+' '+m['name']+'('+args(m['params'])+') {')
        if m['task'] and not reference:
            lines += ['        // TODO: implement the rules in the problem statement.','        throw new UnsupportedOperationException("TODO: '+m['name']+'");']
        else:lines += ['        '+line for line in m['body'].splitlines()]
        lines.append('    }')
    return '\n'.join(lines+['}',''])

def diagram(p):
    import textwrap
    boxes=[]
    for c in p['classes']:
        fields=[('-' if f['access']=='private' else '+')+' '+f['name']+': '+f['type']+(' {static}' if f['static'] else '') for f in c['fields']]
        methods=['+ '+c['name']+'('+args(c['constructor']['params'])+')']
        methods += ['+ '+m['name']+'('+args(m['params'])+'): '+m['ret']+(' {static}' if m['static'] else '') for m in c['methods']]
        wrap=lambda rows:[line for row in rows for line in textwrap.wrap(row,width=64,subsequent_indent='    ',break_long_words=False,break_on_hyphens=False)]
        fields,methods=wrap(fields),wrap(methods)
        boxes.append(dict(c=c,fields=fields,methods=methods,w=530,h=76+21*(len(fields)+len(methods))))
    if p['id']=='01-workspace':
        rows=[[boxes[0]],[boxes[1],boxes[2]]]
    else:
        rows=[boxes[:2],boxes[2:]]
    y=28
    for row in rows:
        for i,b in enumerate(row):
            b['x']=28+i*650 if len(row)>1 else (353 if p['id']=='01-workspace' else 28)
            b['y']=y
        y+=max(b['h'] for b in row)+150
    width=1236;height=y-105
    out=[f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}" role="img" aria-label="{esc(p["title"])} class diagram">', '<defs><marker id="triangle" viewBox="0 0 14 14" refX="13" refY="7" markerWidth="14" markerHeight="14" markerUnits="userSpaceOnUse" orient="auto"><path d="M1 1 L13 7 L1 13 Z" fill="white" stroke="#526879"/></marker><marker id="diamond" viewBox="0 0 20 12" refX="1" refY="6" markerWidth="20" markerHeight="12" markerUnits="userSpaceOnUse" orient="auto"><path d="M1 6 L10 1 L19 6 L10 11 Z" fill="white" stroke="#526879"/></marker></defs>', '<rect width="100%" height="100%" fill="#f8fafb"/>']
    lookup={b['c']['name']:b for b in boxes}
    for i,(a,b,kind) in enumerate(p['relationships']):
        aa,bb=lookup[a],lookup[b]
        mark='marker-end="url(#triangle)"' if kind=='inheritance' else 'marker-start="url(#diamond)"' if kind=='aggregation' else ''
        if aa['y']==bb['y']:
            sx=aa['x']+aa['w'];tx=bb['x'];yy=aa['y']+min(aa['h'],bb['h'])/2
            path=f'M{sx} {yy} H{tx}'
            lx=(sx+tx)/2;ly=yy-10
        else:
            sx=aa['x']+aa['w']/2;tx=bb['x']+bb['w']/2
            sy=aa['y'];ty=bb['y']+bb['h'];mid=sy-45-i*23
            path=f'M{sx} {sy} V{mid} H{tx} V{ty+2}'
            lx=(sx+tx)/2+(55 if sx==tx else 0);ly=mid-9
        out.append(f'<path d="{path}" fill="none" stroke="#526879" stroke-width="1.7" {mark}/>')
        out.append(f'<text x="{lx}" y="{ly}" text-anchor="middle" font-family="sans-serif" font-size="12" fill="#41586b">{kind}</text>')
    for b in boxes:
        x,y,w,h=b['x'],b['y'],b['w'],b['h'];sep=y+45+len(b['fields'])*21
        out += [f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="white" stroke="#526879" rx="5"/>',f'<path d="M{x} {y+38} H{x+w} M{x} {sep} H{x+w}" stroke="#a6bac6"/>',f'<text x="{x+w/2}" y="{y+25}" text-anchor="middle" font-family="sans-serif" font-weight="700" font-size="16" fill="#173448">{b["c"]["name"]}</text>']
        for i,row in enumerate(b['fields']):out.append(f'<text x="{x+12}" y="{y+58+i*21}" font-family="monospace" font-size="12" fill="#223c50">{esc(row)}</text>')
        for i,row in enumerate(b['methods']):out.append(f'<text x="{x+12}" y="{sep+22+i*21}" font-family="monospace" font-size="12" fill="#223c50">{esc(row)}</text>')
    out.append('</svg>');return ''.join(out)

def statement(p):
    out=['<section><h2>Problem description</h2><p>'+esc(p['story'])+'</p></section>','<section><h2>Class diagram</h2><p>One Java file per class. The supplied Tester.java is the entry point for the custom judge.</p><div class="diagram"><img src="/api/diagram?id='+p['id']+'" alt="'+esc(p['title'])+' class diagram"></div><p class="muted">Open diagram to zoom. + public · − private · hollow triangle: inheritance · hollow diamond: aggregation · line: association.</p><button class="text-button" data-diagram="'+p['id']+'">Open full class diagram ↗</button></section>']
    out+=['<section><h2>Notes and constraints</h2><ul>']
    notes=['Use exactly the class names, fields, constructors, method signatures and access modifiers shown. Do not add instance/static fields or methods to the solution classes. Local variables are allowed.','Keep supplied initial array entries unchanged in source. Update mutable arrays only when the method rules require it.','Follow each method’s specified comparison rules. Do not assume a single global case-sensitivity rule.','Implement only the TODO methods. Supplied methods and constructors are already complete. Each public class belongs in its own matching .java file.','Use primitive return types exactly as shown (for example boolean, not Boolean). Do not print answers; Tester invokes methods and inspects state.','Numeric results are compared with an absolute tolerance of 0.001. Do not add rounding unless explicitly required. Strings, arrays, IDs, counters and structural declarations are checked exactly.','Independent test cases reset all static data. Multi-step cases preserve it between operations. Inputs outside an explicitly stated assumption are not tested.']+p['notes']
    out.extend('<li>'+esc(n)+'</li>' for n in notes);out+=['</ul></section><section><h2>Implementation details</h2><table><thead><tr><th>File</th><th>Status</th></tr></thead><tbody>']
    for c in p['classes']:out.append('<tr><td><code>'+c['name']+'.java</code></td><td>'+('Partially implemented' if any(m['task'] for m in c['methods']) else 'Fully implemented · read-only')+'</td></tr>')
    out+=['<tr><td><code>Tester.java</code></td><td>Supplied custom judge · read-only</td></tr></tbody></table></section>']
    for c in p['classes']:
        out+=['<section><h2>'+c['name']+' class</h2><h3>Attributes and initial values</h3><table><thead><tr><th>Declaration</th><th>Initial value</th></tr></thead><tbody>']
        for f in c['fields']:out.append('<tr><td><code>'+esc(f['access']+(' static ' if f['static'] else ' ')+f['type']+' '+f['name'])+'</code></td><td><code>'+esc(f['value'] if f['value'] is not None else 'Set by constructor, otherwise Java default')+'</code></td></tr>')
        out+=['</tbody></table>']
        arrays=[f for f in c['fields'] if f['static'] and f['type'].endswith('[]')]
        if len(arrays)>1:out+=['<p>The supplied arrays correspond one-to-one by index. For example, index 0 in each array describes the same catalogue entry.</p>']
        if any(f['type']=='String[][]' for f in arrays):out+=['<p>In the supplied 2D array, row 0 contains names and row 1 contains their numeric charges as strings. The two rows correspond by index.</p>']
        out+=['<h3>Constructor: <code>'+c['name']+'('+esc(args(c['constructor']['params']))+')</code></h3><p class="method-status">Supplied</p><ul>']
        out.extend('<li>'+esc(n)+'</li>' for n in c['constructor']['rules']);out+=['</ul>']
        for m in c['methods']:
            out+=['<h3><code>'+esc(m['ret']+' '+m['name']+'('+args(m['params'])+')')+'</code></h3><p class="method-status '+('todo' if m['task'] else '')+'">'+('You implement' if m['task'] else 'Supplied')+'</p><ol>']
            out.extend('<li>'+esc(n)+'</li>' for n in m['rules']);out+=['</ol>']
        out+=['</section>']
    out+=['<section><h2>Worked examples</h2>']
    for i,(input,expected) in enumerate(p['examples'],1):out+=['<div class="example"><h3>Example '+str(i)+'</h3><p><strong>Setup:</strong> '+esc(input)+'</p><p><strong>Expected:</strong> '+esc(expected)+'</p></div>']
    out+=['</section><section><h2>How your solution is tested</h2><p>Run Samples executes selected examples and boundaries. Submit executes all structural and functional cases. Failed cases show the expected return value or expected state only. Missing dependencies are marked Blocked; runtime failures and time limits are separate statuses.</p><p>Tester.java is supplied and visible for local study. It is restored from the problem pack on every judged run. To run an exported solution manually: <code>javac *.java</code>, then <code>java Tester all</code>.</p></section>']
    return ''.join(out)

def generate(root,problems):
    template=(root/'scripts/tester.template').read_text(encoding='utf-8');summaries=[]
    for p in problems:
        checks=[]
        def add(name,expected,code,category='structural',sample=False):
            checks.append(dict(id=('S' if category=='structural' else 'F')+str(1+sum(t['category']==category for t in checks)).zfill(3),category=category,name=name,expected=expected,code=code,sample=sample))
        for c in p['classes']:
            name=c['name'];parent=c['parent'] or 'java.lang.Object'
            add(name+' superclass',name+' extends '+parent,f'eq({j(parent)},type({j(name)}).getSuperclass().getName());',sample=True)
            add(name+' visibility','public class',f'eq(java.lang.reflect.Modifier.PUBLIC,type({j(name)}).getModifiers());')
            for f in c['fields']:
                mods=(1 if f['access']=='public' else 2)+(8 if f['static'] else 0)
                add(name+'.'+f['name'],f['access']+(' static ' if f['static'] else ' ')+f['type']+' '+f['name'],f'fieldCheck({j(name)},{j(f["name"])},{j(typ(f["type"]))},{mods});')
            add(name+' constructor','public '+name+'('+args(c['constructor']['params'])+')',f'constructorCheck({j(name)},{j(signature(c["constructor"]["params"]))});')
            for m in c['methods']:
                add(name+'.'+m['name']+' signature','public '+('static ' if m['static'] else '')+m['ret']+' '+m['name']+'('+args(m['params'])+')',f'methodCheck({j(name)},{j(m["name"])},{j(typ(m["ret"]))},{j(signature(m["params"]))},{9 if m["static"] else 1});')
                for call in m['calls']:add(name+'.'+m['name']+' superclass call','invoke '+call+'(...) in '+m['name'],f'callsCheck({j(name)},{j(m["name"])},{j(call)});')
            add(name+' exact members','Only the declared fields, methods and constructor',f'exactMembers({j(name)},{len(c["fields"])},{len(c["methods"])},1);')
        for t in p['tests']:add(t['name'],t['expected'],t['code'],'functional',t['sample'])
        register='\n'.join('        add('+','.join([j(t['id']),j(t['category']),j(t['name']),j(t['expected']),str(t['sample']).lower()])+', () -> { '+t['code']+' });' for t in checks)
        tester=template.replace('/*__TESTS__*/',register)
        files=[]
        for c in p['classes']:
            starter=source(c,False);ref=source(c,True);editable=any(m['task'] for m in c['methods'])
            files.append(dict(name=c['name']+'.java',editable=editable,content=starter))
            write(root/'problems'/p['id']/'starter'/(c['name']+'.java'),starter)
            write(root/'solutions'/p['id']/(c['name']+'.java'),ref)
        files.append(dict(name='Tester.java',editable=False,content=tester))
        write(root/'problems'/p['id']/'starter'/'Tester.java',tester);write(root/'solutions'/p['id']/'Tester.java',tester)
        public_checks=[{k:v for k,v in t.items() if k!='code'} for t in checks]
        info={k:p[k] for k in ['id','title','subtitle','tags']}
        info.update(dict(number=len(summaries)+1,files=files,statement=statement(p),tests=public_checks,methodCount=sum(m['task'] for c in p['classes'] for m in c['methods'])))
        write(root/'problems'/p['id']/'problem.json',json.dumps(info,indent=2));write(root/'problems'/p['id']/'diagram.svg',diagram(p))
        summary={k:v for k,v in info.items() if k not in ['files','statement','tests']}
        summary.update(structuralCount=sum(t['category']=='structural' for t in checks),functionalCount=sum(t['category']=='functional' for t in checks),fileCount=len(files));summaries.append(summary)
    write(root/'problems'/'index.json',json.dumps(summaries,indent=2));print(json.dumps(summaries,indent=2))

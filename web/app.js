'use strict';
const $=id=>document.getElementById(id);
const escapeHtml=value=>String(value).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const state={token:'',problems:[],profiles:[],profile:localStorage.getItem('practice-profile')||'default',progress:{},topic:'All',problem:null,files:{},activeFile:null,history:[],result:null,resultFilter:'all',running:false,dirty:false};
let saveTimer,toastTimer,saveQueue=Promise.resolve(),navigation=Promise.resolve();
async function api(path,options={}){
  const response=await fetch(path,{...options,headers:{'Content-Type':'application/json','X-Practice-Token':state.token,...options.headers}});
  const data=await response.json();if(!response.ok)throw new Error(data.error||'The request failed.');return data;
}
function toast(message,error=false){clearTimeout(toastTimer);$('toast').textContent=message;$('toast').classList.remove('hidden');$('toast').classList.toggle('error',error);toastTimer=setTimeout(()=>$('toast').classList.add('hidden'),error?6500:3500);}
function statusFor(p){const x=state.progress[p.id];return x?.solved?'solved':x?.attempts||x?.draft?'attempted':'new';}
function renderLibrary(){
  const solved=state.problems.filter(p=>statusFor(p)==='solved').length;
  $('side-count').textContent=`${solved} / 8`;$('solved-count').innerHTML=`${solved}<span> / 8</span>`;
  $('side-progress').style.width=$('library-progress').style.width=`${solved/8*100}%`;
  $('progress-caption').textContent=solved===8?'All eight challenges completed.':solved?`${8-solved} challenges to explore.`:'Your next step starts here.';
  $('problem-nav').innerHTML=state.problems.map(p=>`<a class="problem-nav-link ${state.problem?.id===p.id?'current':''}" href="#problem/${p.id}"><span>${String(p.number).padStart(2,'0')}</span>${escapeHtml(p.title)}${statusFor(p)==='solved'?'<em>✓</em>':''}</a>`).join('');
  const filtered=state.problems.filter(p=>state.topic==='All'||p.tags.includes(state.topic));
  $('problem-count').textContent=`${filtered.length} problems`;
  const icons=['⌂','◈','▤','⌘','↗','▥','◎','⚙'];
  $('problem-cards').innerHTML=filtered.map(p=>{const status=statusFor(p);return `<article class="problem-card"><div class="card-top"><div><span class="problem-icon">${icons[p.number-1]}</span><span class="card-number">PROBLEM ${String(p.number).padStart(2,'0')}</span></div><span class="status-pill ${status}">${status==='solved'?'✓ Solved':status==='attempted'?'In progress':'Not started'}</span></div><h2>${escapeHtml(p.title)}</h2><p>${escapeHtml(p.subtitle)}</p><div class="tags">${p.tags.map(t=>`<span class="tag">${escapeHtml(t)}</span>`).join('')}</div><div class="card-footer"><span>${p.fileCount-1} classes · ${p.methodCount} methods · ${p.structuralCount+p.functionalCount} checks</span><button data-open="${p.id}">${status==='new'?'Start practice':'Continue'} <span>→</span></button></div></article>`;}).join('');
}
async function loadProgress(){state.progress=await api('/api/progress?profile='+encodeURIComponent(state.profile));renderLibrary();}
function renderProfiles(){ $('profile-select').innerHTML=state.profiles.map(p=>`<option value="${p.id}">${escapeHtml(p.name)}</option>`).join('');$('profile-select').value=state.profile; }
function currentFile(){return state.problem?.files.find(f=>f.name===state.activeFile);}
function fileContents(f){return f.editable?state.files[f.name]:f.content;}
function highlight(code){
  const pattern=/\/\*[\s\S]*?\*\/|\/\/[^\n]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b(?:public|private|protected|static|final|class|extends|return|if|else|for|while|switch|case|default|break|new|throw|throws|try|catch|finally|import|void|boolean|int|float|double|char|long|true|false|null|this|super|instanceof|interface)\b|\b\d+(?:\.\d+)?[fLd]?\b|\b[A-Z][A-Za-z0-9_]*\b/g;
  let out='',last=0;for(const m of code.matchAll(pattern)){out+=escapeHtml(code.slice(last,m.index));const token=m[0];const kind=token.startsWith('//')||token.startsWith('/*')?'comment':token[0]==='"'||token[0]==="'"?'string':/^\d/.test(token)?'number':/^[A-Z]/.test(token)?'type':'keyword';out+=`<span class="tok-${kind}">${escapeHtml(token)}</span>`;last=m.index+token.length;}return out+escapeHtml(code.slice(last))+'\n';
}
function syncScroll(){$('highlight').scrollTop=$('editor').scrollTop;$('highlight').scrollLeft=$('editor').scrollLeft;$('line-numbers').scrollTop=$('editor').scrollTop;}
function paintCode(){const code=$('editor').value;$('highlight').innerHTML=highlight(code);$('line-numbers').textContent=Array.from({length:code.split('\n').length+1},(_,i)=>i+1).join('\n');syncScroll();updateCursor();}
function updateCursor(){const before=$('editor').value.slice(0,$('editor').selectionStart),lines=before.split('\n');$('cursor-status').textContent=`Ln ${lines.length}, Col ${lines.at(-1).length+1}`;}
function showFile(name){
  state.activeFile=name;const file=currentFile();if(!file)return;
  $('file-tabs').innerHTML=state.problem.files.map(f=>`<button role="tab" aria-selected="${name===f.name}" class="file-tab ${name===f.name?'active':''}" data-file="${f.name}"><span>${f.editable?'J':'◇'}</span>${f.name}</button>`).join('');
  $('editor').value=fileContents(file);$('editor').readOnly=!file.editable;$('editor').setAttribute('aria-label',`${name}${file.editable?' Java source':' read-only source'}`);
  $('file-mode').textContent=file.name==='Tester.java'?'Supplied judge · read-only':file.editable?'Solution class · edit TODO methods':'Supplied class · read-only';
  $('editor').setSelectionRange(0,0);$('editor').scrollTop=0;$('editor').scrollLeft=0;paintCode();
}
function markDirty(){state.dirty=true;$('save-status').textContent='Unsaved changes';clearTimeout(saveTimer);saveTimer=setTimeout(()=>saveDraft().catch(e=>toast(e.message,true)),700);}
function saveDraft(){
  clearTimeout(saveTimer);if(!state.problem||!state.dirty)return saveQueue;
  const profile=state.profile,id=state.problem.id,files={...state.files};state.dirty=false;$('save-status').textContent='Saving…';
  const task=async()=>{try{await api('/api/state',{method:'PUT',body:JSON.stringify({profile,problem:id,files})});if(state.profile===profile&&state.problem?.id===id&&!state.dirty)$('save-status').textContent='All changes saved';}catch(e){if(state.profile===profile&&state.problem?.id===id){state.dirty=true;$('save-status').textContent='Save failed · retry with Ctrl+S';}throw e;}};
  saveQueue=saveQueue.catch(()=>{}).then(task);return saveQueue;
}
async function navigate(){
  if(state.running){toast('Wait for the current run to finish.');return;}
  await saveDraft();const match=location.hash.match(/^#problem\/(.+)$/);
  if(!match){state.problem=null;$('workspace').classList.add('hidden');$('library').classList.remove('hidden');$('breadcrumb').innerHTML='Workspace <span>/</span> Problem library';await loadProgress();return;}
  const id=match[1];if(!state.problems.some(p=>p.id===id)){location.hash='library';return;}
  $('loading').classList.remove('hidden');$('library').classList.add('hidden');$('workspace').classList.add('hidden');
  try{
    const [p,saved]=await Promise.all([api('/api/problem?id='+encodeURIComponent(id)),api(`/api/state?profile=${encodeURIComponent(state.profile)}&id=${encodeURIComponent(id)}`)]);
    state.problem=p;state.files=saved.files;state.history=saved.history;state.result=saved.history[0]||null;state.dirty=false;state.resultFilter='all';
    $('problem-title').textContent=p.title;$('breadcrumb').innerHTML=`<a href="#library">Problem library</a><span>/</span>${escapeHtml(p.title)}`;
    $('problem-number').textContent=String(p.number).padStart(2,'0')+' / 08';$('file-count').textContent=p.files.length+' files';$('statement').innerHTML=p.statement;$('statement').scrollTop=0;
    $('standalone-diagram').innerHTML=`<img src="/api/diagram?id=${p.id}" alt="${escapeHtml(p.title)} class diagram">`;
    setStatementTab(false);showFile(p.files.find(f=>f.editable).name);$('save-status').textContent='All changes saved';$('history-count').textContent=state.history.length||'';
    $('results-content').classList.remove('hidden');$('toggle-results').textContent='Collapse ↑';$('toggle-results').setAttribute('aria-expanded','true');renderResults();renderLibrary();$('workspace').classList.remove('hidden');
  }finally{$('loading').classList.add('hidden');}
}
function scheduleNavigation(){navigation=navigation.catch(()=>{}).then(navigate).catch(e=>toast(e.message,true));}
function setStatementTab(diagram){$('statement').classList.toggle('hidden',diagram);$('diagram-panel').classList.toggle('hidden',!diagram);$('statement-tab').classList.toggle('active',!diagram);$('diagram-tab').classList.toggle('active',diagram);}
function formatStatus(s){return ({passed:'Passed',failed:'Failed',blocked:'Blocked',runtime_error:'Runtime error',time_limit:'Time limit',output_limit:'Output limit',compile_error:'Compilation error',compile_timeout:'Compilation timed out'})[s]||s;}
function renderResults(){
  const r=state.result;
  if(!r){$('run-meta').textContent='Run your code to see results';$('results-content').innerHTML='<div class="results-empty"><span>⌁</span><div><strong>Ready when you are.</strong><p>Run sample cases or submit for all structural and functional checks.</p></div><span class="shortcut">Ctrl + Enter</span></div>';return;}
  $('run-meta').textContent=`${r.mode==='samples'?'Sample run':'Full submission'} · ${(r.durationMs/1000).toFixed(1)}s · ${new Date(r.time).toLocaleTimeString([],{hour:'2-digit',minute:'2-digit'})}`;
  if(r.status.startsWith('compile')){$('results-content').innerHTML=`<div class="result-summary"><span class="result-total bad">${formatStatus(r.status)}</span></div><pre class="diagnostics">${escapeHtml(r.diagnostics||'Compilation did not finish within the time limit.')}</pre><div class="result-footnote">Fix compilation errors before structural and functional tests can run.</div>`;return;}
  const all=r.results||[],shown=all.filter(x=>state.resultFilter==='all'||state.resultFilter==='failures'&&x.status!=='passed'||x.category===state.resultFilter);
  const passed=all.filter(x=>x.status==='passed').length;
  const summary=`<div class="result-summary"><span class="result-total ${r.status==='passed'?'good':'bad'}">${r.status==='passed'?'✓':'◌'} ${passed} of ${all.length} checks passed${r.status==='passed'&&r.mode==='all'?' · Problem solved':''}</span><span class="score-badge">Structural <strong>${r.structural?.passed||0} / ${r.structural?.total||0}</strong></span><span class="score-badge">Functional <strong>${r.functional?.passed||0} / ${r.functional?.total||0}</strong></span></div>`;
  const filters='<div class="results-filter">'+[['all','All checks'],['failures','Needs attention'],['structural','Structural'],['functional','Functional']].map(([key,label])=>`<button class="chip ${state.resultFilter===key?'active':''}" data-result-filter="${key}">${label}</button>`).join('')+'</div>';
  $('results-content').innerHTML=summary+filters+'<div class="result-list">'+(shown.length?shown.map(t=>`<div class="result-row ${t.status==='passed'?'pass':t.status==='blocked'?'blocked':'fail'}"><span class="result-icon">${t.status==='passed'?'✓':t.status==='blocked'?'−':'×'}</span><div><div class="result-name">${escapeHtml(t.name)}</div><div class="result-category">${t.id} · ${t.category}</div>${t.status!=='passed'?`<div class="expected"><strong>Expected:</strong> ${escapeHtml(t.expected)}</div>`:''}${['blocked','runtime_error','time_limit','output_limit'].includes(t.status)?`<div class="result-reason">${{blocked:'A required class or method is missing, or an earlier execution limit prevented this check.',runtime_error:'Execution could not complete this check. Exception details and program output are withheld.',time_limit:'Execution exceeded the time limit. Remaining checks may be blocked.',output_limit:'Program output exceeded the limit. Output is withheld.'}[t.status]}</div>`:''}</div><span class="result-status">${formatStatus(t.status)}</span></div>`).join(''):'<div class="results-empty"><strong>No checks in this filter.</strong></div>')+'</div><div class="result-footnote">Expected values only. Program output, actual values, and exception messages are never included in judged results.</div>';
}
async function run(mode){
  if(state.running||!state.problem)return;
  try{
    await saveDraft();state.running=true;const submittedFiles={...state.files};
    for(const id of ['samples-button','submit-button','profile-select','reset-button','upload-button','history-button'])$(id).disabled=true;
    $('run-hint').innerHTML='<span class="running-spinner"></span> Running Tester.java…';$('run-meta').textContent='Compiling Java files and running checks…';
    $('results-content').classList.remove('hidden');$('results-content').innerHTML='<div class="results-empty"><span class="running-spinner"></span><div><strong>Testing your implementation.</strong><p>Compiling each class, checking its structure, and running Tester.java.</p></div></div>';
    const result=await api('/api/run',{method:'POST',body:JSON.stringify({profile:state.profile,problem:state.problem.id,mode,files:submittedFiles})});
    state.result=result;state.resultFilter=result.status==='passed'?'all':'failures';state.history.unshift({...result,files:submittedFiles});state.history=state.history.slice(0,30);$('history-count').textContent=state.history.length;renderResults();await loadProgress();
    if(mode==='all'&&result.status==='passed')toast('All checks passed. Problem solved!');
  }catch(e){toast(e.message,true);renderResults();}
  finally{state.running=false;for(const id of ['samples-button','submit-button','profile-select','reset-button','upload-button','history-button'])$(id).disabled=false;$('run-hint').textContent='Tester.java runs your solution';const target=location.hash.match(/^#problem\/(.+)$/)?.[1];if(target!==state.problem?.id)scheduleNavigation();}
}
function modal(title,html){$('modal-title').textContent=title;$('modal-body').innerHTML=html;$('modal').showModal();}
function showHistory(){
  modal('Submission history',state.history.length?`<p>The most recent 30 runs are saved for this profile and problem. Restoring code replaces your current draft.</p>${state.history.map((r,i)=>`<div class="history-entry"><header><strong>${r.mode==='all'?'Submission':'Sample run'} · ${formatStatus(r.status)}</strong><small>${new Date(r.time).toLocaleString()}</small></header><small>${r.structural?`Structural ${r.structural.passed}/${r.structural.total} · Functional ${r.functional.passed}/${r.functional.total}`:'Tests not run'}</small><div class="modal-actions"><button class="button secondary" data-view-history="${i}">View results</button><button class="button secondary" data-restore-history="${i}">Restore code</button></div></div>`).join('')}`:'<p>No runs yet. Your first sample run or submission will appear here.</p>');
}
function confirmAction(title,message,action){modal(title,`<p>${escapeHtml(message)}</p><div class="modal-actions"><button id="cancel-action" class="button secondary">Cancel</button><button id="confirm-action" class="button primary">Confirm</button></div>`);$('cancel-action').onclick=()=>$('modal').close();$('confirm-action').onclick=async()=>{$('modal').close();await action();};}
async function download(){
  try{const response=await fetch('/api/export',{method:'POST',headers:{'Content-Type':'application/json','X-Practice-Token':state.token},body:JSON.stringify({problem:state.problem.id,files:state.files})});if(!response.ok)throw new Error((await response.json()).error);const blob=await response.blob(),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=state.problem.id+'.zip';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}catch(e){toast(e.message,true);}
}
$('editor').addEventListener('input',()=>{if(!currentFile()?.editable)return;state.files[state.activeFile]=$('editor').value;paintCode();markDirty();});
$('editor').addEventListener('scroll',syncScroll);$('editor').addEventListener('click',updateCursor);$('editor').addEventListener('keyup',updateCursor);
$('editor').addEventListener('keydown',event=>{if(event.key==='Tab'&&!event.ctrlKey&&!event.metaKey&&currentFile()?.editable){event.preventDefault();const e=event.target;e.setRangeText('    ',e.selectionStart,e.selectionEnd,'end');e.dispatchEvent(new Event('input'));}if(event.key==='Enter'&&!event.ctrlKey&&!event.metaKey&&currentFile()?.editable){event.preventDefault();const e=event.target,before=e.value.slice(0,e.selectionStart),line=before.split('\n').at(-1),indent=(line.match(/^\s*/)||[''])[0]+(line.trimEnd().endsWith('{')?'    ':'');e.setRangeText('\n'+indent,e.selectionStart,e.selectionEnd,'end');e.dispatchEvent(new Event('input'));}});
document.addEventListener('keydown',event=>{if((event.ctrlKey||event.metaKey)&&event.key.toLowerCase()==='s'){event.preventDefault();saveDraft().then(()=>toast('Draft saved.')).catch(e=>toast(e.message,true));}if((event.ctrlKey||event.metaKey)&&event.key==='Enter'&&!$('modal').open){event.preventDefault();run('samples');}});
document.addEventListener('click',event=>{
  const button=event.target.closest('button');if(!button)return;
  if(button.dataset.open)location.hash='problem/'+button.dataset.open;
  if(button.dataset.file)showFile(button.dataset.file);
  if(button.dataset.topic){state.topic=button.dataset.topic;for(const b of $('topic-filters').children)b.classList.toggle('active',b===button);renderLibrary();}
  if(button.dataset.resultFilter){state.resultFilter=button.dataset.resultFilter;renderResults();}
  if(button.dataset.diagram)window.open('/api/diagram?id='+button.dataset.diagram,'_blank','noopener');
  if(button.dataset.viewHistory!==undefined){state.result=state.history[Number(button.dataset.viewHistory)];state.resultFilter='all';renderResults();$('modal').close();$('results-panel').scrollIntoView({behavior:'smooth',block:'start'});}
  if(button.dataset.restoreHistory!==undefined){const attempt=state.history[Number(button.dataset.restoreHistory)];$('modal').close();confirmAction('Restore this attempt?','Your current draft will be replaced with the code from this saved attempt.',async()=>{state.files={...attempt.files};showFile(state.activeFile);markDirty();await saveDraft();toast('Previous code restored.');});}
});
$('samples-button').onclick=()=>run('samples');$('submit-button').onclick=()=>run('all');$('back-button').onclick=()=>location.hash='library';$('history-button').onclick=showHistory;$('download-button').onclick=download;
$('statement-tab').onclick=()=>setStatementTab(false);$('diagram-tab').onclick=()=>setStatementTab(true);$('open-diagram').onclick=()=>window.open('/api/diagram?id='+state.problem.id,'_blank','noopener');
$('close-modal').onclick=()=>$('modal').close();$('modal').addEventListener('click',e=>{if(e.target===$('modal')){const r=$('modal').getBoundingClientRect();if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom)$('modal').close();}});
$('reset-button').onclick=()=>confirmAction('Reset this problem?','All editable files will return to the starter code. Saved submission history will remain available.',async()=>{state.files=Object.fromEntries(state.problem.files.filter(f=>f.editable).map(f=>[f.name,f.content]));showFile(state.activeFile);markDirty();await saveDraft();toast('Starter code restored.');});
$('upload-button').onclick=()=>$('file-upload').click();$('file-upload').onchange=async event=>{try{const files=[...event.target.files],edits={};for(const f of files){if(!state.problem.files.some(x=>x.name===f.name&&x.editable))throw new Error(`${f.name} is not an editable class for this problem. Upload solution files only.`);if(f.size>100000)throw new Error('Each file must be at most 100 KB.');edits[f.name]=await f.text();}Object.assign(state.files,edits);showFile(Object.keys(edits)[0]||state.activeFile);markDirty();await saveDraft();toast(`${files.length} Java file${files.length===1?'':'s'} loaded.`);}catch(e){toast(e.message,true);}finally{event.target.value='';}};
$('toggle-results').onclick=()=>{const collapsed=$('results-content').classList.toggle('hidden');$('toggle-results').textContent=collapsed?'Expand ↓':'Collapse ↑';$('toggle-results').setAttribute('aria-expanded',String(!collapsed));};
$('profile-select').onchange=async event=>{const next=event.target.value;try{await saveDraft();state.profile=next;localStorage.setItem('practice-profile',next);await loadProgress();scheduleNavigation();}catch(e){event.target.value=state.profile;toast(e.message,true);}};
$('add-profile').onclick=()=>{if(state.running)return;modal('Create a local profile','<p>Keep your drafts and submissions separate on this computer. No account or password is needed.</p><form id="profile-form"><label for="profile-name">Profile name</label><input id="profile-name" maxlength="40" required placeholder="Your name" autofocus><div class="modal-actions"><button class="button primary" type="submit">Create profile</button></div></form>');$('profile-form').onsubmit=async e=>{e.preventDefault();try{await saveDraft();const p=await api('/api/profiles',{method:'POST',body:JSON.stringify({name:$('profile-name').value})});state.profiles.push(p);state.profile=p.id;localStorage.setItem('practice-profile',p.id);renderProfiles();$('modal').close();await loadProgress();scheduleNavigation();}catch(error){toast(error.message,true);}};};
$('help-button').onclick=()=>modal('Your local practice lab','<p><strong>Run it:</strong> Install JDK 17 or newer, then run <code>start.bat</code> on Windows or <code>sh start.sh</code> on macOS/Linux. Open the localhost address shown in the terminal. Everything runs offline.</p><div class="help-grid"><div><code>Ctrl / ⌘ + Enter</code><p>Run sample tests.</p></div><div><code>Ctrl / ⌘ + S</code><p>Save your draft now.</p></div><div><code>Tab</code><p>Insert four spaces.</p></div><div><code>Download files</code><p>Export all class files and Tester.java.</p></div></div><p>Files autosave after edits. Choose another profile to keep separate progress. Submission history stores the latest 30 runs per problem.</p><p><strong>Tester.java:</strong> The supplied tester compiles with your class files and invokes their methods. It is read-only during judged runs. Failed checks report expected values only.</p><p><strong>Local practice:</strong> Submitted Java runs in separate processes with time limits. This is for your own trusted practice code; it is not a sandbox for public submissions.</p>');
let dragging=false;$('splitter').addEventListener('pointerdown',e=>{dragging=true;$('splitter').setPointerCapture(e.pointerId);document.body.classList.add('resizing');});$('splitter').addEventListener('pointermove',e=>{if(!dragging)return;const rect=$('work-grid').getBoundingClientRect(),percentage=Math.max(30,Math.min(65,(e.clientX-rect.left)/rect.width*100));$('work-grid').style.gridTemplateColumns=`minmax(270px,${percentage}fr) 9px minmax(290px,${100-percentage}fr)`;});$('splitter').addEventListener('pointerup',()=>{dragging=false;document.body.classList.remove('resizing');});$('splitter').addEventListener('keydown',e=>{if(['ArrowLeft','ArrowRight'].includes(e.key)){e.preventDefault();const rect=$('work-grid').getBoundingClientRect(),left=$('splitter').getBoundingClientRect().left-rect.left,pct=Math.max(30,Math.min(65,left/rect.width*100+(e.key==='ArrowRight'?3:-3)));$('work-grid').style.gridTemplateColumns=`${pct}fr 9px ${100-pct}fr`;}});
window.addEventListener('hashchange',scheduleNavigation);window.addEventListener('beforeunload',e=>{if(state.dirty||$('save-status').textContent==='Saving…'){e.preventDefault();e.returnValue='';}});
(async()=>{try{
  const session=await api('/api/session');state.token=session.token;
  if(session.account){
    state.profile=session.account.id;
    document.querySelector('.profile-control').classList.add('hidden');
    $('account-form').classList.remove('hidden');$('account-name').textContent=session.account.name;
    $('server-label').textContent='GitHub workspace';$('help-button').classList.add('hidden');
    $('account-form').onsubmit=async event=>{event.preventDefault();try{await saveDraft();$('account-form').submit();}catch(e){toast(e.message,true);}};
  }
  $('java-version').textContent='Java '+session.java.split('.')[0];
  [state.problems,state.profiles]=await Promise.all([api('/api/problems'),api('/api/profiles')]);
  if(!state.profiles.some(p=>p.id===state.profile))state.profile=state.profiles[0].id;
  renderProfiles();await loadProgress();await navigate();
}catch(e){toast(e.message,true);$('problem-cards').innerHTML='<p>Could not open the workspace. Reload this page to reconnect.</p>';}})();

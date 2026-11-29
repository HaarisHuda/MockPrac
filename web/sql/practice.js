'use strict';
const $ = id => document.getElementById(id);
const content = $('content');
$('java-link').hidden = !/^\/sql\/(index\.html)?$/.test(location.pathname);
const hosted = document.body.dataset.hosted === 'true';
let profile = hosted ? null : localStorage.getItem('practice-profile') || 'default';
let csrf, accountData={}, writing=false, syncTimer, syncError='';
const pending=new Map();
const esc = v => String(v).replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const duration = 2 * 60 * 60 * 1000;
let papers, paper, index, mode, attempt, storageKey, worker, timeout;
let tab = 'statement';

function key(p,m) { return hosted?p.id+'-'+m:'sql-practice-v1/'+profile+'/'+p.id+'/'+m; }
function read(k) { return hosted?accountData[k]?.attempt:JSON.parse(localStorage.getItem(k)||'null'); }
function save() {
  if(!hosted){localStorage.setItem(storageKey,JSON.stringify(attempt));return;}
  const record=accountData[storageKey]??={version:0};
  record.attempt=attempt;pending.set(storageKey,JSON.stringify(attempt));
  clearTimeout(syncTimer);syncTimer=setTimeout(flush,250);saveStatus();
}
function saveStatus(){
  const el=$('sql-save');
  if(el)el.textContent=syncError || (writing||pending.size?'Saving…':'Saved to your account');
  if(hosted){$('sync-error').textContent=syncError;$('sync-error').hidden=!syncError;}
}
async function flush(){
  if(writing||syncError)return;
  writing=true;
  try{
    while(pending.size){
      const [slot,snapshot]=pending.entries().next().value;
      const r=await fetch('/api/sql?slot='+encodeURIComponent(slot),{method:'PUT',
        headers:{'Content-Type':'application/json','X-Practice-Token':csrf},
        body:JSON.stringify({version:accountData[slot].version,attempt:JSON.parse(snapshot)})});
      if(!r.ok)throw Error(r.status===409?'Another tab saved this attempt. Copy your query and reload.':'Save failed. Copy your query and reload to reconnect.');
      accountData[slot].version=(await r.json()).version;
      if(pending.get(slot)===snapshot)pending.delete(slot);
    }
  }catch(e){syncError=e.message;}finally{writing=false;saveStatus();}
}
window.addEventListener('beforeunload',e=>{if(hosted&&(writing||pending.size)){e.preventDefault();e.returnValue='';}});
function fresh() { return {answers:{},results:{},deadline:mode==='set'?Date.now()+duration:null,ended:false}; }
function stopWorker() { clearTimeout(timeout); if(worker) worker.terminate(); worker=null; }
function table(columns,rows) {
  const header = columns.map(c=>`<th scope="col">${esc(c)}</th>`).join('');
  const body = rows.map(row=>'<tr>'+row.map(v=>`<td>${esc(v)}</td>`).join('')+'</tr>').join('');
  return `<div class="sql-table"><table><thead><tr>${header}</tr></thead><tbody>${body}</tbody></table>${rows.length?'':'<small>0 rows</small>'}</div>`;
}
function button(action,label,style='button secondary') {
  return `<button type="button" class="${style}" data-action="${action}">${esc(label)}</button>`;
}
function solved(saved,i) {
  // Earlier submissions keep the score earned on the suite available at submission.
  const checks=saved?.results?.[i]?.checks;
  return Boolean(checks?.length && checks.every(Boolean));
}
function score() {return paper.questions.reduce((n,q,i)=>n+(solved(attempt,i)?q.marks:0),0);}
function solvedCount(p) {
  const practice=read(key(p,'practice')), timed=read(key(p,'set'));
  return p.questions.filter((_,i)=>solved(practice,i)||solved(timed,i)).length;
}
function sidebar() {
  const done=papers.reduce((n,p)=>n+solvedCount(p),0);
  $('side-count').textContent=`${done} / 24`;
  $('side-progress').style.width=100*done/24+'%';
  $('nav-label').textContent=paper?paper.title.toUpperCase():'PRACTICE SETS';
  $('breadcrumb').textContent=paper?'SQL library / '+paper.title:'Workspace / SQL library';
  $('problem-nav').innerHTML=paper?paper.questions.map((q,i)=>
    `<a class="problem-nav-link ${index===i?'current':''}" href="#${mode}/${paper.id}/${i}"><span>${i+1}</span>${esc(q.title)}${solved(attempt,i)?'<em>✓</em>':''}</a>`).join(''):
    papers.map((p,i)=>`<a class="problem-nav-link" href="#practice/${p.id}/0"><span>0${i+1}</span>${esc(p.title)}</a>`).join('');
  return done;
}
function library() {
  stopWorker(); paper=null;
  const done=sidebar();
  content.className='library';
  const cards=papers.map((p,i)=>{
    const saved=read(key(p,'set')), closed=saved&&(saved.ended||saved.deadline<=Date.now());
    const label=!saved?'Start two-hour set':closed?'Review set':'Resume timed set';
    return `<article class="problem-card"><div class="card-top"><div><span class="problem-icon" aria-hidden="true">▤</span><span class="card-number">SET 0${i+1}</span></div><span class="status-pill">${solvedCount(p)} / 8 solved</span></div>
      <h2>${esc(p.title)}</h2><p>${esc(p.story)}</p><div class="tags"><span class="tag">SQLite</span><span class="tag">4 tables</span><span class="tag">20 marks</span></div>
      <details class="sql-questions"><summary>Practice individual questions</summary><ol>${p.questions.map((q,j)=>`<li><a data-action="practice/${p.id}/${j}" href="#practice/${p.id}/${j}">${esc(q.title)} · ${q.marks} marks</a></li>`).join('')}</ol></details>
      <div class="card-footer"><span>8 questions · 2 hours</span>${button('set/'+p.id,label+' →','text-button')}</div></article>`;
  }).join('');
  content.innerHTML=`<div class="library-heading"><div><div class="eyebrow">FA1 · SQL PRACTICE</div><h1>SQL practice sets</h1><p>Start a two-hour paper or choose an individual question for untimed practice.</p></div>
    <div class="progress-card"><strong>${done}<span> / 24</span></strong><span>questions solved</span></div></div><div class="problem-cards">${cards}</div>`;
}
function open(p,m,i) {
  stopWorker(); paper=p;mode=m;index=i;tab='statement';storageKey=key(p,m);const saved=read(storageKey);attempt=saved||fresh();
  if(mode==='set' && !attempt.ended && Date.now()>=attempt.deadline){attempt.ended=true;save();}
  else if(!saved)save();
  render();
}
function schema() {
  return paper.tables.map((name,i)=>`<section><h2>${esc(name)}</h2>${table(['Column','Type and constraints','Description'],paper.structure[i])}<p><code>${esc(paper.keys[i].join(' · '))}</code></p></section>`).join('');
}
function statement(q) {
  return `<h2>${esc(q.title)}</h2><p>${esc(paper.story)}</p><p>${esc(q.prompt)}</p><p>Return the columns in the displayed order. ${q.ordered?'Row order is graded.':'Any row order is accepted.'}</p><h3>Sample cases</h3>`+
    paper.fixtures.map((data,i)=>`<details class="sql-sample" ${i?'':'open'}><summary>Sample ${i+1}</summary><details><summary>Input tables</summary>${data.map((rows,j)=>`<h3>${esc(paper.tables[j])}</h3>${table(paper.structure[j].map(c=>c[0]),rows)}`).join('')}</details><h3>Expected output</h3>${table(q.columns,q.expected[i])}</details>`).join('');
}
function showTab() {
  $('statement').innerHTML=tab==='schema'?schema():statement(paper.questions[index]);
  content.querySelectorAll('.panel-tab').forEach(b=>{b.classList.toggle('active',b.dataset.action===tab);b.setAttribute('aria-pressed',b.dataset.action===tab);});
}
function feedback(q,r) {
  if(!r) return '<div class="results-empty"><span>⌁</span><div><strong>Ready to test your query.</strong><p>Run the samples or submit for the sample and hidden checks.</p></div><span class="shortcut">Ctrl + Enter</span></div>';
  if(r.error) return `<p class="diagnostics">${esc(r.error)}</p>`;
  const checks=r.checks, passed=checks.filter(Boolean).length;
  const legacy=!r.mode;
  const rows=checks.map((ok,i)=>{
    const name=legacy?['Sample data','Alternate data'][i]:i<paper.fixtures.length?'Sample '+(i+1):'Hidden test '+(i-paper.fixtures.length+1);
    const expected=r.failures?.[i]??(i===0?q.expected[0]:null);
    return `<div class="result-row ${ok?'pass':'fail'}"><span class="result-icon">${ok?'✓':'×'}</span><div><strong class="result-name">${esc(name)}</strong>${!ok&&expected?`<div class="expected sql-table">Expected output${table(q.columns,expected)}</div>`:''}</div><span class="result-status">${ok?'Passed':'Failed'}</span></div>`;
  }).join('');
  const earlierSuite=legacy||(r.mode==='all'&&checks.length!==paper.fixtures.length+q.hiddenCount);
  const label=earlierSuite?'Previous submission':r.mode==='samples'?'Sample run':'Full submission';
  return `<div class="result-summary"><strong class="result-total ${passed===checks.length?'good':'bad'}">${label} · ${passed} / ${checks.length} passed</strong></div>${r.message?`<p class="diagnostics">${esc(r.message)}</p>`:''}<div class="result-list">${rows}</div>`;
}
function latest() {return attempt.lastRun?.[index]==='samples'?attempt.samples?.[index]:attempt.results[index];}
function barText() {return mode==='set'?`${attempt.ended?'Completed set':'Timed set'} · ${score()} / 20 marks`:'Individual practice · Untimed';}
function render() {
  const q=paper.questions[index], locked=attempt.ended;
  sidebar();content.className='workspace';
  content.innerHTML=`<div class="workspace-heading"><div>${button('library','← All SQL sets','text-button')}<h1>${esc(paper.title)}</h1><p id="attempt-summary" class="sql-meta">${barText()}</p></div><div class="workspace-actions">${mode==='set'?(locked?button('again','Start a new attempt'):'<span class="sql-timer" id="timer"></span>'+button('finish','Finish set')):''}</div></div>
    <nav aria-label="Questions" class="sql-question-nav">${paper.questions.map((_,i)=>`<a class="chip" href="#${mode}/${paper.id}/${i}" ${i===index?'aria-current="page"':''}>Q${i+1}${solved(attempt,i)?' ✓':''}</a>`).join('')}</nav>
    <div class="work-grid"><section class="statement-panel"><div class="panel-tabs">${button('statement','Problem statement','panel-tab')}${button('schema','Table schema','panel-tab')}<span>${q.marks} marks</span></div><article id="statement" class="statement"></article></section>
    <div class="splitter" id="splitter" role="separator" aria-label="Resize statement and editor" aria-orientation="vertical" tabindex="0"></div><section class="coding-panel"><div class="editor-heading"><div><span class="java-badge">SQL</span> SQLite</div></div><div class="file-tabs"><span class="file-tab active">query.sql</span></div><div class="file-info"><span>${locked?'Read-only review':'Query editor'}</span><span id="sql-save">Draft saved locally</span></div>
    <div class="code-editor"><div id="line-numbers" class="line-numbers" aria-hidden="true"></div><div class="code-surface"><pre id="highlight" class="code-highlight" aria-hidden="true"></pre><textarea id="query" aria-label="SQL query" wrap="off" spellcheck="false" autocapitalize="off" ${locked?'readonly':''}></textarea></div></div>
    <div class="editor-footer"><span id="cursor"></span><span>UTF-8 · 4 spaces</span></div>
    ${locked?'':`<div class="run-bar"><span>Full submissions earn marks</span>${button('samples','▷ Run Samples')}${button('submit','Submit solution →','button primary')}</div>`}</section></div>
    <section class="results-panel"><div class="results-heading"><h2>Test results</h2><span class="muted">${paper.fixtures.length} samples · ${q.hiddenCount} hidden tests</span></div><div id="feedback" role="status">${feedback(q,latest())}</div></section>`;
  $('query').value=attempt.answers[index]||'';
  showTab();paintEditor();tick();if(hosted)saveStatus();
}
function paintEditor() {
  const editor=$('query'), lines=editor.value.split('\n');
  $('line-numbers').textContent=lines.map((_,i)=>i+1).join('\n');
  const tokens=/--[^\n]*|\/\*[\s\S]*?(?:\*\/|$)|'(?:''|[^'])*'|\b(?:SELECT|WITH|DISTINCT|FROM|AS|WHERE|JOIN|LEFT|INNER|OUTER|ON|USING|AND|OR|NOT|IN|IS|NULL|CASE|WHEN|THEN|ELSE|END|GROUP|BY|HAVING|ORDER|ASC|DESC|LIMIT|EXISTS|LIKE|UNION|ALL|OVER|PARTITION|BETWEEN|CAST)\b|\b\d+(?:\.\d+)?\b/gi;
  let html='', pos=0;
  for(const match of editor.value.matchAll(tokens)){
    const word=match[0], kind=word.startsWith('--')||word.startsWith('/*')?'comment':word.startsWith("'")?'string':/^\d/.test(word)?'number':'keyword';
    html+=esc(editor.value.slice(pos,match.index))+'<span class="tok-'+kind+'">'+esc(word)+'</span>';
    pos=match.index+word.length;
  }
  $('highlight').innerHTML=html+esc(editor.value.slice(pos))+'\n';
  syncScroll();updateCursor();
}
function syncScroll(){
  const editor=$('query');
  $('line-numbers').scrollTop=editor.scrollTop;
  $('highlight').scrollTop=editor.scrollTop;
  $('highlight').scrollLeft=editor.scrollLeft;
}
function updateCursor(){
  const editor=$('query');
  const before=editor.value.slice(0,editor.selectionStart).split('\n');
  $('cursor').textContent=`Ln ${before.length}, Col ${before.at(-1).length+1}`;
}
function expire() {
  if(mode!=='set'||attempt.ended||Date.now()<attempt.deadline)return false;
  stopWorker();attempt.ended=true;save();render();return true;
}
function tick() {
  if(!paper||mode!=='set'||attempt.ended||expire())return;
  const seconds=Math.ceil((attempt.deadline-Date.now())/1000);
  $('timer').textContent=[Math.floor(seconds/3600),Math.floor(seconds/60)%60,seconds%60].map(n=>String(n).padStart(2,'0')).join(':');
}
function run(runMode) {
  if(worker||attempt.ended||expire())return;
  const query=attempt.answers[index]||'';
  if(!query.trim()){$('feedback').textContent='Enter a query first.';return;}
  const job=new Worker('judge.js'); worker=job;
  content.querySelectorAll('.run-bar button').forEach(b=>b.disabled=true);
  $('feedback').textContent=runMode==='samples'?'Running sample tests…':'Running sample and hidden tests…';
  const complete=r=>{
    if(worker!==job)return;
    stopWorker();if(expire())return;
    const results=runMode==='all'?attempt.results:(attempt.samples??={});
    results[index]={...r,mode:runMode}; (attempt.lastRun??={})[index]=runMode;
    save();render();
  };
  job.onmessage=e=>complete(e.data);
  job.onerror=()=>complete({error:'The SQL engine could not complete this check.'});
  timeout=setTimeout(()=>complete({error:'The query exceeded the five-second time limit.'}),5000);
  job.postMessage({paper,index,query,mode:runMode});
}
content.addEventListener('input',e=>{
  if(e.target.id!=='query'||attempt.ended||expire())return;
  stopWorker();attempt.answers[index]=e.target.value;
  delete attempt.results[index]; if(attempt.samples)delete attempt.samples[index];
  save(); paintEditor(); sidebar();
  $('attempt-summary').textContent=barText();
  content.querySelector('[aria-current="page"]').textContent='Q'+(index+1);
  $('feedback').innerHTML=feedback(paper.questions[index],null);
  content.querySelectorAll('.run-bar button').forEach(b=>b.disabled=false);
});
content.addEventListener('scroll',e=>{if(e.target.id==='query')syncScroll();},true);
document.addEventListener('selectionchange',()=>{if(paper&&document.activeElement===$('query'))updateCursor();});
function resize(splitter, x) {
  const grid=splitter.parentElement, bounds=grid.getBoundingClientRect();
  const percent=Math.max(30,Math.min(65,100*(x-bounds.left)/bounds.width));
  grid.style.gridTemplateColumns='minmax(270px,'+percent+'fr) 9px minmax(290px,'+(100-percent)+'fr)';
}
content.addEventListener('pointerdown',e=>{
  if(e.target.id==='splitter'){e.target.setPointerCapture(e.pointerId);e.preventDefault();}
});
content.addEventListener('pointermove',e=>{
  if(e.target.id==='splitter'&&e.target.hasPointerCapture(e.pointerId))resize(e.target,e.clientX);
});
content.addEventListener('keydown',e=>{
  if(e.target.id==='splitter'&&['ArrowLeft','ArrowRight'].includes(e.key)){
    e.preventDefault();resize(e.target,e.target.getBoundingClientRect().left+(e.key==='ArrowRight'?24:-24));return;
  }
  if(e.target.id!=='query'||attempt.ended)return;
  if(e.key==='Enter'&&(e.ctrlKey||e.metaKey)){e.preventDefault();run('samples');}
  if(e.key==='Tab'&&!e.shiftKey){e.preventDefault();e.target.setRangeText('    ',e.target.selectionStart,e.target.selectionEnd,'end');e.target.dispatchEvent(new Event('input',{bubbles:true}));}
});
content.addEventListener('click',e=>{
  const action=e.target.closest('[data-action]')?.dataset.action;
  if(!action)return;
  const [cmd,id]=action.split('/');
  if(cmd==='library'){location.hash='';return;}
  if(cmd==='set'){location.hash='set/'+id+'/0';return;}
  if(cmd==='schema'||cmd==='statement'){tab=cmd;showTab();return;}
  if(cmd==='samples'||cmd==='submit'){run(cmd==='samples'?'samples':'all');return;}
  if(cmd==='finish'&&!expire()&&confirm('Finish this set with your current submission scores?')){
    stopWorker();attempt.ended=true;save();render();
  }
  if(cmd==='again'&&confirm('Replace this completed set with a fresh two-hour attempt?')){
    attempt=fresh();save();index=0;location.hash='set/'+paper.id+'/0';render();
  }
});
function route() {
  const [m,id,i]=location.hash.slice(1).split('/'), p=papers.find(p=>p.id===id);
  if(!p||!['set','practice'].includes(m)||!/^\d$/.test(i)||Number(i)>=p.questions.length){library();return;}
  open(p,m,Number(i));
}
window.addEventListener('hashchange',()=>{if(papers)route();});
window.addEventListener('storage',e=>{
  if(!papers)return;
  if(!paper){library();return;}
  if(e.key===storageKey){stopWorker();attempt=read(storageKey)||fresh();render();}
});
setInterval(tick,250);
async function load(){
  if(hosted){
    const session=await fetch('/api/session');
    if(session.status===401){location.replace('/login');return;}
    if(!session.ok)throw Error();
    const info=await session.json();csrf=info.token;profile=info.account.id;
    $('sql-account').textContent=info.account.name;$('account-form').hidden=false;
    const saved=await fetch('/api/sql');if(!saved.ok)throw Error();accountData=await saved.json();
    // Ignore responses from another sign-in if the cookie changed during loading.
    const check=await fetch('/api/session');if(!check.ok||(await check.json()).token!==csrf){location.reload();return;}
  }
  const response=await fetch('sets.json');if(!response.ok)throw Error();papers=await response.json();route();
}
load().catch(()=>{content.textContent='Could not load the SQL sets. Reload the page to try again.';});

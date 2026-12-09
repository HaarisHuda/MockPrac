'use strict';
const $ = id => document.getElementById(id);
const content = $('content');
const sampleFocus = $('sample-focus');
const focusScreen = $('sample-focus-screen');
const focusCase = $('sample-focus-case');
const focusEditor = $('sample-focus-editor');
$('java-link').hidden = !/^\/sql\/(index\.html)?$/.test(location.pathname);
const hosted = document.body.dataset.hosted === 'true';
let profile = hosted ? null : localStorage.getItem('practice-profile') || 'default';
let csrf, accountData={}, writing=false, syncTimer, syncError='';
const pending=new Map();
const esc = v => String(v).replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const duration = 2 * 60 * 60 * 1000;
let papers, paper, index, mode, attempt, storageKey, submission, totalQuestions;
let tab = 'statement';

function key(p,m) { return hosted?p.id+'-'+m:'sql-practice-v1/'+profile+'/'+p.id+'/'+m; }
function read(k) { return hosted?accountData[k]?.attempt:JSON.parse(localStorage.getItem(k)||'null'); }
function save() {
  for (const group of [attempt.results, attempt.samples]) {
    for (const result of Object.values(group || {})) delete result.failures;
  }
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
function stopSubmission() { if(submission) submission.abort(); submission=null; }
function table(columns,rows) {
  const header = columns.map(c=>`<th scope="col">${esc(c)}</th>`).join('');
  const body = rows.map(row=>'<tr>'+row.map(v=>`<td>${v === null ? '<i>NULL</i>' : esc(v)}</td>`).join('')+'</tr>').join('');
  return `<div class="sql-table"><table><thead><tr>${header}</tr></thead><tbody>${body}</tbody></table>${rows.length?'':'<small>0 rows</small>'}</div>`;
}
function button(action,label,style='button secondary') {
  return `<button type="button" class="${style}" data-action="${action}">${esc(label)}</button>`;
}
// Legacy questions keep their numeric slots. Replacements have separate drafts and verdicts.
function answerKey(p,i) {return p.questions[i].answerKey ?? i;}
function solved(saved,slot) {
  // Earlier submissions keep the score earned on the suite available at submission.
  const checks=saved?.results?.[slot]?.checks;
  return Boolean(checks?.length && checks.every(Boolean));
}
function score() {return paper.questions.reduce((n,q,i)=>n+(solved(attempt,answerKey(paper,i))?q.marks:0),0);}
function timedAction(p) {
  const saved=read(key(p,'set'));
  const closed=saved&&(saved.ended||saved.deadline<=Date.now());
  return button('set/'+p.id,!saved?'Start two-hour set →':closed?'Review set →':'Resume timed set →','text-button');
}
function solvedCount(p) {
  const practice=read(key(p,'practice')), timed=read(key(p,'set'));
  return p.questions.filter((_,i)=>solved(practice,answerKey(p,i))||solved(timed,answerKey(p,i))).length;
}
function shuffledOrder(p) {
  const order=p.questions.map((_,i)=>i);
  for(let i=order.length-1;i>0;i--){
    const j=Math.floor(Math.random()*(i+1));
    [order[i],order[j]]=[order[j],order[i]];
  }
  return order;
}
function questionOrder() {
  return mode==='playlist'?attempt.order:paper.questions.map((_,i)=>i);
}
function sidebar() {
  const done=papers.reduce((n,p)=>n+solvedCount(p),0);
  $('side-count').textContent=`${done} / ${totalQuestions}`;
  $('side-progress').style.width=100*done/totalQuestions+'%';
  $('nav-label').textContent=paper?paper.title.toUpperCase():'PRACTICE SETS';
  $('breadcrumb').textContent=paper?'SQL library / '+paper.title:'Workspace / SQL library';
  $('problem-nav').innerHTML=paper?questionOrder().map((i,pos)=>
    `<a class="problem-nav-link ${index===i?'current':''}" href="#${mode}/${paper.id}/${i}"><span>${pos+1}</span>${esc(paper.questions[i].title)}${solved(attempt,answerKey(paper,i))?'<em>✓</em>':''}</a>`).join(''):
    papers.map((p,i)=>`<a class="problem-nav-link" href="#practice/${p.id}/0"><span>${String(i+1).padStart(2,'0')}</span>${esc(p.title)}</a>`).join('');
  return done;
}
function library() {
  stopSubmission(); paper=null;
  const done=sidebar();
  content.className='library';
  const individual=p=>`<details class="sql-questions"><summary>Practice individual questions</summary><ol>${p.questions.map((q,j)=>`<li><a href="#practice/${p.id}/${j}">${esc(q.title)} · ${q.marks} marks</a></li>`).join('')}</ol></details>`;
  const topics=papers.filter(p=>p.topic).map(p=>{
    const saved=read(key(p,'practice'));
    const resume=saved?.order?`<a class="button secondary" href="#playlist/${p.id}/${saved.cursor}">Resume playlist</a>`:'';
    return `<article class="problem-card"><h2>${esc(p.title)}</h2><p>${solvedCount(p)} / ${p.questions.length} solved</p>${individual(p)}<div class="card-footer playlist-actions">${resume}${button('shuffle/'+p.id,saved?.order?'Reshuffle':'Start shuffled playlist','button primary')}${p.timedTopic?timedAction(p):''}</div></article>`;
  }).join('');
  function paperCard(p,i){
    return `<article class="problem-card"><div class="card-top"><div><span class="problem-icon" aria-hidden="true">▤</span><span class="card-number">${p.source?esc(p.source):'SET '+String(i+1).padStart(2,'0')}</span></div><span class="status-pill">${solvedCount(p)} / ${p.questions.length} solved</span></div>
      <h2>${esc(p.title)}</h2><p>${esc(p.story)}</p><div class="tags"><span class="tag">HSQLDB</span><span class="tag">${p.tables.length} tables</span><span class="tag">${p.questions.reduce((sum,q)=>sum+q.marks,0)} marks</span></div>
      ${individual(p)}
      <div class="card-footer"><span>${p.questions.length} questions · 2 hours</span>${timedAction(p)}</div></article>`;
  }
  const supplied=papers.filter(p=>p.source).map(paperCard).join('');
  const cards=papers.filter(p=>!p.topic&&!p.source).map(paperCard).join('');
  content.innerHTML=`<div class="library-heading"><div><div class="eyebrow">FA1 · SQL PRACTICE</div><h1>SQL practice sets</h1><p>Start a two-hour paper or choose an individual question for untimed practice.</p></div>
    <div class="progress-card"><strong>${done}<span> / ${totalQuestions}</span></strong><span>questions solved</span></div></div><h2>Supplied sample papers</h2><div class="problem-cards">${supplied}</div><h2>Topic playlists</h2><div class="problem-cards">${topics}</div><h2>Exam practice sets</h2><div class="problem-cards">${cards}</div>`;
}
function open(p,m,i,reshuffle=false) {
  stopSubmission(); paper=p;mode=m;index=i;tab='statement';storageKey=key(p,m==='playlist'?'practice':m);const saved=read(storageKey);attempt=saved||fresh();
  if(mode==='playlist'){
    const newOrder=reshuffle||!attempt.order;
    if(newOrder)attempt.order=shuffledOrder(p);
    if(reshuffle)index=attempt.order[0];
    if(newOrder||attempt.cursor!==index){attempt.cursor=index;save();}
    if(reshuffle)location.hash='playlist/'+p.id+'/'+index;
  }
  if(mode==='set' && !attempt.ended && Date.now()>=attempt.deadline){attempt.ended=true;save();}
  else if(!saved)save();
  if(sampleFocus.open) showFocusQuestion();
  render();
}
function schema() {
  return paper.tables.map((name,i)=>`<section><h2>${esc(name)}</h2>${table(['Column','Type and constraints','Description'],paper.structure[i])}<p><code>${esc(paper.keys[i].join(' · '))}</code></p></section>`).join('');
}
function sampleInputs(data) {
  return data.map((rows,j)=>`<h3>${esc(paper.tables[j])}</h3>${table(paper.structure[j].map(c=>c[0]),rows)}`).join('');
}
function statement(q) {
  return `<h2>${esc(q.title)}</h2><p>${esc(paper.story)}</p><p>${esc(q.prompt)}</p><p>Return the columns in the displayed order. ${q.ordered?'Row order is graded.':'Any row order is accepted.'}</p>
    <div class="sample-heading"><h3>Sample cases</h3>${button('sample-focus','Focus mode')}</div>`+
    paper.fixtures.map((data,i)=>`<details class="sql-sample" ${i?'':'open'}><summary>Sample ${i+1}</summary><details><summary>Input tables</summary>${sampleInputs(data)}</details><h3>Expected output</h3>${table(q.columns,q.expected[i])}</details>`).join('');
}
function showTab() {
  $('statement').innerHTML=tab==='schema'?schema():statement(paper.questions[index]);
  content.querySelectorAll('.panel-tab').forEach(b=>{b.classList.toggle('active',b.dataset.action===tab);b.setAttribute('aria-pressed',b.dataset.action===tab);});
}
function sampleOutput(output,missing) {
  if(output?.error) return `<pre class="diagnostics">${esc(output.error)}</pre>`;
  if(output) return table(output.columns,output.rows)+(output.truncated?'<small>Showing a limited preview.</small>':'');
  return output===null?'The query could not produce a result table.':missing;
}
function resultRow(name,ok,details='') {
  return `<div class="result-row ${ok?'pass':'fail'}"><span class="result-icon">${ok?'✓':'×'}</span><div><strong class="result-name">${esc(name)}</strong>${details}</div><span class="result-status">${ok?'Passed':'Failed'}</span></div>`;
}
function feedback(q,r) {
  if(!r) return '<div class="results-empty"><span>⌁</span><div><strong>Ready to test your query.</strong><p>Run the samples or submit for the sample and hidden checks.</p></div><span class="shortcut">Ctrl + Enter</span></div>';
  if(r.error) return `<p class="diagnostics">${esc(r.error)}</p>`;
  const checks=r.checks, passed=checks.filter(Boolean).length;
  const legacy=!r.mode;
  const sampleCount=legacy?1:paper.fixtures.length;
  const rows=checks.map((ok,i)=>{
    const sample=i<sampleCount;
    const name=sample?'Sample '+(i+1):'Hidden test '+(i-sampleCount+1);
    let details='';
    if(sample){
      const output=r.sampleOutputs?.[i];
      const actual=sampleOutput(output,'Actual output was not saved for this run.');
      details=`<details class="sql-comparison" ${ok?'':'open'}><summary>Compare outputs</summary><div class="sql-output-pair"><section><h4>${output?.error?'HSQLDB error':'Actual output'}</h4>${actual}</section><section><h4>Expected output</h4>${table(q.columns,q.expected[i])}</section></div></details>`;
    }
    return resultRow(name,ok,details);
  }).join('');
  const earlierSuite=legacy||(r.mode==='all'&&checks.length!==paper.fixtures.length+q.hiddenCount);
  const label=!r.engine||earlierSuite?'Previous submission':r.mode==='samples'?'Sample run':'Full submission';
  return `<div class="result-summary"><strong class="result-total ${passed===checks.length?'good':'bad'}">${label} · ${passed} / ${checks.length} passed</strong></div>${r.sampleOutputs && r.message?`<p class="diagnostics">${esc(r.message)}</p>`:''}<div class="result-list">${rows}</div>`;
}
function latest() {
  const slot=answerKey(paper,index);
  return attempt.lastRun?.[slot]==='samples'?attempt.samples?.[slot]:attempt.results[slot];
}
function renderFocusSubmission(q) {
  const result=attempt.results[answerKey(paper,index)];
  const panel=$('sample-focus-submission');
  const checks=result?.checks;
  panel.hidden=!checks?.length;
  if(panel.hidden){
    panel.open=false;
    $('sample-focus-score').textContent='';
    $('sample-focus-checks').replaceChildren();
    return;
  }
  const sampleCount=result.mode?paper.fixtures.length:1;
  const earlierSuite=!result.engine || !result.mode || checks.length!==sampleCount+q.hiddenCount;
  const passed=checks.filter(Boolean).length;
  const score=$('sample-focus-score');
  score.textContent=`${earlierSuite?'Previous submission':'Full submission'} · ${passed} / ${checks.length} passed`;
  score.className=passed===checks.length?'good':'bad';
  $('sample-focus-checks').innerHTML=checks.map((ok,i)=>
    resultRow(i<sampleCount?'Sample '+(i+1):'Hidden test '+(i-sampleCount+1),ok)).join('');
}
function renderSampleFocus(message='') {
  if(!sampleFocus.open) return;
  const q=paper.questions[index], i=Number(focusCase.value);
  const result=latest();
  const output=result?.sampleOutputs?.[i];
  const verdict=(result?.mode||i===0)?result?.checks?.[i]:undefined;
  const status=message || (submission?'Tests are running…':'');
  const missing=result && verdict!==undefined ? 'Actual output was not saved for this run.' :
    attempt.ended ? 'No saved output for this sample.' : 'Run Samples to see your query output.';
  renderFocusSubmission(q);
  $('sample-focus-body').innerHTML=`<div class="sample-focus-status" role="status">${status?esc(status):
    verdict===undefined?'':`<strong class="${verdict?'good':'bad'}">${verdict?'Passed':'Failed'}</strong>`}</div>
    <div class="sql-output-pair">
      <section><h3>${output?.error?'HSQLDB error':'Actual output'}</h3>${sampleOutput(output,missing)}</section>
      <section><h3>Expected output</h3>${table(q.columns,q.expected[i])}</section>
    </div>`;
}
let focusTrigger;
function showFocusCase() {
  $('sample-focus-inputs').open=false;
  $('sample-focus-tables').innerHTML=sampleInputs(paper.fixtures[Number(focusCase.value)]);
  renderSampleFocus();
}
function showFocusQuestion() {
  const q=paper.questions[index];
  $('sample-focus-question').textContent=q.title;
  $('sample-focus-prompt').innerHTML=`<p>${esc(paper.story)}</p><p>${esc(q.prompt)}</p><p>Return the columns in the displayed order. ${q.ordered?'Row order is graded.':'Any row order is accepted.'}</p>`;
  $('sample-focus-schema-tables').innerHTML=schema();
  focusCase.innerHTML=paper.fixtures.map((_,i)=>`<option value="${i}">Sample ${i+1}</option>`).join('');
  $('sample-focus-statement').open=false;
  $('sample-focus-schema').open=false;
  $('sample-focus-submission').open=false;
  showFocusCase();
  sampleFocus.querySelector('.sample-focus-scroll').scrollTop=0;
}
function openSampleFocus(trigger) {
  focusTrigger=trigger;
  focusEditor.append($('sql-editor-panel'));
  sampleFocus.showModal();
  showFocusQuestion();
  tick();
  $('query').focus({preventScroll:true});
  // Some browsers disallow native fullscreen. The dialog still fills the viewport.
  focusScreen.requestFullscreen?.().catch(()=>{});
}
focusCase.addEventListener('change',showFocusCase);
$('sample-focus-exit').addEventListener('click',()=>sampleFocus.close());
sampleFocus.addEventListener('close',()=>{
  if(document.fullscreenElement===focusScreen) document.exitFullscreen().catch(()=>{});
  const editor=focusEditor.firstElementChild;
  if(editor && $('sql-work-grid')) $('sql-work-grid').append(editor);
  else focusEditor.replaceChildren();
  if(paper && focusTrigger){
    const trigger=focusTrigger.isConnected ? focusTrigger :
      focusTrigger.id==='focus-results' ? $('focus-results') : content.querySelector('.sample-heading button');
    trigger?.focus({preventScroll:true});
  }
  focusTrigger=null;
});
document.addEventListener('fullscreenchange',()=>{
  if(document.fullscreenElement===focusScreen && !sampleFocus.open) document.exitFullscreen().catch(()=>{});
  else if(!document.fullscreenElement && sampleFocus.open) sampleFocus.close();
});
function barText() {
  if(mode==='playlist')return `Shuffled playlist · Question ${attempt.order.indexOf(index)+1} of ${attempt.order.length}`;
  const marks=paper.questions.reduce((total,q)=>total+q.marks,0);
  return mode==='set'?`${attempt.ended?'Completed set':'Timed set'} · ${score()} / ${marks} marks`:'Individual practice · Untimed';
}
function render() {
  const q=paper.questions[index], locked=attempt.ended;
  const order=questionOrder(), position=order.indexOf(index);
  const previous=order[position-1], next=order[position+1];
  const questionButton=(target,label)=>target===undefined
    ? `<button class="button secondary" type="button" disabled>${label}</button>`
    : button('question/'+target,label);
  const backToPlaylists=mode==='playlist'&&next===undefined?'<a class="button secondary" href="#">Back to playlists</a>':'';
  focusEditor.replaceChildren();
  sidebar();content.className='workspace';
  content.innerHTML=`<div class="workspace-heading"><div>${button('library','← All SQL sets','text-button')}<h1>${esc(paper.title)}</h1><p id="attempt-summary" class="sql-meta">${barText()}</p></div><div class="workspace-actions">${mode==='set'?(locked?button('again','Start a new attempt'):'<span class="sql-timer" id="timer"></span>'+button('finish','Finish set')):''}</div></div>
    <nav aria-label="Questions" class="sql-question-nav">${order.map((i,pos)=>`<a class="chip" href="#${mode}/${paper.id}/${i}" ${i===index?'aria-current="page"':''}>Q${pos+1}${solved(attempt,answerKey(paper,i))?' ✓':''}</a>`).join('')}${backToPlaylists}</nav>
    <div class="work-grid" id="sql-work-grid"><section class="statement-panel"><div class="panel-tabs">${button('statement','Problem statement','panel-tab')}${button('schema','Table schema','panel-tab')}<span>${q.marks} marks</span></div><article id="statement" class="statement"></article></section>
    <div class="splitter" id="splitter" role="separator" aria-label="Resize statement and editor" aria-orientation="vertical" tabindex="0"></div><section class="coding-panel" id="sql-editor-panel" aria-label="Query editor">
    <div class="sql-question-steps" role="group" aria-label="Question navigation">${questionButton(previous,'← Previous')}<span>Question ${position+1} of ${order.length}</span>${questionButton(next,'Next →')}</div>
    <div class="editor-heading"><div><span class="java-badge">SQL</span> HSQLDB</div><div class="sql-editor-actions">${button('sample-focus','Focus mode')}${locked?'':button('format','🪄 Format SQL')}</div></div>
    <div class="file-tabs"><span class="file-tab active">query.sql</span></div><div class="file-info"><span>${locked?'Read-only review':'Query editor'}</span><span id="sql-save">Draft saved locally</span></div>
    <div class="code-editor"><div id="line-numbers" class="line-numbers" aria-hidden="true"></div><div class="code-surface"><pre id="highlight" class="code-highlight" aria-hidden="true"></pre><textarea id="query" aria-label="SQL query" wrap="off" spellcheck="false" autocapitalize="off" ${locked?'readonly':''}></textarea>
    <span id="caret-line" aria-hidden="true"></span><button type="button" class="sql-suggestion" id="suggestion" data-action="complete" hidden><strong id="suggest-word"></strong> <kbd>Enter</kbd></button></div></div>
    <div class="editor-footer"><span id="cursor"></span><span>UTF-8 · 4 spaces</span></div>
    ${locked?'':`<div class="run-bar"><span>Full submissions earn marks</span>${button('samples','▷ Run Samples')}${button('submit','Submit solution →','button primary')}</div>`}</section></div>
    <section class="results-panel"><div class="results-heading"><h2>Test results</h2><div class="sql-results-actions"><span class="muted">${paper.fixtures.length} samples · ${q.hiddenCount} hidden tests</span><button class="button secondary" type="button" id="focus-results" data-action="sample-focus">Focus mode</button></div></div><div id="feedback" role="status">${feedback(q,latest())}</div></section>`;
  if(sampleFocus.open) focusEditor.append($('sql-editor-panel'));
  $('query').value=attempt.answers[answerKey(paper,index)]||'';
  showTab();paintEditor();tick();renderSampleFocus();if(hosted)saveStatus();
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
  const word=!editor.readOnly && document.activeElement===editor && editor.dataset.dismissed!==String(editor.selectionStart)
    ? sqlEditor.suggestion(editor.value,editor.selectionStart,editor.selectionEnd) : '';
  $('suggest-word').textContent=word;
  const popup=$('suggestion');
  popup.hidden=!word;
  if(!word)return;
  const style=getComputedStyle(editor), lineHeight=parseFloat(style.lineHeight);
  const top=parseFloat(style.paddingTop)+(before.length-1)*lineHeight-editor.scrollTop;
  const measure=$('caret-line');
  measure.style.font=style.font;
  measure.textContent=before.at(-1);
  const left=parseFloat(style.paddingLeft)+measure.getBoundingClientRect().width-editor.scrollLeft;
  if(top+lineHeight<=0 || top>=editor.clientHeight || left<0 || left>editor.clientWidth+1){
    popup.hidden=true;return;
  }
  const below=top+lineHeight+2;
  popup.style.top=Math.max(0,below+popup.offsetHeight<=editor.clientHeight?below:top-popup.offsetHeight-2)+'px';
  popup.style.left=Math.max(0,Math.min(left,editor.clientWidth-popup.offsetWidth))+'px';
}
function replaceQuery(editor,start,end,text) {
  editor.focus();
  editor.setSelectionRange(start,end);
  // Native insertion keeps the replacement in the textarea's undo history.
  if (!document.execCommand('insertText',false,text)) {
    editor.setRangeText(text,start,end,'end');
    editor.dispatchEvent(new Event('input',{bubbles:true}));
  }
}
function acceptKeyword(editor) {
  const end=editor.selectionEnd;
  const word=sqlEditor.suggestion(editor.value,editor.selectionStart,end);
  if (!word || $('suggestion').hidden) return false;
  const prefix=editor.value.slice(0,end).match(/[a-z]+$/i)[0];
  replaceQuery(editor,end-prefix.length,end,word);
  return true;
}
function expire() {
  if(mode!=='set'||attempt.ended||Date.now()<attempt.deadline)return false;
  stopSubmission();attempt.ended=true;save();render();return true;
}
function tick() {
  $('sample-focus-timer').hidden=!sampleFocus.open || mode!=='set' || attempt.ended;
  if(!paper||mode!=='set'||attempt.ended||expire())return;
  const seconds=Math.ceil((attempt.deadline-Date.now())/1000);
  const remaining=[Math.floor(seconds/3600),Math.floor(seconds/60)%60,seconds%60].map(n=>String(n).padStart(2,'0')).join(':');
  $('timer').textContent=remaining;
  if(sampleFocus.open) $('sample-focus-timer').textContent=remaining;
}
async function run(runMode) {
  if(submission||attempt.ended||expire())return;
  const slot=answerKey(paper,index);
  const query=attempt.answers[slot]||'';
  if(!query.trim()){
    const message='Enter a query first.';
    $('feedback').textContent=message;renderSampleFocus(message);return;
  }
  const job=new AbortController(); submission=job;
  $('sql-editor-panel').querySelectorAll('.run-bar button').forEach(b=>b.disabled=true);
  const message=runMode==='samples'?'Running sample tests…':'Running sample and hidden tests…';
  $('feedback').textContent=message;
  renderSampleFocus(message);
  let result;
  try {
    const response=await fetch('/api/sql/run',{method:'POST',signal:job.signal,
      headers:{'Content-Type':'application/json','X-Practice-Token':csrf},
      body:JSON.stringify({paper:paper.id,index,query,mode:runMode})});
    result=await response.json();
  }catch{
    result={error:'Could not reach the HSQLDB judge. Check the server and try again.'};
  }
  if(submission!==job)return;
  submission=null;
  if(expire())return;
  if(result.error){
    refreshResults(result.error);return;
  }
  const results=runMode==='all'?attempt.results:(attempt.samples??={});
  results[slot]={...result,mode:runMode,engine:'HSQLDB'}; (attempt.lastRun??={})[slot]=runMode;
  save();refreshResults();
}
function refreshResults(message='') {
  const q=paper.questions[index], position=questionOrder().indexOf(index);
  sidebar();
  $('attempt-summary').textContent=barText();
  content.querySelector('[aria-current="page"]').textContent=
    'Q'+(position+1)+(solved(attempt,answerKey(paper,index))?' ✓':'');
  if(message) $('feedback').textContent=message;
  else $('feedback').innerHTML=feedback(q,latest());
  $('sql-editor-panel').querySelectorAll('.run-bar button').forEach(b=>b.disabled=false);
  renderSampleFocus(message);
}
document.body.addEventListener('input',e=>{
  if(e.target.id!=='query'||attempt.ended||expire())return;
  delete e.target.dataset.dismissed;
  const slot=answerKey(paper,index);
  stopSubmission();attempt.answers[slot]=e.target.value;
  delete attempt.results[slot]; if(attempt.samples)delete attempt.samples[slot];
  paintEditor();save();refreshResults();
});
document.body.addEventListener('scroll',e=>{if(e.target.id==='query'){syncScroll();updateCursor();}},true);
document.body.addEventListener('focusin',e=>{if(e.target.id==='query')updateCursor();});
window.addEventListener('resize',()=>{if(paper&&document.activeElement===$('query'))updateCursor();});
document.addEventListener('selectionchange',()=>{if(paper&&document.activeElement===$('query'))updateCursor();});
document.body.addEventListener('focusout',e=>{
  if(e.target.id==='query' && e.relatedTarget!==$('suggestion'))$('suggestion').hidden=true;
});
function resize(splitter, x) {
  const grid=splitter.parentElement, bounds=grid.getBoundingClientRect();
  const percent=Math.max(30,Math.min(65,100*(x-bounds.left)/bounds.width));
  grid.style.gridTemplateColumns='minmax(270px,'+percent+'fr) 9px minmax(290px,'+(100-percent)+'fr)';
}
document.body.addEventListener('pointerdown',e=>{
  if(e.target.closest('[data-action="complete"]'))e.preventDefault();
  if(e.target.id==='splitter'){e.target.setPointerCapture(e.pointerId);e.preventDefault();}
});
content.addEventListener('pointermove',e=>{
  if(e.target.id==='splitter'&&e.target.hasPointerCapture(e.pointerId))resize(e.target,e.clientX);
});
document.body.addEventListener('keydown',e=>{
  if(e.target.id==='splitter'&&['ArrowLeft','ArrowRight'].includes(e.key)){
    e.preventDefault();resize(e.target,e.target.getBoundingClientRect().left+(e.key==='ArrowRight'?24:-24));return;
  }
  if(e.target.id!=='query'||attempt.ended||e.isComposing||expire())return;
  if(e.key==='Escape'){
    e.target.dataset.dismissed=String(e.target.selectionStart);
    $('suggestion').hidden=true;
  }
  if(e.key==='Enter'){
    if(e.ctrlKey||e.metaKey){
      e.preventDefault();
      run('samples');
    } else if(!e.shiftKey&&!e.altKey&&acceptKeyword(e.target)){
      e.preventDefault();
    }
  }
  if(e.key==='Tab'&&!e.shiftKey){
    e.preventDefault();
    replaceQuery(e.target,e.target.selectionStart,e.target.selectionEnd,'    ');
  }
});
document.body.addEventListener('click',e=>{
  const trigger=e.target.closest('[data-action]');
  if(!trigger || (!content.contains(trigger) && !focusEditor.contains(trigger)))return;
  const [cmd,id]=trigger.dataset.action.split('/');
  if(cmd==='sample-focus'){openSampleFocus(trigger);return;}
  if(cmd==='question'){location.hash=mode+'/'+paper.id+'/'+id;return;}
  if(cmd==='format'||cmd==='complete'){
    if(attempt.ended||expire())return;
    const editor=$('query');
    if(cmd==='complete')acceptKeyword(editor);
    else {
      const formatted=sqlEditor.format(editor.value);
      if(formatted!==editor.value)replaceQuery(editor,0,editor.value.length,formatted);
      editor.focus();
    }
    return;
  }
  if(cmd==='shuffle'){open(papers.find(p=>p.id===id),'playlist',0,true);return;}
  if(cmd==='library'){location.hash='';return;}
  if(cmd==='set'){location.hash='set/'+id+'/0';return;}
  if(cmd==='schema'||cmd==='statement'){tab=cmd;showTab();return;}
  if(cmd==='samples'||cmd==='submit'){run(cmd==='samples'?'samples':'all');return;}
  if(cmd==='finish'&&!expire()&&confirm('Finish this set with your current submission scores?')){
    stopSubmission();attempt.ended=true;save();render();
  }
  if(cmd==='again'&&confirm('Replace this completed set with a fresh two-hour attempt?')){
    attempt=fresh();save();index=0;location.hash='set/'+paper.id+'/0';render();
  }
});
function route() {
  const [m,id,i]=location.hash.slice(1).split('/'), p=papers.find(p=>p.id===id);
  const validQuestion=p && /^\d+$/.test(i) && Number(i)<p.questions.length;
  if(sampleFocus.open && (!validQuestion || p!==paper || m!==mode)) sampleFocus.close();
  if(!validQuestion){library();return;}
  const modes=p.topic?['practice','playlist']:['practice','set'];
  if(p.timedTopic)modes.push('set');
  if(!modes.includes(m)){library();return;}
  const activeStep=Array.from(document.querySelectorAll('.sql-question-steps button')).indexOf(document.activeElement);
  open(p,m,Number(i));
  if(activeStep!==-1){
    const steps=document.querySelectorAll('.sql-question-steps button');
    const step=steps[activeStep].disabled ? steps[1-activeStep] : steps[activeStep];
    step.focus({preventScroll:true});
  }
}
window.addEventListener('hashchange',()=>{if(papers)route();});
window.addEventListener('storage',e=>{
  if(!papers)return;
  if(!paper){library();return;}
  if(e.key===storageKey){
    stopSubmission();
    attempt=read(storageKey)||fresh();
    if(mode==='playlist'&&!attempt.order){route();return;}
    render();
  }
});
setInterval(tick,250);
async function load(){
  const session=await fetch('/api/session');
  if(session.status===401){location.replace('/login');return;}
  if(!session.ok)throw Error();
  const info=await session.json();csrf=info.token;
  if(hosted){
    profile=info.account.id;
    $('sql-account').textContent=info.account.name;$('account-form').hidden=false;
    const saved=await fetch('/api/sql');if(!saved.ok)throw Error();accountData=await saved.json();
    // Ignore responses from another sign-in if the cookie changed during loading.
    const check=await fetch('/api/session');if(!check.ok||(await check.json()).token!==csrf){location.reload();return;}
  }
  const response=await fetch('sets.json');if(!response.ok)throw Error();papers=await response.json();
  totalQuestions=papers.reduce((sum,p)=>sum+p.questions.length,0);
  $('set-count').textContent=papers.length;
  route();
}
load().catch(()=>{content.textContent='Could not load the SQL sets. Reload the page to try again.';});

// Run the shipped worker against the shipped papers, using independently generated SQLite answers.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const {execFileSync} = require('node:child_process');

const root = path.resolve(__dirname, '..');
const sqlDir = path.join(root, 'web', 'sql');
const papers = JSON.parse(fs.readFileSync(path.join(sqlDir, 'sets.json'), 'utf8'));
const authoring = 'import json,sys;sys.path.insert(0,"scripts");from build_sql import generate,PAPERS;print(json.dumps([[q["sql"] for q in generate(s)["questions"]] for s in PAPERS]))';
const queries = JSON.parse(execFileSync(process.platform === 'win32' ? 'python' : 'python3', ['-c', authoring], {cwd:root}));
let response;
let hiddenFetches = 0;
const hidden = JSON.parse(fs.readFileSync(path.join(sqlDir,'hidden.json'),'utf8'));
const context = {
  fetch: async file => {
    assert.equal(file,'hidden.json');
    hiddenFetches++;
    return {ok:true,json:async()=>hidden};
  },
  self: {postMessage(value) { response = JSON.parse(JSON.stringify(value)); }},
  importScripts(file) { context.initSqlJs = require(path.join(sqlDir,file)); }
};
vm.runInNewContext(fs.readFileSync(path.join(sqlDir,'judge.js'),'utf8'),context);

async function submit(paper,index,query,mode='all') {
  response = undefined;
  await context.self.onmessage({data:{paper,index,query,mode}});
  return response;
}

// Each edit is a runnable but incorrect implementation of a rule in the prompt.
function wrongQueries(paper,index,sql) {
  const [person,site,unit,payment]=paper.tables;
  const marina=paper.id==='marina', festival=paper.id==='festival';
  const edits=[];
  switch(index+1) {
    case 1:
      if(festival) edits.push(['>1','>=1'],['>1','=2'],['count(*) AS','count(DISTINCT Proof) AS']);
      else if(marina) edits.push(['a.Proof<>b.Proof','a.Proof=b.Proof'],['AND a.Proof<>b.Proof','AND a.OwnerId<>b.OwnerId']);
      else edits.push([' AND b.Proof=a.Proof',''],[' AND b.LearnerId<>a.LearnerId',''],['b.Proof=a.Proof','b.Proof<>a.Proof']);
      break;
    case 2:
      if(festival) edits.push(['<=3','<3'],['<=5','<5'],["'Pavilion'","'Standard'"]);
      else {
        const boundaries=[...sql.matchAll(/Capacity>=(\d+)/g)];
        for(const [expression] of boundaries) edits.push([expression,expression.replace('>=','>')]);
        edits.push(["'Medium'","'Small'"]);
      }
      break;
    case 3:
      if(marina) edits.push(['Days>=3','Days>3'],["BerthClass<>'Visitor'","1=1"],['round(Days*DailyRate)','Days*round(DailyRate)'],
        ['TARIFF DESC','TARIFF ASC'],['ORDER BY TARIFF DESC,MarinaId,LeaseId','ORDER BY TARIFF DESC,MarinaId,LeaseId DESC']);
      else {
        const rate=paper.structure[2][4][0], category=paper.structure[2][2][0];
        const thresholdFilter=sql.slice(sql.lastIndexOf(' AND ')+5);
        edits.push([thresholdFilter,thresholdFilter.replace('>','>=')],[thresholdFilter,thresholdFilter.replace(rate,'round('+rate+')')],
          [sql.match(new RegExp(category+"<>'[^']+'"))[0],'1=1'],['substr('+category+',1,1)','substr('+category+',2,1)']);
      }
      break;
    case 4:
      if(festival) edits.push(['min(c.PaidOn) AS','max(c.PaidOn) AS'],['julianday(min(c.PaidOn))','julianday(max(c.PaidOn))'],
        ['GROUP BY c.FairId,c.StallId','GROUP BY c.StallId'],['ORDER BY 1,2','ORDER BY 1 DESC,2 DESC']);
      else edits.push(['AS INTEGER) AS','AS INTEGER)+1 AS'],['-julianday(v.Opened)',"-julianday(v.Opened,'start of month')"],
        ['ORDER BY p.'+payment+'Id','ORDER BY p.'+payment+'Id DESC']);
      break;
    case 5:
      edits.push([sql,sql+' LIMIT 1']);
      if(marina) edits.push(['count(DISTINCT OwnerId)','count(*)'],['max(OWNERS)','min(OWNERS)']);
      else edits.push(['Capacity>=','Capacity>'],[sql.match(/WHERE Capacity>=\d+/)[0],''],['max(VENUES)','min(VENUES)']);
      break;
    case 6:
      edits.push(['SELECT DISTINCT','SELECT'],["LIKE '9%'","LIKE '%9%'"],['max(JoinYear)','min(JoinYear)'],
        ['FROM '+person+')','FROM '+person+" WHERE Phone LIKE '9%')"],
        ['FROM '+person+')','FROM '+person+' JOIN '+unit+' USING('+person+'Id))'],['ORDER BY 1,4','ORDER BY 4,1']);
      break;
    case 7:
      edits.push(['LEFT JOIN','JOIN'],['sum(','sum(DISTINCT '],['USING('+site+'Id,'+unit+'Id)','USING('+unit+'Id)']);
      if(marina) edits.push(['WHERE due>0',''],['round(sum(due),2)','sum(round(due,2))'],['ORDER BY ARREARS DESC,OwnerId','ORDER BY ARREARS DESC,OwnerId DESC']);
      else edits.push([sql.match(/HAVING .+? ORDER BY/)[0],'HAVING DUE>0 ORDER BY'],['>0 ORDER','>=0 ORDER'],['ORDER BY 1,2,3','ORDER BY 1,2,3 DESC']);
      break;
    case 8:
      edits.push(['LEFT JOIN '+unit,'JOIN '+unit],['LEFT JOIN '+payment,'JOIN '+payment],[festival?"f.City='Pune'":"v.City='Pune'","1=1"]);
      if(festival) edits.push(['count(DISTINCT s.StallId)','count(s.StallId)'],['sum(c.Amount)','sum(DISTINCT c.Amount)'],['sum(c.Amount)','sum(round(c.Amount,2))']);
      else edits.push(["coalesce(u."+unit+"Id,'NA')","u."+unit+'Id'],['ORDER BY 1,2,3','ORDER BY 1,2,3 DESC']);
      break;
  }
  return edits.map(([from,to])=>{
    assert.ok(sql.includes(from),paper.id+' Q'+(index+1)+' missing mutation target '+from);
    return sql.replace(from,to);
  });
}

async function main() {
  assert.equal(papers.length,3);
  // Hand-calculated examples guard against the authoring query encoding a wrong rule.
  function expectedFor(set,index,name) {
    return hidden[set].tests[index].find(test=>test.scenario===name).expected;
  }
  assert.deepEqual(expectedFor('academy',6,'positive amount below half a paisa'),[['A','S','U',0]]);
  assert.deepEqual(expectedFor('marina',6,'credit cannot offset another invoice'),[['A',10]]);
  assert.deepEqual(expectedFor('festival',7,'round aggregate once'),[['S',1,2,2.01]]);
  assert.deepEqual(expectedFor('academy',3,'2024-02-28 to 2024-03-01'),[['P','S','U',2]]);
  let checks=0,mutants=0,formerlyAccepted=0;
  for (const [set,paper] of papers.entries()) {
    assert.equal(paper.questions.length,8);
    assert.equal(paper.questions.reduce((sum,q)=>sum+q.marks,0),20);
    for (const [index,query] of queries[set].entries()) {
      const cases=hidden[paper.id].tests[index], total=paper.fixtures.length+cases.length;
      assert.equal(cases.length,paper.questions[index].hiddenCount);
      assert.ok(cases.length>=15);
      assert.equal(new Set(cases.map(test=>test.fixture)).size,cases.length,'Repeated dataset for '+paper.id+' Q'+(index+1));
      checks+=total;
      const previous=hiddenFetches;
      assert.deepEqual(await submit(paper,index,query,'samples'),{checks:[true,true],failures:{}});
      assert.equal(hiddenFetches,previous);
      assert.deepEqual(await submit(paper,index,query),{checks:Array(total).fill(true),failures:{}},paper.id+' Q'+(index+1));
      const expected=[...paper.questions[index].expected,...cases.map(test=>test.expected)];
      const wrong=await submit(paper,index,"SELECT 'private-wrong-value' AS wrong");
      assert.deepEqual(wrong,{checks:Array(total).fill(false),failures:{...expected}});
      for(const mutant of wrongQueries(paper,index,query)) {
        const result=await submit(paper,index,mutant);
        assert.ok(!result.message && !result.error,'Invalid mutation: '+mutant);
        assert.ok(result.checks.slice(5).includes(false),'New cases missed: '+mutant);
        mutants++;
        if(result.checks.slice(0,5).every(Boolean)) formerlyAccepted++;
      }
    }
  }
  const paper = papers[0];
  const query = queries[0][0];
  const partial=query+" AND a.LearnerId <> 'A6'";
  assert.deepEqual((await submit(paper,0,partial,'samples')).checks,[true,true]);
  assert.deepEqual((await submit(paper,0,partial)).checks.slice(0,5),[true,true,false,true,true]);
  assert.equal((await submit(paper,0,query+' UNION ALL '+query)).checks[0],false);
  assert.ok((await submit(paper,0,query+' ORDER BY LearnerId DESC')).checks.every(Boolean));
  assert.equal((await submit(paper,3,queries[0][3]+' DESC')).checks[0],false);
  for (const invalid of [query+'; SELECT 1','DELETE FROM Learner','SELECT unknown_field']) {
    const reply = await submit(paper,0,invalid);
    assert.ok(reply.checks.every(passed=>!passed));
    assert.ok(reply.message && !JSON.stringify(reply).includes('unknown_field'));
  }
  console.log(`All 24 reference solutions passed ${checks} checks. Rejected ${mutants} targeted wrong answers, including ${formerlyAccepted} that passed the previous five cases.`);
}
main().catch(err=>{console.error(err);process.exitCode=1;});

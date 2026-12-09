// Exercise the same HSQLDB judge used by the HTTP submission endpoint.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const {execFileSync,spawn} = require('node:child_process');

const root = path.resolve(__dirname, '..');
const sqlDir = path.join(root, 'web', 'sql');
const editor = vm.runInNewContext(fs.readFileSync(path.join(sqlDir,'editor.js'),'utf8')+'\nsqlEditor');
const papers = JSON.parse(fs.readFileSync(path.join(sqlDir, 'sets.json'), 'utf8'));
const authoring = 'import json,sys;sys.path.insert(0,"scripts");from build_sql import generate,PAPERS,build_extra,CATALOG,TOPICS,fixture_database,SAMPLES,build_sample;papers=[generate(s) for s in PAPERS]+[build_extra(k,fixture_database)[0] for k in [*CATALOG,*TOPICS]]+[build_sample(k,fixture_database)[0] for k in SAMPLES];print(json.dumps([[q["sql"] for q in p["questions"]] for p in papers]))';
const queries = JSON.parse(execFileSync(process.platform === 'win32' ? 'python' : 'python3', ['-c', authoring], {cwd:root}));
const hidden = JSON.parse(fs.readFileSync(path.join(root,'sql-data','hidden.json'),'utf8'));
const child=spawn('java',['-Xmx192m','-Dfile.encoding=UTF-8','-cp',['build','lib/*'].join(path.delimiter),'HsqlFixtures'],{cwd:root,stdio:['pipe','pipe','inherit']});
const replies=require('node:readline').createInterface({input:child.stdout})[Symbol.asyncIterator]();
async function submit(paper,index,query,mode='all') {
  child.stdin.write(JSON.stringify({paper:paper.id,index,query,mode})+'\n');
  const {value,done}=await replies.next();
  assert.ok(!done,'HSQLDB test process exited');
  const result=JSON.parse(value);
  assert.ok(!result.error,result.error);
  return result;
}

// Each edit is a runnable but incorrect implementation of a rule in the prompt.
function wrongQueries(paper,index,sql) {
  if(paper.topic){
    // Each playlist exercises specific errors as well as rejecting empty submissions.
    const edits={
      'self-joins':[['a.MemberId<b.MemberId','a.MemberId<=b.MemberId'],['a.Phone=b.Phone','a.Phone<>b.Phone']],
      'outer-joins':[['LEFT JOIN','JOIN'],['LEFT JOIN','JOIN']],
      'independent-subqueries':[
        ['min(Opened)','max(Opened)'],['Qty<','Qty<='],['NOT IN','IN'],["'B-Swim'","'A-Tennis'"],
        ['max(BookedOn)','min(BookedOn)'],["HomeCity<>'Pune'","HomeCity='Pune'"],['max(UnitRate)','min(UnitRate)'],
        ['Phone IS NOT NULL','Phone IS NULL'],['Amount>(','Amount<('],['NOT IN','IN'],
        ['Opened>(','Opened>=('],['count(DISTINCT Category)','count(*)'],['avg(total)','max(total)'],
        ['count(*)>=2','count(*)>2'],["Category<>'A-Tennis'","Category='A-Tennis'"],['count(*)>=2','count(*)>2'],
        ['max(TOTAL_HOURS)','min(TOTAL_HOURS)'],['AND MemberId NOT IN','AND MemberId IN'],
        ['avg(CITY_CAPACITY)','max(CITY_CAPACITY)'],['max(n)','min(n)']
      ],
      'correlated-subqueries':[
        ['c.City=m.HomeCity','c.City<>m.HomeCity'],['x.City=c.City','1=1'],['b.MemberId=m.MemberId','1=1'],
        ['x.ClubId=r.ClubId','1=1'],['x.MemberId<>m.MemberId','1=1'],['x.Category=b.Category','1=1'],
        ['r.ClubId=b.ClubId','1=1'],['x.HomeCity=m.HomeCity','1=1'],['x.ClubId=b.ClubId','1=1'],
        ['r.PaidOn=b.BookedOn','1=1'],['x.BookedOn<b.BookedOn','x.BookedOn<=b.BookedOn'],
        ['x.ClubId=b.ClubId','1=1'],['c.City<>m.HomeCity','c.City=m.HomeCity'],['s.PaidOn<r.PaidOn','s.PaidOn<=r.PaidOn'],
        ['count(DISTINCT b.Category)','count(*)'],['x.ClubId<>b.ClubId','x.ClubId=b.ClubId'],['1 AND 7','1 AND 6'],
        ['x.ClubId=b.ClubId','1=1'],['count(DISTINCT b.ClubId)','count(*)'],['r.Amount>0','r.Amount>=0']
      ]
    };
    const edit=edits[paper.id][index];
    if(edit){const [from,to]=edit;assert.ok(sql.includes(from),from);return [sql.replace(from,to)];}
    return ['SELECT * FROM ('+sql+') WHERE 1=0'];
  }
  const extraEdits={
    housing:[['b.AllotteeId<>','b.AllotteeId='],['>=500','>500'],['ceiling(','floor('],
      ["datediff('day'","datediff('month'"],['>=ALL','<=ALL'],['max(','min('],['LEFT JOIN','JOIN'],['LEFT JOIN','JOIN']],
    'gift-shop':[['substring(GiftId FROM 2)','GiftId'],["Category<>","Category="],['LEFT JOIN','JOIN'],
      ['Availability>40','Availability>=40'],['FULL OUTER JOIN','LEFT JOIN'],['x.OrderId<>o.OrderId','1=1'],
      ['max(paid)','min(paid)'],["Category<>'Showpiece'","Category='Showpiece'"]],
    'gift-mock':[['x.OrderId<>o.OrderId','1=1'],['Availability>10','Availability>=10'],
      ['char_length(CustomerName)>4','char_length(CustomerName)>=4'],['Quantity>(','Quantity>=(']],
    'pizza-corner':[['PizzaRate>200','PizzaRate>=200'],["LIKE '_a%'","LIKE 'a%'"],['Amount>(','Amount>=('],
      ['a.DeliveryMode<>b.DeliveryMode','a.DeliveryMode=b.DeliveryMode'],["t.Type='V'","t.Type='NV'"],
      ['count(DISTINCT DeliveryMode)','count(*)'],["THEN 1 ELSE 0 END)>","THEN 1 ELSE 0 END)>="],
      ['ToppingRate<200','ToppingRate<=200']],
    library:[['trim(DisplayName)','DisplayName'],['DISTINCT','ALL'],['Category,3','Category,2'],["Category='B-History'","Category<>'B-History'"],['<>','='],['NOT EXISTS','EXISTS'],['Category,Amount','Category,0 AS Amount'],['max(','min(']],
    rail:[["'Standard'","'Unknown'"],['Qty<=3','Qty<3'],['Opened,PaidOn','PaidOn,Opened'],['LEFT JOIN','JOIN'],['Qty>=2','Qty>2'],['NOT EXISTS','EXISTS'],['count(DISTINCT','count('],['>(', '>=(']],
    museum:[['upper(','lower('],['2024-02-29','2024-02-28'],["'DD/MM/YYYY'","'MM/DD/YYYY'"],['Capacity>=60','Capacity>60'],['BookedOn=Opened','BookedOn>Opened'],['max(','min('],['PaidOn>BookedOn','PaidOn>=BookedOn'],['Qty>=3','Qty>3']],
    studio:[['upper(','lower('],['min(UnitRate)','max(UnitRate)'],["Category='A-Audio'","Category<>'A-Audio'"],['Qty>=4','Qty>4'],['>=2','>2'],['NOT EXISTS','EXISTS'],['sum(Amount)','sum(DISTINCT Amount)'],['Capacity>(','Capacity>=(']],
    clinic:[['right(Phone,4)','left(Phone,4)'],['>=100','>100'],['2024-03-01','2024-02-29'],['count(e.AppointmentId)','count(*)'],['IS NULL','IS NOT NULL'],['s.City<>','s.City='],['max(','min('],['HAVING sum(Amount)>','HAVING sum(Amount)>=']],
    freight:[["instr(Category,'-')-1","instr(Category,'-')"],['/3+1','/4+1'],['USING(DepotId,ShipmentId)','USING(ShipmentId)'],['City IN','City NOT IN'],['min(','max('],['count(DISTINCT','count('],['>=2','>2'],['NOT EXISTS','EXISTS']],
    observatory:[["'Standard'","'Unspecified'"],['last_day(BookedOn)',"dateadd('day',-1,last_day(BookedOn))"],['BookedOn>=JoinedOn','BookedOn>JoinedOn'],['LEFT JOIN','JOIN'],['f.Category=e.Category','1=1'],['max(','min('],['SELECT DISTINCT','SELECT'],['min(received-charge)','max(received-charge)']],
  };
  if(extraEdits[paper.id]){
    const [from,to]=extraEdits[paper.id][index];
    assert.ok(sql.includes(from),paper.id+' Q'+(index+1)+' missing mutation target '+from);
    return [sql.replaceAll(from,to)];
  }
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
      if(festival) edits.push(['min(c.PaidOn) AS','max(c.PaidOn) AS'],["f.Opened,min(c.PaidOn)","f.Opened,max(c.PaidOn)"],
        ['GROUP BY c.FairId,c.StallId,f.Opened','GROUP BY c.FairId,c.StallId,f.Opened,c.PaidOn'],['ORDER BY 1,2','ORDER BY 1 DESC,2 DESC']);
      else edits.push(['AS INTEGER) AS','AS INTEGER)+1 AS'],["'day',v.Opened","'day',dateadd('day',1,v.Opened)"],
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
      else edits.push([sql.match(/HAVING .+? ORDER BY/)[0],'HAVING coalesce(sum(p.Amount),0)>0 ORDER BY'],['>0 ORDER','>=0 ORDER'],['ORDER BY 1,2,3','ORDER BY 1,2,3 DESC']);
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
  assert.equal(editor.suggestion('sel',3,3),'SELECT');
  assert.equal(editor.suggestion('s',1,1),'SELECT');
  assert.equal(editor.suggestion('FROM t WHERE x IN (sel)',22,22),'SELECT');
  for(const text of ["SELECT 'sel",'-- sel','/* sel','"sel','[sel',':sel','t.sel','Select']){
    assert.equal(editor.suggestion(text,text.length,text.length),'',text);
  }
  const literal="'where  it''s FROM'";
  const withComment="select "+literal+" as note -- from\nfrom (select 1)";
  assert.equal(editor.format(withComment),"SELECT "+literal+" AS note -- from\nFROM (\n    SELECT 1\n)");
  assert.equal(papers.filter(p=>!p.topic && !p.source).length,10);
  assert.deepEqual(papers.filter(p=>p.topic).map(p=>p.id),['self-joins','outer-joins','independent-subqueries','correlated-subqueries']);
  // Hand-calculated examples guard against the authoring query encoding a wrong rule.
  function expectedFor(set,index,name) {
    return hidden[set].tests[index].find(test=>test.scenario===name).expected;
  }
  assert.deepEqual(expectedFor('academy',6,'positive amount below half a paisa'),[['A','S','U',0]]);
  assert.deepEqual(expectedFor('marina',6,'credit cannot offset another invoice'),[['A',10]]);
  assert.deepEqual(expectedFor('festival',7,'round aggregate once'),[['S',1,2,2.01]]);
  assert.deepEqual(expectedFor('academy',3,'2024-02-28 to 2024-03-01'),[['P','S','U',2]]);
  // Independently calculated results for the revised two-table questions.
  const joinedAnswers={
    library: [[['Central','V7','L1','Fiction'],['Central','V7','L2','Fiction']], [['X2','Mira']]],
    rail: [[['R2','Central',1],['R4','Central',2],['R7','Central',3],['R9','Central',0]],
      [['X2','V2','L1'],['X2','V7','L3'],['X2','V7','L4'],['X7',null,null],['X9',null,null]]],
    museum: [[['R9','Central','28/02/2024'],['R2','Central','01/03/2024'],['R4','Central','01/03/2024'],['R7','Central','02/03/2024']],
      [['X2','V7'],['X9','V7']]],
    studio: [[['V7','Central']], [['V2','L1','Mira',3],['V7','L1','Mira',8.44],['V7','L2','Mira',0],['V7','L3','Mira',1],['V7','L4','Mira',1]]],
    clinic: [[['R4','Central',8.25],['R9','Central',8.25],['R2','Central',0]], [['X2','Mira',3],['X7','Dev',0],['X9','Mira',2]]],
    freight: [[['R4','X9',8.25],['R7','X9',7.25],['R9','X9',8.25]], [['V3','Annex','Kochi'],['V7','Central','Pune']]],
    observatory: [[['V2','L1',1],['V7','L1',0],['V7','L4',1]], [['V2','Central',0],['V3','Annex',null],['V7','Central',8.25]]]
  };
  for(const [id,answers] of Object.entries(joinedAnswers)){
    const paper=papers.find(p=>p.id===id);
    answers.forEach((rows,i)=>{
      const q=paper.questions[i+2];
      const comparable=values=>q.ordered?values:values.map(row=>JSON.stringify(row)).sort();
      assert.deepEqual(comparable(expectedFor(id,i+2,'shared names and local numbers')),comparable(rows),id+' Q'+(i+3));
    });
  }
  assert.deepEqual(papers.filter(p=>p.source).map(p=>p.id),['housing','gift-shop','gift-mock','pizza-corner']);
  // The PDFs show selected rows on some questions and the entire answer on others.
  const printedRows={
    housing:[['A001','Rajesh Kumar','Passport'],['P001','Haryana Awas Yojana Phase-I',500,'High Occupancy'],
      ['P001','U001','1','Hall With Kitchen',3500.5],['PAY001','P001','U001',482],['2024',3],
      ['A004','Kavita Devi',2023,'P003'],['A003','P003','U001',1177006],['P003','U002','NA','NA']],
    'gift-shop':[['103','Watch Box',400],['C105','G106'],['G105','1010'],['G101','Dream Catcher',63,2],
      ['1010','N'],[1004,'C102','G104'],['C106','Maria',16734],[1008,'G107','C105']],
    'gift-mock':[[1006,'C102','G101'],['G103','Watch Box',400],['Chicago',1],[1010,'G105']],
    'pizza-corner':[['105','Creamy Chicken Carbonara'],['C101','P102',270],['C102','HD',665],['O104','P103'],
      ['P106','NA','NT'],['C105-Elizabeth','elizabeth@abc.com'],['C103','George',9635268947],['O108','C105','P103']]
  };
  for(const [id,examples] of Object.entries(printedRows)){
    const paper=papers.find(p=>p.id===id);
    examples.forEach((row,i)=>assert.ok(paper.questions[i].expected[0].some(r=>JSON.stringify(r)===JSON.stringify(row)),id+' Q'+(i+1)));
  }
  let checks=0,mutants=0,formerlyAccepted=0;
  for (const [set,paper] of papers.entries()) {
    assert.equal(paper.questions.length,paper.topic?20:paper.id==='gift-mock'?4:8);
    assert.equal(paper.questions.reduce((sum,q)=>sum+q.marks,0),paper.topic?50:paper.id==='gift-mock'?8:20);
    for (const [index,query] of queries[set].entries()) {
      const cases=hidden[paper.id].tests[index], total=paper.fixtures.length+cases.length;
      assert.equal(cases.length,paper.questions[index].hiddenCount);
      assert.ok(cases.length>=15);
      assert.equal(new Set(cases.map(test=>test.fixture)).size,cases.length,'Repeated dataset for '+paper.id+' Q'+(index+1));
      checks+=total;
      const samples=await submit(paper,index,query,'samples');
      const question=paper.questions[index];
      assert.deepEqual(samples.checks,[true,true],paper.id+" Q"+(index+1)+" "+JSON.stringify(samples));
      assert.equal(samples.sampleOutputs.length,paper.fixtures.length);
      for(const [i,output] of samples.sampleOutputs.entries()){
        assert.deepEqual(output.columns.map(c=>c.toLowerCase()),question.columns.map(c=>c.toLowerCase()));
        const comparable=rows=>question.ordered?rows:rows.map(row=>JSON.stringify(row)).sort();
        assert.deepEqual(comparable(output.rows),comparable(question.expected[i]));
      }
      const formatted=editor.format(query);
      assert.equal(editor.format(formatted),formatted,'Formatting must be idempotent');
      assert.deepEqual(await submit(paper,index,formatted),{checks:Array(total).fill(true),sampleOutputs:samples.sampleOutputs},paper.id+' Q'+(index+1));
      const wrong=await submit(paper,index,"SELECT 'private-wrong-value' AS wrong FROM (VALUES(0))");
      assert.deepEqual(wrong,{checks:Array(total).fill(false),sampleOutputs:paper.fixtures.map(()=>({columns:['WRONG'],rows:[['private-wrong-value']]}))});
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
  const duplicate=await submit(paper,0,query+' UNION ALL '+query);
  assert.equal(duplicate.checks[0],false);
  assert.equal(duplicate.sampleOutputs[0].rows.length,2*paper.questions[0].expected[0].length);
  const empty=await submit(paper,0,'SELECT CAST(NULL AS INTEGER) AS empty FROM (VALUES(0)) WHERE 1=0','samples');
  assert.deepEqual(empty.sampleOutputs[0],{columns:['EMPTY'],rows:[]});
  const long=await submit(paper,0,"WITH RECURSIVE n(x) AS (VALUES(1) UNION ALL SELECT x+1 FROM n WHERE x<100) SELECT x FROM n",'samples');
  assert.ok(long.sampleOutputs[0].truncated && long.sampleOutputs[0].rows.length < 100);
  const hiddenError="SELECT LearnerId, LearnerName, CASE WHEN LearnerId='A6' THEN CAST(CAST(Proof AS INTEGER) AS VARCHAR(30)) ELSE Proof END AS Proof FROM ("+query+")";
  const visible=await submit(paper,0,hiddenError,'samples');
  const full=await submit(paper,0,hiddenError);
  assert.deepEqual(visible.checks,[true,true]);
  assert.ok(full.checks.slice(2).includes(false));
  assert.deepEqual(full,{checks:full.checks,sampleOutputs:visible.sampleOutputs});
  assert.ok((await submit(paper,0,query+' ORDER BY LearnerId DESC')).checks.every(Boolean));
  assert.equal((await submit(paper,3,queries[0][3]+' DESC')).checks[0],false);
  for (const [invalid,message] of [[query+'; SELECT 1',/one SQL statement/],['DELETE FROM Learner',/SELECT or WITH/]]) {
    const reply = await submit(paper,0,invalid);
    assert.ok(reply.checks.every(passed=>!passed));
    assert.deepEqual(reply.sampleOutputs,[null,null]);
    assert.match(reply.message,message);
  }
  for(const mode of ['samples','all']){
    const unknown=await submit(paper,0,'SELECT unknown_field FROM Learner',mode);
    assert.ok(unknown.checks.every(passed=>!passed));
    assert.equal(unknown.sampleOutputs.length,2);
    for(const output of unknown.sampleOutputs)assert.match(output.error,/UNKNOWN_FIELD/i);
    const mixed=await submit(paper,0,"SELECT CASE WHEN LearnerId='A1' THEN CAST(Proof AS INTEGER) ELSE 1 END AS n FROM Learner",mode);
    assert.match(mixed.sampleOutputs[0].error,/conversion|cast/i);
    assert.ok(Array.isArray(mixed.sampleOutputs[1].rows));
  }
  for (const [id,index,from,to] of [
    ['rail',0,'coalesce(','NVL('],['museum',1,"'2024-02-29'","TO_DATE('29/02/2024','DD/MM/YYYY')"],
    ['museum',2,"to_char(PaidOn,'DD/MM/YYYY')","TO_CHAR(PaidOn,'DD/MM/YYYY')"],['studio',0,"USER()","CURRENT_USER"]]){
    const set=papers.findIndex(p=>p.id===id);
    assert.ok((await submit(papers[set],index,queries[set][index].replace(from,to))).checks.every(Boolean));
  }
  console.log(`All ${queries.flat().length} reference solutions passed ${checks} checks. Rejected ${mutants} incorrect queries.`);
}
main().catch(err=>{console.error(err);process.exitCode=1;}).finally(()=>child.stdin.end());

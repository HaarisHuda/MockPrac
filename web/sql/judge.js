/* One disposable worker per submission. Only verdicts and expected tables leave it. */
importScripts('sql-asm.js');

function rowKey(row) {
  return JSON.stringify(row.map(value => typeof value === 'number' ? Number(value.toFixed(7)) : value));
}

function checkFixture(SQL, paper, question, query, rowsByTable, expected) {
  const db = new SQL.Database();
  try {
    db.run(paper.ddl.join('\n'));
    rowsByTable.forEach((rows, index) => {
      if (!rows.length) return;
      const parameters = rows[0].map(() => '?').join(',');
      const insert = db.prepare('INSERT INTO ' + paper.tables[index] + ' VALUES (' + parameters + ')');
      for (const row of rows) insert.run(row);
      insert.free();
    });
    db.run('PRAGMA query_only=ON');
    const wanted = expected.map(rowKey);
    const actual = [];
    let count = 0;
    for (const stmt of db.iterateStatements(query)) {
      count++;
      if (count !== 1) throw new Error('statement');
      const sql = stmt.getSQL().replace(/^(?:\s+|--[^\n]*(?:\n|$)|\/\*[\s\S]*?\*\/)+/g, '');
      if (!/^(SELECT|WITH)\b/i.test(sql)) throw new Error('statement');
      const names = stmt.getColumnNames().map(n => n.toLowerCase());
      if (JSON.stringify(names) !== JSON.stringify(question.columns.map(n => n.toLowerCase()))) return false;
      while (stmt.step()) {
        if (actual.length >= wanted.length) return false;
        actual.push(rowKey(stmt.get()));
      }
    }
    if (count !== 1) throw new Error('statement');
    if (!question.ordered) { wanted.sort(); actual.sort(); }
    return JSON.stringify(actual) === JSON.stringify(wanted);
  } finally {
    db.close();
  }
}

self.onmessage = async ({data}) => {
  const {paper, index, query, mode} = data;
  const question = paper.questions[index];
  const fixtures = [...paper.fixtures];
  const expected = [...question.expected];
  if (mode === 'all') {
    try {
      const response = await fetch('hidden.json');
      if (!response.ok) throw Error();
      const hidden = (await response.json())[paper.id];
      const tests = hidden.tests[index];
      if (!tests.length || (question.hiddenCount !== undefined && tests.length !== question.hiddenCount)) {
        throw Error('Incomplete test data');
      }
      for (const test of tests) {
        fixtures.push(hidden.fixtures[test.fixture]);
        expected.push(test.expected);
      }
    } catch {
      self.postMessage({error:'Could not load the hidden tests. Try submitting again.'});
      return;
    }
  }
  try {
    const SQL = await initSqlJs();
    const checks = [];
    const failures = {};
    let message;
    for (const [i, fixture] of fixtures.entries()) {
      let passed = false;
      try { passed = checkFixture(SQL, paper, question, query, fixture, expected[i]); }
      catch { message = 'Check your SQLite syntax and submit one SELECT or WITH query.'; }
      checks.push(passed);
      if (!passed) failures[i] = expected[i];
    }
    self.postMessage({checks, failures, message});
  } catch {
    self.postMessage({error:'The SQLite engine could not complete this run.'});
  }
};

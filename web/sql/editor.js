// Both editor actions treat quoted text, parameters and comments as single tokens.
const sqlEditor = (() => {
  const keywords = new Set(('SELECT FROM WHERE JOIN INNER LEFT RIGHT FULL OUTER CROSS NATURAL ON USING ' +
    'GROUP BY HAVING ORDER ASC DESC DISTINCT AS WITH RECURSIVE UNION ALL INTERSECT EXCEPT LIMIT OFFSET ' +
    'AND OR NOT IN IS NULL EXISTS LIKE BETWEEN CASE WHEN THEN ELSE END CAST OVER PARTITION').split(' '));
  const clauses = new Set('SELECT FROM WHERE HAVING LIMIT OFFSET UNION INTERSECT EXCEPT JOIN LEFT RIGHT FULL INNER CROSS NATURAL'.split(' '));
  const joinWords = new Set('LEFT RIGHT FULL INNER CROSS NATURAL OUTER'.split(' '));
  const patterns = [
    /--[^\r\n]*|\/\/[^\r\n]*|\/\*[\s\S]*?(?:\*\/|$)/,
    /[xX]'[0-9a-fA-F]*'|'(?:''|[^'])*(?:'|$)|"(?:""|[^"])*(?:"|$)|\x60(?:\x60\x60|[^\x60])*(?:\x60|$)|\[[^\]]*(?:\]|$)/,
    /\$[\w$\u0080-\uFFFF]+(?:::[\w$\u0080-\uFFFF]+)*(?:\([^\s)]*\))?|[:@][\w$\u0080-\uFFFF]+|\?\d*/,
    /0[xX][\da-fA-F_]+|(?:\d[\d_]*(?:\.[\d_]*)?|\.\d[\d_]*)(?:[eE][+-]?\d[\d_]*)?/,
    /[a-zA-Z_\u0080-\uFFFF][\w$\u0080-\uFFFF]*/,
    /->>|->|\|\||<<|>>|==|!=|<>|<=|>=|\s+|[\s\S]/
  ];
  const lexer = new RegExp(patterns.map(r=>r.source).join('|'), 'g');

  function suggestion(text, start, end) {
    if (start !== end || !/[a-z]/i.test(text[start-1] || '') || /[\w$\u0080-\uFFFF]/.test(text[start] || '')) return '';
    const prefix = text.slice(0,start);
    const match = /[a-z]+$/i.exec(prefix);
    if (!match || /[.\w$\u0080-\uFFFF]/.test(prefix[match.index-1] || '')) return '';
    const token = (prefix.match(lexer) || []).at(-1);
    const word = match[0].toUpperCase();
    if (token !== match[0] || keywords.has(word)) return '';
    for (const keyword of keywords) if (keyword.startsWith(word)) return keyword;
    return '';
  }

  function format(text) {
    const tokens = (text.match(lexer) || []).filter(t=>!/^\s/.test(t));
    const levels = [];
    let output = '', depth = 0, previous = '', lineComment = false;
    for (let i=0; i<tokens.length; i++) {
      const raw = tokens[i], word = raw.toUpperCase(), next = tokens[i+1]?.toUpperCase();
      const keyword = keywords.has(word) && previous !== '.';
      const subquery = raw==='(' && (next==='SELECT' || next==='WITH');
      const closingQuery = raw===')' && levels.pop();
      if (closingQuery) depth--;
      const clause = keyword && (clauses.has(word) || (word==='ORDER' || word==='GROUP') && next==='BY');
      const joinedModifier = (word==='JOIN' || joinWords.has(word)) && joinWords.has(previous);
      let space = ' ';
      if (lineComment || closingQuery || previous===';' || clause && !joinedModifier) {
        space = '\n' + '    '.repeat(depth);
      } else if (raw===',' || raw===')' || raw===';' || raw==='.' || previous==='.' || previous==='(') {
        space = '';
      } else if (raw==='(' && /^[\w$]+$/.test(previous) && !keywords.has(previous)) {
        space = '';
      }
      output += (i ? space : '') + (keyword ? word : raw);
      if (raw==='(') {
        levels.push(subquery);
        if (subquery) depth++;
      }
      previous = word;
      lineComment = raw.startsWith('--') || raw.startsWith('//');
    }
    return output;
  }
  return {suggestion, format};
})();

import fs from 'node:fs';
import assert from 'node:assert/strict';
const rows=JSON.parse(fs.readFileSync(new URL('./scenarios.json',import.meta.url),'utf8'));
assert(Array.isArray(rows)&&rows.length===5,'Expected five scenarios');
const fields=['id','title','endpoint','precondition','action','expected','evidence','risk'];
const ids=new Set();
for(const row of rows){assert(row && typeof row==='object' && !Array.isArray(row));assert.deepEqual(Object.keys(row).sort(),[...fields].sort());for(const f of fields)assert(typeof row[f]==='string'&&row[f].trim().length>0,`Missing ${f}`);assert(/^AI-\d{3}$/.test(row.id)&&!ids.has(row.id),'Invalid or duplicate ID');ids.add(row.id);assert(['deposit','withdraw','transfer'].includes(row.endpoint));assert(['high','medium','low'].includes(row.risk));}
console.log('Five scenarios passed structural validation. Human verification of evidence and expected behavior is still required.');

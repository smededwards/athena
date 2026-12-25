const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const crypto = require('node:crypto');

class Sheet {
  rows = [];
  getLastRow() { return this.rows.length; }
  setFrozenRows() {}
  getRange(r, c, h, w) {
    return {
      getValues: () => Array.from({length:h}, (_, i) => Array.from({length:w}, (_, j) => this.rows[r+i-1]?.[c+j-1] ?? '')),
      setValues: values => values.forEach((row, i) => { this.rows[r+i-1] = row.slice(); })
    };
  }
}
const sheets = new Map();
const book = {getSpreadsheetTimeZone: () => 'Europe/London', getSheetByName: n => sheets.get(n), insertSheet: n => { const s = new Sheet(); sheets.set(n,s); return s; }};
const context = {
  HEALTH_SPREADSHEET_ID: 'test',
  SpreadsheetApp: {openById: () => book, flush() {}},
  Utilities: {formatDate: (d, zone, format) => format === 'yyyy-MM-dd' ? d.toISOString().slice(0,10) : d.toISOString().slice(11,19), DigestAlgorithm: {SHA_256: 'sha256'}, computeDigest: (_, s) => [...crypto.createHash('sha256').update(s).digest()]}
};
vm.createContext(context);
vm.runInContext(fs.readFileSync(__dirname + '/HealthV2.gs', 'utf8'), context);
const record = {id:'checkin:2026-12-25', kind:'checkin', date:'2026-12-25', revision:'r1', updatedAt:'2026-12-25T12:00:00Z', focus:3};
const send = entries => context.syncHealthV2_({schemaVersion:2, daily:[], entries});
assert.equal(send([record]).length, 1);
assert.equal(send([record]).length, 1);
assert.equal(sheets.get('ADHD Check-In').rows.length, 2);
assert.equal(send([{...record, revision:'r2', updatedAt:'2026-12-25T13:00:00Z', focus:5}]).length, 1);
sheets.get('ADHD Check-In').rows[1][7] = 2;
assert.equal(send([{...record, revision:'r3', updatedAt:'2026-12-25T14:00:00Z'}]).length, 0);
assert.equal(send([{...record, id:'bad', focus:6}]).length, 0);
assert.equal(context.healthCell_('=1+1'), "'=1+1");
assert.throws(() => context.syncHealthV2_({schemaVersion:1}));
const original = ['id','rev','updated','2026-12-15','zone','medicine','item','5','mg','daily','taken','08:30','ref'];
const hash = context.healthRowHash_(original);
const convertedHash = vm.runInContext("healthRowHash_(['id','rev','updated',new Date('2026-12-15T00:00:00Z'),'zone','medicine','item',5,'mg','daily','taken',new Date('1899-12-30T08:30:00Z'),'ref'])", context);
assert.equal(convertedHash, hash);
console.log('Health connector tests passed');

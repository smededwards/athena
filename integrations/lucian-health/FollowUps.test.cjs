const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const source = fs.readFileSync(__dirname + '/FollowUps.gs', 'utf8');
let rows = [
  ['Name', 'Alias', 'Last contact date', 'Check-in interval (days, optional)', 'Preferred channel (optional)', 'Priority'],
  ['Person A', '  Alias A  ', new Date('2026-12-01T12:00:00Z'), 14, 'Call', 'High'],
  ['Person B', '', '', '', '', 'Low'],
  ['', 'Alias C', '', '', ''],
  ['', '   ', '', '', ''],
  ['', '', '', '', '']
];
const sheet = {
  getLastRow: () => rows.length, getLastColumn: () => rows[0].length,
  getDataRange: () => ({ getValues: () => rows })
};
const context = {
  Date,
  PropertiesService: { getScriptProperties: () => ({ getProperty: () => 'configured' }) },
  SpreadsheetApp: { openById: () => ({
    getSheetByName: name => name === 'Check-ins' ? sheet : null,
    getSpreadsheetTimeZone: () => 'UTC',
    getUrl: () => 'https://docs.google.com/spreadsheets/d/example/edit'
  }) },
  Utilities: { formatDate: date => date.toISOString().slice(0, 10) }
};
vm.createContext(context);
vm.runInContext(source, context);
const result = context.readFollowUpsV1_().followupsV1;
assert.equal(result.people.length, 3);
assert.equal(result.people[0].name, 'Alias A');
assert.equal(result.people[1].name, 'Person B');
assert.equal(result.people[2].name, 'Alias C');
assert.equal(result.people[0].lastContact, '2026-12-01');
assert.equal(result.people[0].intervalDays, '14');
assert.equal(result.people[0].priority, 'High');
assert.equal(result.people[1].priority, 'Low');
assert.equal(result.people[1].lastContact, '');
rows = [['Wrong header']];
assert.throws(() => context.readFollowUpsV1_(), /Invalid Check-ins headers/);

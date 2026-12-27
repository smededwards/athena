// Call only after the existing connector has validated its token.
function readFollowUpsV1_() {
  const id = PropertiesService.getScriptProperties().getProperty('PHILOTES_SHEET_ID');
  if (!id) throw new Error('Philotes source is not configured');
  const book = SpreadsheetApp.openById(id);
  const sheet = book.getSheetByName('Check-ins');
  if (!sheet || sheet.getLastRow() > 1000 || sheet.getLastColumn() > 27) {
    throw new Error('Invalid Check-ins sheet');
  }
  const rows = sheet.getDataRange().getValues();
  const headers = rows.shift().map(x => String(x).trim().toLowerCase());
  const column = prefix => headers.findIndex(x => x === prefix || x.startsWith(prefix + ' ('));
  const name = column('name'), alias = column('alias'), date = column('last contact date');
  const interval = column('check-in interval'), channel = column('preferred channel'), priority = column('priority');
  if (name < 0 || date < 0) throw new Error('Invalid Check-ins headers');
  const displayName = row => (alias < 0 ? '' : String(row[alias] || '').trim()) || String(row[name] || '').trim();
  const people = rows.filter(row => displayName(row)).map(row => ({
    name: displayName(row).slice(0, 120),
    lastContact: row[date] instanceof Date
      ? Utilities.formatDate(row[date], book.getSpreadsheetTimeZone(), 'yyyy-MM-dd')
      : String(row[date] || '').trim().slice(0, 40),
    intervalDays: interval < 0 ? '' : String(row[interval] || '').trim().slice(0, 8),
    channel: channel < 0 ? '' : String(row[channel] || '').trim().slice(0, 80),
    priority: priority < 0 ? '' : String(row[priority] || '').trim().slice(0, 20)
  }));
  return { ok: true, followupsV1: {
    checkedAt: new Date().toISOString(),
    sheetUrl: book.getUrl(),
    people: people
  }};
}
